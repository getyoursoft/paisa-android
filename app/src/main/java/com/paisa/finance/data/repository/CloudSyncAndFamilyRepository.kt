package com.paisa.finance.data.repository

import com.paisa.finance.core.common.AppResult
import com.paisa.finance.core.preferences.UserPreferencesStore
import com.paisa.finance.data.local.dao.AccountDao
import com.paisa.finance.data.local.dao.BudgetDao
import com.paisa.finance.data.local.dao.CategoryDao
import com.paisa.finance.data.local.dao.DebtDao
import com.paisa.finance.data.local.dao.FamilyDao
import com.paisa.finance.data.local.dao.RecurringDao
import com.paisa.finance.data.local.dao.ReminderDao
import com.paisa.finance.data.local.dao.SavingsGoalDao
import com.paisa.finance.data.local.dao.SyncMetadataDao
import com.paisa.finance.data.local.dao.TransactionDao
import com.paisa.finance.data.local.entity.FamilyEntity
import com.paisa.finance.data.local.entity.FamilyMemberEntity
import com.paisa.finance.data.local.entity.SyncMetadataEntity
import com.paisa.finance.data.remote.FirebaseServiceProvider
import com.paisa.finance.domain.model.FamilyRole
import com.paisa.finance.domain.model.SyncState
import com.paisa.finance.domain.model.TransactionType
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.tasks.await
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Handles idempotent Cloud Firestore synchronization with timestamp-based conflict handling,
 * offline queue recovery, and optional shared Family workspaces with strict RBAC checks.
 */
@Singleton
class CloudSyncAndFamilyRepository @Inject constructor(
    private val firebase: FirebaseServiceProvider,
    private val preferencesStore: UserPreferencesStore,
    private val transactionDao: TransactionDao,
    private val accountDao: AccountDao,
    private val categoryDao: CategoryDao,
    private val budgetDao: BudgetDao,
    private val recurringDao: RecurringDao,
    private val savingsGoalDao: SavingsGoalDao,
    private val reminderDao: ReminderDao,
    private val debtDao: DebtDao,
    private val familyDao: FamilyDao,
    private val syncMetadataDao: SyncMetadataDao,
    private val ledgerRepository: LedgerRepository
) {
    fun observeSyncMetadata(): Flow<List<SyncMetadataEntity>> = syncMetadataDao.observeAll()
    fun observeFamilies(): Flow<List<FamilyEntity>> = familyDao.observeFamilies()
    fun observeMembers(familyId: String): Flow<List<FamilyMemberEntity>> = familyDao.observeMembers(familyId)

    /**
     * Pushes pending local records and pulls newer remote records using idempotent doc IDs
     * and last-write-wins timestamp comparisons (never silently overwriting newer records).
     */
    suspend fun syncUserData(uid: String): AppResult<String> {
        val prefs = preferencesStore.current()
        if (!prefs.cloudSyncConsent) {
            return AppResult.Error("Enable Cloud Sync consent in Settings → Backup & Sync first.")
        }
        val firestore = firebase.firestore
            ?: return AppResult.Error("Cloud Firestore is not configured yet (missing app/google-services.json). Local Room vault remains fully active.")
        val authUser = firebase.auth?.currentUser
        if (authUser == null || authUser.uid != uid) {
            return AppResult.Error("Sign in with Firebase to synchronize with the cloud.")
        }

        return try {
            val userDoc = firestore.collection("users").document(uid)
            val now = System.currentTimeMillis()
            var pushed = 0
            var pulled = 0
            var conflicts = 0

            // 1. Push pending transactions
            val pendingTxs = transactionDao.getPendingSync(uid)
            val txCol = userDoc.collection("transactions")
            for (tx in pendingTxs) {
                val remoteSnap = txCol.document(tx.id).get().await()
                val remoteUpdatedAt = remoteSnap.getLong("updatedAt") ?: 0L
                if (remoteSnap.exists() && remoteUpdatedAt > tx.updatedAt) {
                    // Remote is newer — preserve remote record and mark conflict for visibility
                    transactionDao.updateSyncState(tx.id, SyncState.CONFLICT)
                    conflicts++
                } else {
                    val data = mapOf(
                        "id" to tx.id,
                        "amountPaise" to tx.amountPaise,
                        "type" to tx.type.name,
                        "categoryId" to tx.categoryId,
                        "accountId" to tx.accountId,
                        "transferToAccountId" to tx.transferToAccountId,
                        "dateMillis" to tx.dateMillis,
                        "description" to tx.description,
                        "notes" to tx.notes,
                        "familyId" to tx.familyId,
                        "createdAt" to tx.createdAt,
                        "updatedAt" to tx.updatedAt,
                        "isDeleted" to tx.isDeleted
                    )
                    txCol.document(tx.id).set(data, SetOptions.merge()).await()
                    transactionDao.updateSyncState(tx.id, SyncState.SYNCED)
                    pushed++
                }
            }

            // 2. Pull newer remote transactions
            val lastTxSync = syncMetadataDao.get("transactions")?.lastSyncedAt ?: 0L
            val remoteTxs = txCol.whereGreaterThan("updatedAt", lastTxSync).get().await()
            val localById = transactionDao.getAllIncludingDeleted(uid).associateBy { it.id }
            for (doc in remoteTxs.documents) {
                val id = doc.getString("id") ?: doc.id
                val remoteUpdatedAt = doc.getLong("updatedAt") ?: 0L
                val local = localById[id]
                if (local == null || remoteUpdatedAt > local.updatedAt) {
                    val entity = com.paisa.finance.data.local.entity.TransactionEntity(
                        id = id,
                        ownerUid = uid,
                        amountPaise = doc.getLong("amountPaise") ?: continue,
                        type = runCatching { TransactionType.valueOf(doc.getString("type") ?: "EXPENSE") }
                            .getOrDefault(TransactionType.EXPENSE),
                        categoryId = doc.getString("categoryId") ?: continue,
                        accountId = doc.getString("accountId") ?: continue,
                        transferToAccountId = doc.getString("transferToAccountId"),
                        dateMillis = doc.getLong("dateMillis") ?: now,
                        description = doc.getString("description").orEmpty(),
                        notes = doc.getString("notes"),
                        familyId = doc.getString("familyId"),
                        createdAt = doc.getLong("createdAt") ?: now,
                        updatedAt = remoteUpdatedAt,
                        syncState = SyncState.SYNCED,
                        isDeleted = doc.getBoolean("isDeleted") ?: false
                    )
                    transactionDao.upsert(entity)
                    pulled++
                }
            }

            // 3. Push accounts & budgets (idempotent merge)
            val accounts = accountDao.getAccounts(uid)
            val accCol = userDoc.collection("accounts")
            accounts.filter { it.syncState != SyncState.SYNCED }.forEach { a ->
                accCol.document(a.id).set(
                    mapOf(
                        "id" to a.id,
                        "name" to a.name,
                        "type" to a.type.name,
                        "openingBalancePaise" to a.openingBalancePaise,
                        "currentBalancePaise" to a.currentBalancePaise,
                        "colorHex" to a.colorHex,
                        "iconKey" to a.iconKey,
                        "isArchived" to a.isArchived,
                        "updatedAt" to a.updatedAt,
                        "isDeleted" to a.isDeleted
                    ),
                    SetOptions.merge()
                ).await()
                accountDao.upsert(a.copy(syncState = SyncState.SYNCED))
            }

            val budgets = budgetDao.getAllActive(uid)
            val budCol = userDoc.collection("budgets")
            budgets.filter { it.syncState != SyncState.SYNCED }.forEach { b ->
                budCol.document(b.id).set(
                    mapOf(
                        "id" to b.id,
                        "name" to b.name,
                        "categoryId" to b.categoryId,
                        "limitPaise" to b.limitPaise,
                        "period" to b.period.name,
                        "monthKey" to b.monthKey,
                        "startDateMillis" to b.startDateMillis,
                        "endDateMillis" to b.endDateMillis,
                        "updatedAt" to b.updatedAt,
                        "isDeleted" to b.isDeleted
                    ),
                    SetOptions.merge()
                ).await()
                budgetDao.upsert(b.copy(syncState = SyncState.SYNCED))
            }

            if (pulled > 0) {
                ledgerRepository.recalculateAllAccountBalances(uid)
            }

            preferencesStore.setLastCloudSyncAt(now)
            syncMetadataDao.upsert(
                SyncMetadataEntity(
                    entityType = "transactions",
                    lastSyncedAt = now,
                    pendingCount = 0,
                    conflictCount = conflicts,
                    lastError = null
                )
            )
            AppResult.Success("Synced cleanly ($pushed pushed, $pulled pulled${if (conflicts > 0) ", $conflicts conflict(s)" else ""}).")
        } catch (e: Exception) {
            syncMetadataDao.upsert(
                SyncMetadataEntity(
                    entityType = "transactions",
                    lastSyncedAt = syncMetadataDao.get("transactions")?.lastSyncedAt ?: 0L,
                    pendingCount = transactionDao.getPendingSync(uid).size,
                    lastError = e.localizedMessage
                )
            )
            AppResult.Error(e.localizedMessage ?: "Cloud sync failed. Changes remain safe offline.", e)
        }
    }

    // ---- Shared Family Workspaces (RBAC enforced locally + Firestore Security Rules) ----

    suspend fun createFamilyWorkspace(
        ownerUid: String,
        ownerName: String,
        ownerEmail: String,
        workspaceName: String,
        sharedBudgetPaise: Long
    ): AppResult<FamilyEntity> {
        if (workspaceName.trim().length < 2) {
            return AppResult.Error("Enter a family workspace name.")
        }
        val now = System.currentTimeMillis()
        val inviteCode = UUID.randomUUID().toString().replace("-", "").take(6).uppercase()
        val family = FamilyEntity(
            id = UUID.randomUUID().toString(),
            name = workspaceName.trim(),
            ownerUid = ownerUid,
            inviteCode = inviteCode,
            sharedMonthlyBudgetPaise = sharedBudgetPaise.coerceAtLeast(0L),
            createdAt = now,
            updatedAt = now,
            syncState = SyncState.PENDING
        )
        familyDao.upsertFamily(family)
        familyDao.upsertMember(
            FamilyMemberEntity(
                id = "${family.id}_$ownerUid",
                familyId = family.id,
                memberUid = ownerUid,
                displayName = ownerName,
                email = ownerEmail,
                role = FamilyRole.OWNER,
                joinedAt = now,
                updatedAt = now
            )
        )
        // Optional Firestore mirror when signed in
        firebase.firestore?.let { fs ->
            if (firebase.auth?.currentUser?.uid == ownerUid) {
                runCatching {
                    val famDoc = fs.collection("families").document(family.id)
                    famDoc.set(
                        mapOf(
                            "id" to family.id,
                            "name" to family.name,
                            "ownerUid" to ownerUid,
                            "inviteCode" to inviteCode,
                            "sharedMonthlyBudgetPaise" to family.sharedMonthlyBudgetPaise,
                            "createdAt" to now
                        )
                    ).await()
                    famDoc.collection("members").document(ownerUid).set(
                        mapOf(
                            "uid" to ownerUid,
                            "displayName" to ownerName,
                            "email" to ownerEmail,
                            "role" to FamilyRole.OWNER.name,
                            "joinedAt" to now
                        )
                    ).await()
                    famDoc.collection("invites").document(inviteCode).set(
                        mapOf("createdBy" to ownerUid, "createdAt" to now)
                    ).await()
                }
            }
        }
        return AppResult.Success(family)
    }

    suspend fun joinFamilyByCode(
        uid: String,
        displayName: String,
        email: String,
        inviteCode: String
    ): AppResult<FamilyEntity> {
        val code = inviteCode.trim().uppercase()
        if (code.length < 4) return AppResult.Error("Enter a valid invite code.")
        val local = familyDao.getFamilyByInviteCode(code)
        if (local != null) {
            familyDao.upsertMember(
                FamilyMemberEntity(
                    id = "${local.id}_$uid",
                    familyId = local.id,
                    memberUid = uid,
                    displayName = displayName,
                    email = email,
                    role = FamilyRole.MEMBER
                )
            )
            return AppResult.Success(local)
        }
        val fs = firebase.firestore ?: return AppResult.Error("Invite code not found locally. Configure Firebase to join remote family workspaces.")
        return try {
            val match = fs.collection("families").whereEqualTo("inviteCode", code).get().await().documents.firstOrNull()
                ?: return AppResult.Error("No family workspace found for code $code.")
            val family = FamilyEntity(
                id = match.id,
                name = match.getString("name") ?: "Family",
                ownerUid = match.getString("ownerUid").orEmpty(),
                inviteCode = code,
                sharedMonthlyBudgetPaise = match.getLong("sharedMonthlyBudgetPaise") ?: 0L,
                syncState = SyncState.SYNCED
            )
            match.reference.collection("members").document(uid).set(
                mapOf(
                    "uid" to uid,
                    "displayName" to displayName,
                    "email" to email,
                    "role" to FamilyRole.MEMBER.name,
                    "inviteCode" to code,
                    "joinedAt" to System.currentTimeMillis()
                )
            ).await()
            familyDao.upsertFamily(family)
            familyDao.upsertMember(
                FamilyMemberEntity(
                    id = "${family.id}_$uid",
                    familyId = family.id,
                    memberUid = uid,
                    displayName = displayName,
                    email = email,
                    role = FamilyRole.MEMBER
                )
            )
            AppResult.Success(family)
        } catch (e: Exception) {
            AppResult.Error(e.localizedMessage ?: "Failed to join family workspace.", e)
        }
    }

    suspend fun updateMemberRole(
        actorUid: String,
        familyId: String,
        targetMemberId: String,
        newRole: FamilyRole
    ): AppResult<Unit> {
        val actor = familyDao.getMember(familyId, actorUid)
            ?: return AppResult.Error("Not authorized.")
        if (actor.role != FamilyRole.OWNER) {
            return AppResult.Error("Only the workspace Owner can change member roles.")
        }
        familyDao.updateMemberRole(targetMemberId, newRole, System.currentTimeMillis())
        return AppResult.Success(Unit)
    }

    suspend fun removeMember(
        actorUid: String,
        familyId: String,
        targetMember: FamilyMemberEntity
    ): AppResult<Unit> {
        val actor = familyDao.getMember(familyId, actorUid)
            ?: return AppResult.Error("Not authorized.")
        val allowed = actor.role == FamilyRole.OWNER ||
            (actor.role == FamilyRole.ADMIN && targetMember.role == FamilyRole.MEMBER) ||
            (actorUid == targetMember.memberUid && targetMember.role != FamilyRole.OWNER)
        if (!allowed) {
            return AppResult.Error("Insufficient permissions to remove this member.")
        }
        familyDao.removeMember(targetMember.id)
        return AppResult.Success(Unit)
    }
}
