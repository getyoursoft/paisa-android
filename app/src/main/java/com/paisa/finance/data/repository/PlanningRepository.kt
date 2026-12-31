package com.paisa.finance.data.repository

import androidx.room.withTransaction
import com.paisa.finance.core.common.AppResult
import com.paisa.finance.data.local.PaisaDatabase
import com.paisa.finance.data.local.dao.DebtDao
import com.paisa.finance.data.local.dao.RecurringDao
import com.paisa.finance.data.local.dao.ReminderDao
import com.paisa.finance.data.local.dao.SavingsGoalDao
import com.paisa.finance.data.local.entity.DebtEntity
import com.paisa.finance.data.local.entity.DebtPaymentEntity
import com.paisa.finance.data.local.entity.GoalContributionEntity
import com.paisa.finance.data.local.entity.RecurringExecutionEntity
import com.paisa.finance.data.local.entity.RecurringTransactionEntity
import com.paisa.finance.data.local.entity.ReminderEntity
import com.paisa.finance.data.local.entity.SavingsGoalEntity
import com.paisa.finance.domain.logic.MoneyCalculator
import com.paisa.finance.domain.logic.RecurrenceCalculator
import com.paisa.finance.domain.model.DebtDirection
import com.paisa.finance.domain.model.RecurrenceFrequency
import com.paisa.finance.domain.model.SyncState
import com.paisa.finance.domain.model.TransactionType
import kotlinx.coroutines.flow.Flow
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Manages Savings Goals, Udhaar (lent/borrowed), Recurring Transactions, and Bill Reminders.
 */
@Singleton
class PlanningRepository @Inject constructor(
    private val db: PaisaDatabase,
    private val savingsGoalDao: SavingsGoalDao,
    private val debtDao: DebtDao,
    private val recurringDao: RecurringDao,
    private val reminderDao: ReminderDao,
    private val ledgerRepository: LedgerRepository
) {
    // ---- Savings Goals ----
    fun observeGoals(uid: String): Flow<List<SavingsGoalEntity>> = savingsGoalDao.observeGoals(uid)
    fun observeGoalContributions(goalId: String): Flow<List<GoalContributionEntity>> =
        savingsGoalDao.observeContributions(goalId)

    suspend fun saveGoal(
        uid: String,
        id: String? = null,
        name: String,
        targetPaise: Long,
        targetDateMillis: Long?,
        description: String?,
        iconKey: String
    ): AppResult<SavingsGoalEntity> {
        if (name.trim().isEmpty()) return AppResult.Error("Goal name is required.")
        if (targetPaise <= 0L) return AppResult.Error("Target amount must be greater than zero.")
        val now = System.currentTimeMillis()
        val existing = id?.let { savingsGoalDao.getById(it) }
        val saved = existing?.savedPaise ?: 0L
        val goal = SavingsGoalEntity(
            id = id ?: UUID.randomUUID().toString(),
            ownerUid = uid,
            name = name.trim(),
            targetPaise = targetPaise,
            savedPaise = saved,
            targetDateMillis = targetDateMillis,
            description = description?.trim()?.ifBlank { null },
            iconKey = iconKey,
            isCompleted = saved >= targetPaise,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now,
            syncState = SyncState.PENDING
        )
        savingsGoalDao.upsertGoal(goal)
        return AppResult.Success(goal)
    }

    /**
     * Records a goal contribution (positive) or withdrawal (negative) atomically.
     * Kept separate from normal expenses.
     */
    suspend fun addGoalContribution(
        goalId: String,
        amountPaise: Long,
        note: String? = null
    ): AppResult<Boolean> {
        if (amountPaise == 0L) return AppResult.Error("Amount cannot be zero.")
        var justCompleted = false
        db.withTransaction {
            val goal = savingsGoalDao.getById(goalId) ?: return@withTransaction
            val contrib = GoalContributionEntity(
                id = UUID.randomUUID().toString(),
                goalId = goalId,
                amountPaise = amountPaise,
                dateMillis = System.currentTimeMillis(),
                note = note?.trim()?.ifBlank { null },
                syncState = SyncState.PENDING
            )
            savingsGoalDao.upsertContribution(contrib)
            val all = savingsGoalDao.getContributions(goalId).map { it.amountPaise }
            val newSaved = MoneyCalculator.savingsSavedPaise(all)
            val completed = newSaved >= goal.targetPaise
            if (completed && !goal.isCompleted) justCompleted = true
            savingsGoalDao.upsertGoal(
                goal.copy(
                    savedPaise = newSaved,
                    isCompleted = completed,
                    updatedAt = System.currentTimeMillis(),
                    syncState = SyncState.PENDING
                )
            )
        }
        return AppResult.Success(justCompleted)
    }

    suspend fun removeGoalContribution(goalId: String, contributionId: String) {
        db.withTransaction {
            val now = System.currentTimeMillis()
            savingsGoalDao.softDeleteContribution(contributionId, now)
            val goal = savingsGoalDao.getById(goalId) ?: return@withTransaction
            val newSaved = MoneyCalculator.savingsSavedPaise(
                savingsGoalDao.getContributions(goalId).map { it.amountPaise }
            )
            savingsGoalDao.upsertGoal(
                goal.copy(
                    savedPaise = newSaved,
                    isCompleted = newSaved >= goal.targetPaise,
                    updatedAt = now,
                    syncState = SyncState.PENDING
                )
            )
        }
    }

    suspend fun deleteGoal(goalId: String) {
        savingsGoalDao.softDeleteGoal(goalId, System.currentTimeMillis())
    }

    // ---- Udhaar (Borrowed & Lent) ----
    fun observeDebts(uid: String): Flow<List<DebtEntity>> = debtDao.observeAll(uid)
    fun observeDebtPayments(debtId: String): Flow<List<DebtPaymentEntity>> = debtDao.observePayments(debtId)

    suspend fun saveDebt(
        uid: String,
        id: String? = null,
        personName: String,
        direction: DebtDirection,
        amountPaise: Long,
        dateMillis: Long,
        dueDateMillis: Long?,
        notes: String?,
        createReminder: Boolean = true
    ): AppResult<DebtEntity> {
        if (personName.trim().isEmpty()) return AppResult.Error("Person name is required.")
        if (amountPaise <= 0L) return AppResult.Error("Amount must be greater than zero.")
        val now = System.currentTimeMillis()
        val debtId = id ?: UUID.randomUUID().toString()
        val existing = id?.let { debtDao.getById(it) }
        val repaid = existing?.repaidPaise ?: 0L
        val entity = DebtEntity(
            id = debtId,
            ownerUid = uid,
            personName = personName.trim(),
            direction = direction,
            amountPaise = amountPaise,
            repaidPaise = repaid,
            dateMillis = dateMillis,
            dueDateMillis = dueDateMillis,
            notes = notes?.trim()?.ifBlank { null },
            isSettled = repaid >= amountPaise,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now,
            syncState = SyncState.PENDING
        )
        debtDao.upsertDebt(entity)
        if (createReminder && dueDateMillis != null && id == null) {
            val actionLabel = if (direction == DebtDirection.LENT) "Collect from" else "Repay to"
            reminderDao.upsert(
                ReminderEntity(
                    id = "debt_rem_$debtId",
                    ownerUid = uid,
                    title = "$actionLabel ${entity.personName}",
                    amountPaise = amountPaise,
                    dueDateMillis = dueDateMillis,
                    debtId = debtId,
                    notes = notes
                )
            )
        }
        return AppResult.Success(entity)
    }

    suspend fun recordDebtPayment(debtId: String, amountPaise: Long, note: String? = null): AppResult<Unit> {
        if (amountPaise <= 0L) return AppResult.Error("Repayment amount must be greater than zero.")
        db.withTransaction {
            val debt = debtDao.getById(debtId) ?: return@withTransaction
            val remaining = (debt.amountPaise - debt.repaidPaise).coerceAtLeast(0L)
            val clampedAmount = amountPaise.coerceAtMost(remaining.coerceAtLeast(amountPaise))
            debtDao.upsertPayment(
                DebtPaymentEntity(
                    id = UUID.randomUUID().toString(),
                    debtId = debtId,
                    amountPaise = clampedAmount,
                    dateMillis = System.currentTimeMillis(),
                    note = note?.trim()?.ifBlank { null },
                    syncState = SyncState.PENDING
                )
            )
            val payments = debtDao.getPayments(debtId).map { it.amountPaise }
            val newRemaining = MoneyCalculator.debtRemaining(debt.amountPaise, payments)
            val totalRepaid = (debt.amountPaise - newRemaining).coerceAtLeast(0L)
            debtDao.upsertDebt(
                debt.copy(
                    repaidPaise = totalRepaid,
                    isSettled = newRemaining == 0L,
                    updatedAt = System.currentTimeMillis(),
                    syncState = SyncState.PENDING
                )
            )
        }
        return AppResult.Success(Unit)
    }

    suspend fun deleteDebt(debtId: String) {
        debtDao.softDeleteDebt(debtId, System.currentTimeMillis())
    }

    // ---- Recurring Transactions ----
    fun observeRecurring(uid: String): Flow<List<RecurringTransactionEntity>> = recurringDao.observeAll(uid)
    fun observeRecurringExecutions(recurringId: String): Flow<List<RecurringExecutionEntity>> =
        recurringDao.observeExecutions(recurringId)

    suspend fun saveRecurring(
        uid: String,
        id: String? = null,
        title: String,
        amountPaise: Long,
        type: TransactionType,
        categoryId: String,
        accountId: String,
        frequency: RecurrenceFrequency,
        intervalDays: Int = 1,
        startDateMillis: Long,
        endDateMillis: Long? = null,
        remindBeforeHours: Int = 24,
        notes: String? = null
    ): AppResult<RecurringTransactionEntity> {
        if (title.trim().isEmpty()) return AppResult.Error("Title is required.")
        if (amountPaise <= 0L) return AppResult.Error("Amount must be greater than zero.")
        val now = System.currentTimeMillis()
        val existing = id?.let { recurringDao.getById(it) }
        val entity = RecurringTransactionEntity(
            id = id ?: UUID.randomUUID().toString(),
            ownerUid = uid,
            title = title.trim(),
            amountPaise = amountPaise,
            type = type,
            categoryId = categoryId,
            accountId = accountId,
            frequency = frequency,
            intervalDays = intervalDays.coerceAtLeast(1),
            startDateMillis = startDateMillis,
            nextDueMillis = existing?.nextDueMillis ?: startDateMillis,
            endDateMillis = endDateMillis,
            remindBeforeHours = remindBeforeHours.coerceAtLeast(0),
            notes = notes?.trim()?.ifBlank { null },
            isPaused = existing?.isPaused ?: false,
            createdAt = existing?.createdAt ?: now,
            updatedAt = now,
            syncState = SyncState.PENDING
        )
        recurringDao.upsert(entity)
        return AppResult.Success(entity)
    }

    suspend fun setRecurringPaused(id: String, paused: Boolean) {
        recurringDao.setPaused(id, paused, System.currentTimeMillis())
    }

    suspend fun deleteRecurring(id: String) {
        recurringDao.softDelete(id, System.currentTimeMillis())
    }

    /**
     * Executes all due recurring schedules idempotently using unique (recurringId, occurrenceKey)
     * constraints so duplicate transactions can never be created even across retries/reboots.
     */
    suspend fun processDueRecurringSchedules(nowMillis: Long = System.currentTimeMillis()): List<RecurringTransactionEntity> {
        val due = recurringDao.getDueSchedules(nowMillis)
        val posted = mutableListOf<RecurringTransactionEntity>()
        for (schedule in due) {
            val occurrences = RecurrenceCalculator.dueOccurrences(
                nextDueMillis = schedule.nextDueMillis,
                frequency = schedule.frequency,
                intervalDays = schedule.intervalDays,
                nowMillis = nowMillis,
                endDateMillis = schedule.endDateMillis
            )
            if (occurrences.isEmpty()) continue
            var lastProcessed = schedule.nextDueMillis
            for (occMillis in occurrences) {
                val occKey = RecurrenceCalculator.occurrenceKey(schedule.id, occMillis)
                if (recurringDao.countExecution(schedule.id, occKey) > 0) {
                    lastProcessed = occMillis
                    continue
                }
                val txRes = ledgerRepository.addOrUpdateTransaction(
                    uid = schedule.ownerUid,
                    id = "rec_${schedule.id}_${occKey.hashCode()}",
                    amountPaise = schedule.amountPaise,
                    type = schedule.type,
                    categoryId = schedule.categoryId,
                    accountId = schedule.accountId,
                    dateMillis = occMillis,
                    description = schedule.title,
                    notes = schedule.notes ?: "Recurring (${schedule.frequency.name.lowercase()})",
                    recurringId = schedule.id
                )
                if (txRes is AppResult.Success) {
                    val inserted = recurringDao.insertExecutionIgnore(
                        RecurringExecutionEntity(
                            id = UUID.randomUUID().toString(),
                            recurringId = schedule.id,
                            occurrenceKey = occKey,
                            transactionId = txRes.data.id,
                            occurrenceDateMillis = occMillis
                        )
                    )
                    if (inserted > 0L) posted += schedule
                    lastProcessed = occMillis
                }
            }
            val nextDue = RecurrenceCalculator.nextOccurrenceMillis(
                currentMillis = lastProcessed,
                frequency = schedule.frequency,
                intervalDays = schedule.intervalDays
            )
            recurringDao.updateNextDue(schedule.id, nextDue, System.currentTimeMillis())
        }
        return posted
    }

    // ---- Bill Reminders ----
    fun observeReminders(uid: String): Flow<List<ReminderEntity>> = reminderDao.observeAll(uid)
    fun observeUpcomingReminders(uid: String): Flow<List<ReminderEntity>> = reminderDao.observeUpcoming(uid)

    suspend fun saveReminder(
        uid: String,
        id: String? = null,
        title: String,
        amountPaise: Long?,
        dueDateMillis: Long,
        remindBeforeHours: Int = 24,
        notes: String? = null
    ): AppResult<ReminderEntity> {
        if (title.trim().isEmpty()) return AppResult.Error("Reminder title is required.")
        val now = System.currentTimeMillis()
        val entity = ReminderEntity(
            id = id ?: UUID.randomUUID().toString(),
            ownerUid = uid,
            title = title.trim(),
            amountPaise = amountPaise,
            dueDateMillis = dueDateMillis,
            remindBeforeHours = remindBeforeHours.coerceAtLeast(0),
            notes = notes?.trim()?.ifBlank { null },
            isCompleted = false,
            isNotified = false,
            createdAt = now,
            updatedAt = now,
            syncState = SyncState.PENDING
        )
        reminderDao.upsert(entity)
        return AppResult.Success(entity)
    }

    suspend fun setReminderCompleted(id: String, completed: Boolean) {
        reminderDao.setCompleted(id, completed, System.currentTimeMillis())
    }

    suspend fun deleteReminder(id: String) {
        reminderDao.softDelete(id, System.currentTimeMillis())
    }
}
