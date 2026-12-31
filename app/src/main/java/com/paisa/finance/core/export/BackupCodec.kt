package com.paisa.finance.core.export

import com.paisa.finance.core.security.KeystoreCrypto
import com.paisa.finance.data.local.entity.AccountEntity
import com.paisa.finance.data.local.entity.BudgetEntity
import com.paisa.finance.data.local.entity.CategoryEntity
import com.paisa.finance.data.local.entity.DebtEntity
import com.paisa.finance.data.local.entity.DebtPaymentEntity
import com.paisa.finance.data.local.entity.GoalContributionEntity
import com.paisa.finance.data.local.entity.RecurringTransactionEntity
import com.paisa.finance.data.local.entity.ReminderEntity
import com.paisa.finance.data.local.entity.SavingsGoalEntity
import com.paisa.finance.data.local.entity.TransactionEntity
import com.paisa.finance.domain.model.AccountType
import com.paisa.finance.domain.model.BudgetPeriod
import com.paisa.finance.domain.model.CategoryKind
import com.paisa.finance.domain.model.DebtDirection
import com.paisa.finance.domain.model.RecurrenceFrequency
import com.paisa.finance.domain.model.SyncState
import com.paisa.finance.domain.model.TransactionType
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class PaisaBackupPayload(
    val schemaVersion: Int = 2,
    val exportedAt: Long,
    val ownerUid: String,
    val accounts: List<AccountBackupDto> = emptyList(),
    val categories: List<CategoryBackupDto> = emptyList(),
    val transactions: List<TransactionBackupDto> = emptyList(),
    val budgets: List<BudgetBackupDto> = emptyList(),
    val recurring: List<RecurringBackupDto> = emptyList(),
    val savingsGoals: List<SavingsGoalBackupDto> = emptyList(),
    val goalContributions: List<GoalContributionBackupDto> = emptyList(),
    val reminders: List<ReminderBackupDto> = emptyList(),
    val debts: List<DebtBackupDto> = emptyList(),
    val debtPayments: List<DebtPaymentBackupDto> = emptyList()
)

@Serializable data class AccountBackupDto(val id: String, val name: String, val type: AccountType, val openingBalancePaise: Long, val currentBalancePaise: Long, val colorHex: Long, val iconKey: String, val isArchived: Boolean, val createdAt: Long, val updatedAt: Long)
@Serializable data class CategoryBackupDto(val id: String, val name: String, val kind: CategoryKind, val iconKey: String, val colorHex: Long, val isDefault: Boolean, val sortOrder: Int, val updatedAt: Long)
@Serializable data class TransactionBackupDto(val id: String, val amountPaise: Long, val type: TransactionType, val categoryId: String, val accountId: String, val transferToAccountId: String? = null, val dateMillis: Long, val description: String, val notes: String? = null, val createdAt: Long, val updatedAt: Long)
@Serializable data class BudgetBackupDto(val id: String, val name: String, val categoryId: String? = null, val limitPaise: Long, val period: BudgetPeriod, val monthKey: String? = null, val startDateMillis: Long, val endDateMillis: Long, val notifyAt50: Boolean, val notifyAt75: Boolean, val notifyAt90: Boolean, val notifyAt100: Boolean, val updatedAt: Long)
@Serializable data class RecurringBackupDto(val id: String, val title: String, val amountPaise: Long, val type: TransactionType, val categoryId: String, val accountId: String, val frequency: RecurrenceFrequency, val intervalDays: Int, val startDateMillis: Long, val nextDueMillis: Long, val endDateMillis: Long? = null, val remindBeforeHours: Int, val notes: String? = null, val isPaused: Boolean, val updatedAt: Long)
@Serializable data class SavingsGoalBackupDto(val id: String, val name: String, val targetPaise: Long, val savedPaise: Long, val targetDateMillis: Long? = null, val description: String? = null, val iconKey: String, val isCompleted: Boolean, val updatedAt: Long)
@Serializable data class GoalContributionBackupDto(val id: String, val goalId: String, val amountPaise: Long, val dateMillis: Long, val note: String? = null, val updatedAt: Long)
@Serializable data class ReminderBackupDto(val id: String, val title: String, val amountPaise: Long? = null, val dueDateMillis: Long, val remindBeforeHours: Int, val categoryId: String? = null, val debtId: String? = null, val notes: String? = null, val isCompleted: Boolean, val updatedAt: Long)
@Serializable data class DebtBackupDto(val id: String, val personName: String, val direction: DebtDirection, val amountPaise: Long, val repaidPaise: Long, val dateMillis: Long, val dueDateMillis: Long? = null, val notes: String? = null, val isSettled: Boolean, val updatedAt: Long)
@Serializable data class DebtPaymentBackupDto(val id: String, val debtId: String, val amountPaise: Long, val dateMillis: Long, val note: String? = null, val updatedAt: Long)

@Singleton
class BackupCodec @Inject constructor(
    private val crypto: KeystoreCrypto
) {
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true; encodeDefaults = true }

    fun encode(payload: PaisaBackupPayload, passphrase: String? = null): String {
        val raw = json.encodeToString(PaisaBackupPayload.serializer(), payload)
        return if (!passphrase.isNullOrBlank()) {
            crypto.encryptWithPassphrase(raw, passphrase)
        } else raw
    }

    fun decode(serialized: String, passphrase: String? = null): PaisaBackupPayload {
        val raw = if (crypto.isEncryptedBackup(serialized)) {
            require(!passphrase.isNullOrBlank()) { "This backup is encrypted. Enter your backup passphrase to restore." }
            crypto.decryptWithPassphrase(serialized, passphrase)
                ?: error("Incorrect passphrase or corrupted backup file.")
        } else serialized
        return json.decodeFromString(PaisaBackupPayload.serializer(), raw)
    }

    fun AccountEntity.toDto() = AccountBackupDto(id, name, type, openingBalancePaise, currentBalancePaise, colorHex, iconKey, isArchived, createdAt, updatedAt)
    fun CategoryEntity.toDto() = CategoryBackupDto(id, name, kind, iconKey, colorHex, isDefault, sortOrder, updatedAt)
    fun TransactionEntity.toDto() = TransactionBackupDto(id, amountPaise, type, categoryId, accountId, transferToAccountId, dateMillis, description, notes, createdAt, updatedAt)
    fun BudgetEntity.toDto() = BudgetBackupDto(id, name, categoryId, limitPaise, period, monthKey, startDateMillis, endDateMillis, notifyAt50, notifyAt75, notifyAt90, notifyAt100, updatedAt)
    fun RecurringTransactionEntity.toDto() = RecurringBackupDto(id, title, amountPaise, type, categoryId, accountId, frequency, intervalDays, startDateMillis, nextDueMillis, endDateMillis, remindBeforeHours, notes, isPaused, updatedAt)
    fun SavingsGoalEntity.toDto() = SavingsGoalBackupDto(id, name, targetPaise, savedPaise, targetDateMillis, description, iconKey, isCompleted, updatedAt)
    fun GoalContributionEntity.toDto() = GoalContributionBackupDto(id, goalId, amountPaise, dateMillis, note, updatedAt)
    fun ReminderEntity.toDto() = ReminderBackupDto(id, title, amountPaise, dueDateMillis, remindBeforeHours, categoryId, debtId, notes, isCompleted, updatedAt)
    fun DebtEntity.toDto() = DebtBackupDto(id, personName, direction, amountPaise, repaidPaise, dateMillis, dueDateMillis, notes, isSettled, updatedAt)
    fun DebtPaymentEntity.toDto() = DebtPaymentBackupDto(id, debtId, amountPaise, dateMillis, note, updatedAt)

    fun AccountBackupDto.toEntity(ownerUid: String) = AccountEntity(id, ownerUid, name, type, openingBalancePaise, currentBalancePaise, colorHex, iconKey, isArchived, createdAt, updatedAt, SyncState.PENDING, false)
    fun CategoryBackupDto.toEntity(ownerUid: String) = CategoryEntity(id, ownerUid, name, kind, iconKey, colorHex, isDefault, sortOrder, 0, 0L, updatedAt, SyncState.PENDING, false)
    fun TransactionBackupDto.toEntity(ownerUid: String) = TransactionEntity(id, ownerUid, amountPaise, type, categoryId, accountId, transferToAccountId, dateMillis, description, notes, null, null, null, createdAt, updatedAt, SyncState.PENDING, false)
    fun BudgetBackupDto.toEntity(ownerUid: String) = BudgetEntity(id, ownerUid, name, categoryId, limitPaise, period, monthKey, startDateMillis, endDateMillis, notifyAt50, notifyAt75, notifyAt90, notifyAt100, null, updatedAt, updatedAt, SyncState.PENDING, false)
    fun RecurringBackupDto.toEntity(ownerUid: String) = RecurringTransactionEntity(id, ownerUid, title, amountPaise, type, categoryId, accountId, frequency, intervalDays, startDateMillis, nextDueMillis, endDateMillis, remindBeforeHours, notes, isPaused, updatedAt, updatedAt, SyncState.PENDING, false)
    fun SavingsGoalBackupDto.toEntity(ownerUid: String) = SavingsGoalEntity(id, ownerUid, name, targetPaise, savedPaise, targetDateMillis, description, iconKey, isCompleted, updatedAt, updatedAt, SyncState.PENDING, false)
    fun GoalContributionBackupDto.toEntity() = GoalContributionEntity(id, goalId, amountPaise, dateMillis, note, null, updatedAt, SyncState.PENDING, false)
    fun ReminderBackupDto.toEntity(ownerUid: String) = ReminderEntity(id, ownerUid, title, amountPaise, dueDateMillis, remindBeforeHours, categoryId, debtId, notes, isCompleted, false, updatedAt, updatedAt, SyncState.PENDING, false)
    fun DebtBackupDto.toEntity(ownerUid: String) = DebtEntity(id, ownerUid, personName, direction, amountPaise, repaidPaise, dateMillis, dueDateMillis, notes, isSettled, updatedAt, updatedAt, SyncState.PENDING, false)
    fun DebtPaymentBackupDto.toEntity() = DebtPaymentEntity(id, debtId, amountPaise, dateMillis, note, updatedAt, SyncState.PENDING, false)
}
