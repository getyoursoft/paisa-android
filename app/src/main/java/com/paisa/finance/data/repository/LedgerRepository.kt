package com.paisa.finance.data.repository

import androidx.room.withTransaction
import com.paisa.finance.core.common.AppResult
import com.paisa.finance.core.common.DateUtils
import com.paisa.finance.data.local.PaisaDatabase
import com.paisa.finance.data.local.SeedData
import com.paisa.finance.data.local.dao.AccountDao
import com.paisa.finance.data.local.dao.BudgetDao
import com.paisa.finance.data.local.dao.CategoryDao
import com.paisa.finance.data.local.dao.SearchHistoryDao
import com.paisa.finance.data.local.dao.TransactionDao
import com.paisa.finance.data.local.entity.AccountEntity
import com.paisa.finance.data.local.entity.BudgetAlertLogEntity
import com.paisa.finance.data.local.entity.BudgetEntity
import com.paisa.finance.data.local.entity.CategoryEntity
import com.paisa.finance.data.local.entity.SearchHistoryEntity
import com.paisa.finance.data.local.entity.TransactionEntity
import com.paisa.finance.domain.logic.BudgetEngine
import com.paisa.finance.domain.logic.MoneyCalculator
import com.paisa.finance.domain.model.AccountType
import com.paisa.finance.domain.model.BudgetPeriod
import com.paisa.finance.domain.model.BudgetStatus
import com.paisa.finance.domain.model.CategoryKind
import com.paisa.finance.domain.model.SyncState
import com.paisa.finance.domain.model.TransactionType
import kotlinx.coroutines.flow.Flow
import java.time.YearMonth
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Atomic transaction, account, category, and budget repository.
 * All balance updates and transfers execute inside Room @Transaction blocks using Long paise.
 */
@Singleton
class LedgerRepository @Inject constructor(
    private val db: PaisaDatabase,
    private val accountDao: AccountDao,
    private val categoryDao: CategoryDao,
    private val transactionDao: TransactionDao,
    private val budgetDao: BudgetDao,
    private val searchHistoryDao: SearchHistoryDao
) {
    fun observeAccounts(uid: String): Flow<List<AccountEntity>> = accountDao.observeAccounts(uid)
    fun observeActiveAccounts(uid: String): Flow<List<AccountEntity>> = accountDao.observeActiveAccounts(uid)
    fun observeCategories(uid: String): Flow<List<CategoryEntity>> = categoryDao.observeAll(uid)
    fun observeTransactions(uid: String): Flow<List<TransactionEntity>> = transactionDao.observeAll(uid)
    fun observeTransactionsInRange(uid: String, start: Long, end: Long): Flow<List<TransactionEntity>> =
        transactionDao.observeInRange(uid, start, end)
    fun observeTransactionsForAccount(uid: String, accountId: String): Flow<List<TransactionEntity>> =
        transactionDao.observeForAccount(uid, accountId)
    fun observeFamilyTransactions(familyId: String): Flow<List<TransactionEntity>> =
        transactionDao.observeForFamily(familyId)
    fun observeBudgets(uid: String): Flow<List<BudgetEntity>> = budgetDao.observeAll(uid)
    fun observeRecentSearches(uid: String): Flow<List<SearchHistoryEntity>> = searchHistoryDao.observeRecent(uid)

    suspend fun getAccount(id: String): AccountEntity? = accountDao.getById(id)
    suspend fun getTransaction(id: String): TransactionEntity? = transactionDao.getById(id)

    suspend fun ensureDefaultAccountIfEmpty(uid: String, name: String = "Cash Wallet", openingBalancePaise: Long = 0L): AccountEntity {
        val existing = accountDao.getAccounts(uid)
        if (existing.isNotEmpty()) return existing.first()
        val acc = SeedData.createInitialAccount(uid, name, AccountType.CASH, openingBalancePaise)
        accountDao.upsert(acc)
        return acc
    }

    suspend fun createAccount(
        uid: String,
        name: String,
        type: AccountType,
        openingBalancePaise: Long,
        colorHex: Long? = null,
        iconKey: String? = null
    ): AppResult<AccountEntity> {
        if (name.trim().isEmpty()) return AppResult.Error("Account name cannot be empty.")
        val base = SeedData.createInitialAccount(uid, name, type, openingBalancePaise)
        val account = base.copy(
            colorHex = colorHex ?: base.colorHex,
            iconKey = iconKey ?: base.iconKey
        )
        accountDao.upsert(account)
        return AppResult.Success(account)
    }

    suspend fun updateAccount(
        accountId: String,
        name: String,
        type: AccountType,
        openingBalancePaise: Long,
        colorHex: Long,
        iconKey: String
    ): AppResult<Unit> {
        if (name.trim().isEmpty()) return AppResult.Error("Account name cannot be empty.")
        db.withTransaction {
            val existing = accountDao.getById(accountId) ?: return@withTransaction
            val updated = existing.copy(
                name = name.trim(),
                type = type,
                openingBalancePaise = openingBalancePaise,
                colorHex = colorHex,
                iconKey = iconKey,
                updatedAt = System.currentTimeMillis(),
                syncState = SyncState.PENDING
            )
            accountDao.upsert(updated)
            recalculateAccountBalanceInternal(existing.ownerUid, accountId)
        }
        return AppResult.Success(Unit)
    }

    suspend fun setAccountArchived(accountId: String, archived: Boolean) {
        accountDao.setArchived(accountId, archived, System.currentTimeMillis())
    }

    suspend fun createCategory(
        uid: String,
        name: String,
        kind: CategoryKind,
        iconKey: String,
        colorHex: Long
    ): AppResult<CategoryEntity> {
        if (name.trim().isEmpty()) return AppResult.Error("Category name cannot be empty.")
        val existingCount = categoryDao.getAll(uid).count { it.kind == kind }
        val entity = CategoryEntity(
            id = "${uid}_cat_${UUID.randomUUID().toString().take(8)}",
            ownerUid = uid,
            name = name.trim(),
            kind = kind,
            iconKey = iconKey,
            colorHex = colorHex,
            isDefault = false,
            sortOrder = existingCount,
            updatedAt = System.currentTimeMillis(),
            syncState = SyncState.PENDING
        )
        categoryDao.upsert(entity)
        return AppResult.Success(entity)
    }

    suspend fun updateCategory(
        categoryId: String,
        name: String,
        iconKey: String,
        colorHex: Long
    ): AppResult<Unit> {
        if (name.trim().isEmpty()) return AppResult.Error("Category name cannot be empty.")
        val existing = categoryDao.getById(categoryId) ?: return AppResult.Error("Category not found.")
        categoryDao.upsert(
            existing.copy(
                name = name.trim(),
                iconKey = iconKey,
                colorHex = colorHex,
                updatedAt = System.currentTimeMillis(),
                syncState = SyncState.PENDING
            )
        )
        return AppResult.Success(Unit)
    }

    suspend fun deleteCustomCategory(categoryId: String): AppResult<Unit> {
        val cat = categoryDao.getById(categoryId) ?: return AppResult.Error("Category not found.")
        if (cat.isDefault) {
            return AppResult.Error("Default categories are protected and cannot be deleted.")
        }
        val deleted = categoryDao.softDeleteCustom(categoryId, System.currentTimeMillis())
        return if (deleted > 0) AppResult.Success(Unit) else AppResult.Error("Category could not be deleted.")
    }

    suspend fun reorderCategories(orderedIds: List<String>) {
        val now = System.currentTimeMillis()
        db.withTransaction {
            orderedIds.forEachIndexed { idx, id ->
                categoryDao.updateSortOrder(id, idx, now)
            }
        }
    }

    suspend fun addOrUpdateTransaction(
        uid: String,
        id: String? = null,
        amountPaise: Long,
        type: TransactionType,
        categoryId: String,
        accountId: String,
        transferToAccountId: String? = null,
        dateMillis: Long,
        description: String,
        notes: String? = null,
        receiptUri: String? = null,
        familyId: String? = null,
        recurringId: String? = null
    ): AppResult<TransactionEntity> {
        if (amountPaise <= 0L) {
            return AppResult.Error("Enter an amount greater than zero.")
        }
        if (type == TransactionType.TRANSFER) {
            val validationError = MoneyCalculator.validateTransfer(accountId, transferToAccountId.orEmpty(), amountPaise)
            if (validationError != null) return AppResult.Error(validationError)
        }

        val now = System.currentTimeMillis()
        val txId = id ?: UUID.randomUUID().toString()
        val affectedAccounts = mutableSetOf(accountId)
        transferToAccountId?.let { affectedAccounts += it }

        val savedTx = db.withTransaction {
            val existing = id?.let { transactionDao.getById(it) }
            existing?.let {
                affectedAccounts += it.accountId
                it.transferToAccountId?.let { prevTo -> affectedAccounts += prevTo }
            }
            val resolvedCategoryId = if (type == TransactionType.TRANSFER && categoryId.isBlank()) {
                SeedData.transferCategoryId(uid)
            } else categoryId

            val tx = TransactionEntity(
                id = txId,
                ownerUid = uid,
                amountPaise = amountPaise,
                type = type,
                categoryId = resolvedCategoryId,
                accountId = accountId,
                transferToAccountId = if (type == TransactionType.TRANSFER) transferToAccountId else null,
                dateMillis = dateMillis,
                description = description.trim(),
                notes = notes?.trim()?.ifBlank { null },
                receiptUri = receiptUri,
                familyId = familyId,
                recurringId = recurringId ?: existing?.recurringId,
                createdAt = existing?.createdAt ?: now,
                updatedAt = now,
                syncState = SyncState.PENDING,
                isDeleted = false
            )
            transactionDao.upsert(tx)
            if (type != TransactionType.TRANSFER) {
                categoryDao.recordUsage(resolvedCategoryId, now)
            }
            affectedAccounts.forEach { accId ->
                recalculateAccountBalanceInternal(uid, accId)
            }
            tx
        }
        return AppResult.Success(savedTx)
    }

    suspend fun duplicateTransaction(txId: String): AppResult<TransactionEntity> {
        val original = transactionDao.getById(txId) ?: return AppResult.Error("Transaction not found.")
        return addOrUpdateTransaction(
            uid = original.ownerUid,
            id = null,
            amountPaise = original.amountPaise,
            type = original.type,
            categoryId = original.categoryId,
            accountId = original.accountId,
            transferToAccountId = original.transferToAccountId,
            dateMillis = System.currentTimeMillis(),
            description = original.description,
            notes = original.notes,
            receiptUri = null,
            familyId = original.familyId
        )
    }

    suspend fun deleteTransaction(txId: String): AppResult<Unit> {
        db.withTransaction {
            val existing = transactionDao.getById(txId) ?: return@withTransaction
            transactionDao.softDelete(txId, System.currentTimeMillis())
            recalculateAccountBalanceInternal(existing.ownerUid, existing.accountId)
            existing.transferToAccountId?.let { toId ->
                recalculateAccountBalanceInternal(existing.ownerUid, toId)
            }
        }
        return AppResult.Success(Unit)
    }

    suspend fun deleteTransactionsBulk(txIds: List<String>): AppResult<Unit> {
        if (txIds.isEmpty()) return AppResult.Success(Unit)
        db.withTransaction {
            val affected = mutableListOf<Pair<String, String>>()
            txIds.forEach { id ->
                transactionDao.getById(id)?.let {
                    affected += it.ownerUid to it.accountId
                    it.transferToAccountId?.let { toId -> affected += it.ownerUid to toId }
                }
            }
            transactionDao.softDeleteBulk(txIds, System.currentTimeMillis())
            affected.distinct().forEach { (uid, accId) ->
                recalculateAccountBalanceInternal(uid, accId)
            }
        }
        return AppResult.Success(Unit)
    }

    suspend fun recalculateAllAccountBalances(uid: String) {
        db.withTransaction {
            accountDao.getAccounts(uid).forEach { acc ->
                recalculateAccountBalanceInternal(uid, acc.id)
            }
        }
    }

    private suspend fun recalculateAccountBalanceInternal(uid: String, accountId: String) {
        val account = accountDao.getById(accountId) ?: return
        val txs = transactionDao.getActiveForAccount(uid, accountId).map {
            MoneyCalculator.TxBalanceInput(
                type = it.type,
                amountPaise = it.amountPaise,
                accountId = it.accountId,
                transferToAccountId = it.transferToAccountId,
                isDeleted = it.isDeleted
            )
        }
        val balance = MoneyCalculator.calculateAccountBalance(
            accountId = accountId,
            openingBalancePaise = account.openingBalancePaise,
            transactions = txs
        )
        accountDao.updateBalance(accountId, balance, System.currentTimeMillis())
    }

    // ---- Budgets ----

    suspend fun saveBudget(
        uid: String,
        id: String? = null,
        name: String,
        categoryId: String?,
        limitPaise: Long,
        period: BudgetPeriod,
        yearMonth: YearMonth = YearMonth.now(),
        startDateMillis: Long? = null,
        endDateMillis: Long? = null,
        notifyAt50: Boolean = true,
        notifyAt75: Boolean = true,
        notifyAt90: Boolean = true,
        notifyAt100: Boolean = true,
        familyId: String? = null
    ): AppResult<BudgetEntity> {
        if (limitPaise <= 0L) return AppResult.Error("Budget limit must be greater than zero.")
        val bounds = if (period == BudgetPeriod.MONTHLY) {
            DateUtils.monthBounds(yearMonth)
        } else {
            val s = startDateMillis ?: DateUtils.monthBounds(yearMonth).first
            val e = endDateMillis ?: DateUtils.monthBounds(yearMonth).second
            s to e
        }
        if (bounds.second < bounds.first) return AppResult.Error("End date must follow start date.")
        val now = System.currentTimeMillis()
        val entity = BudgetEntity(
            id = id ?: UUID.randomUUID().toString(),
            ownerUid = uid,
            name = name.trim().ifBlank { if (categoryId == null) "Monthly Budget" else "Category Budget" },
            categoryId = categoryId,
            limitPaise = limitPaise,
            period = period,
            monthKey = if (period == BudgetPeriod.MONTHLY) DateUtils.monthKey(yearMonth) else null,
            startDateMillis = bounds.first,
            endDateMillis = bounds.second,
            notifyAt50 = notifyAt50,
            notifyAt75 = notifyAt75,
            notifyAt90 = notifyAt90,
            notifyAt100 = notifyAt100,
            familyId = familyId,
            createdAt = now,
            updatedAt = now,
            syncState = SyncState.PENDING,
            isDeleted = false
        )
        budgetDao.upsert(entity)
        return AppResult.Success(entity)
    }

    suspend fun deleteBudget(budgetId: String) {
        budgetDao.softDelete(budgetId, System.currentTimeMillis())
    }

    fun computeBudgetStatuses(
        budgets: List<BudgetEntity>,
        transactions: List<TransactionEntity>,
        categoriesById: Map<String, CategoryEntity>
    ): List<BudgetStatus> {
        return budgets.map { budget ->
            val spent = transactions
                .asSequence()
                .filter { tx ->
                    !tx.isDeleted &&
                        tx.type == TransactionType.EXPENSE &&
                        tx.dateMillis in budget.startDateMillis..budget.endDateMillis &&
                        (budget.categoryId == null || tx.categoryId == budget.categoryId)
                }
                .sumOf { it.amountPaise }
            val enabledThresholds = buildList {
                if (budget.notifyAt50) add(50)
                if (budget.notifyAt75) add(75)
                if (budget.notifyAt90) add(90)
                if (budget.notifyAt100) add(100)
            }
            BudgetEngine.evaluate(
                budgetId = budget.id,
                name = budget.name,
                categoryId = budget.categoryId,
                categoryName = budget.categoryId?.let { categoriesById[it]?.name },
                limitPaise = budget.limitPaise,
                spentPaise = spent,
                enabledThresholds = enabledThresholds,
                period = budget.period,
                monthKey = budget.monthKey,
                startDateMillis = budget.startDateMillis,
                endDateMillis = budget.endDateMillis
            )
        }
    }

    /**
     * Checks whether any budget just crossed a new threshold not previously alerted.
     * Logs the alert atomically to prevent duplicate notifications.
     */
    suspend fun checkAndConsumeNewBudgetAlerts(uid: String): List<Pair<BudgetStatus, Int>> {
        val budgets = budgetDao.getAllActive(uid)
        val txs = transactionDao.getAllActive(uid)
        val cats = categoryDao.getAll(uid).associateBy { it.id }
        val statuses = computeBudgetStatuses(budgets, txs, cats)
        val newAlerts = mutableListOf<Pair<BudgetStatus, Int>>()
        statuses.forEach { status ->
            val periodKey = status.monthKey ?: "${status.startDateMillis}_${status.endDateMillis}"
            val already = budgetDao.getAlertedThresholds(status.budgetId, periodKey).toSet()
            val next = BudgetEngine.nextThresholdToAlert(status.crossedThresholds, already)
            if (next != null) {
                val inserted = budgetDao.logAlert(
                    BudgetAlertLogEntity(
                        id = "${status.budgetId}_${next}_$periodKey",
                        budgetId = status.budgetId,
                        thresholdPercent = next,
                        periodKey = periodKey
                    )
                )
                if (inserted > 0L) {
                    newAlerts += status to next
                }
            }
        }
        return newAlerts
    }

    suspend fun recordSearch(uid: String, query: String) {
        val clean = query.trim()
        if (clean.length < 2) return
        searchHistoryDao.upsert(
            SearchHistoryEntity(
                id = "${uid}_${clean.lowercase()}",
                ownerUid = uid,
                query = clean,
                usedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun clearSearchHistory(uid: String) {
        searchHistoryDao.clearAll(uid)
    }
}
