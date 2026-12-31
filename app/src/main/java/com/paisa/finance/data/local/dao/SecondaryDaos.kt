package com.paisa.finance.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.paisa.finance.data.local.entity.DebtEntity
import com.paisa.finance.data.local.entity.DebtPaymentEntity
import com.paisa.finance.data.local.entity.GoalContributionEntity
import com.paisa.finance.data.local.entity.RecurringExecutionEntity
import com.paisa.finance.data.local.entity.RecurringTransactionEntity
import com.paisa.finance.data.local.entity.ReminderEntity
import com.paisa.finance.data.local.entity.SavingsGoalEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface RecurringDao {
    @Query("SELECT * FROM recurring_transactions WHERE ownerUid = :uid AND isDeleted = 0 ORDER BY nextDueMillis ASC")
    fun observeAll(uid: String): Flow<List<RecurringTransactionEntity>>

    @Query("SELECT * FROM recurring_transactions WHERE isPaused = 0 AND isDeleted = 0 AND nextDueMillis <= :nowMillis")
    suspend fun getDueSchedules(nowMillis: Long): List<RecurringTransactionEntity>

    @Query("SELECT * FROM recurring_transactions WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): RecurringTransactionEntity?

    @Query("SELECT * FROM recurring_transactions WHERE ownerUid = :uid AND isDeleted = 0")
    suspend fun getAllActive(uid: String): List<RecurringTransactionEntity>

    @Query("SELECT * FROM recurring_executions WHERE recurringId = :recurringId ORDER BY executedAt DESC")
    fun observeExecutions(recurringId: String): Flow<List<RecurringExecutionEntity>>

    @Query("SELECT COUNT(*) FROM recurring_executions WHERE recurringId = :recurringId AND occurrenceKey = :key")
    suspend fun countExecution(recurringId: String, key: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: RecurringTransactionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<RecurringTransactionEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertExecutionIgnore(execution: RecurringExecutionEntity): Long

    @Query("UPDATE recurring_transactions SET isPaused = :paused, updatedAt = :updatedAt, syncState = 'PENDING' WHERE id = :id")
    suspend fun setPaused(id: String, paused: Boolean, updatedAt: Long)

    @Query("UPDATE recurring_transactions SET nextDueMillis = :nextDueMillis, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateNextDue(id: String, nextDueMillis: Long, updatedAt: Long)

    @Query("UPDATE recurring_transactions SET isDeleted = 1, updatedAt = :updatedAt, syncState = 'PENDING' WHERE id = :id")
    suspend fun softDelete(id: String, updatedAt: Long)
}

@Dao
interface SavingsGoalDao {
    @Query("SELECT * FROM savings_goals WHERE ownerUid = :uid AND isDeleted = 0 ORDER BY isCompleted ASC, createdAt DESC")
    fun observeGoals(uid: String): Flow<List<SavingsGoalEntity>>

    @Query("SELECT * FROM savings_goals WHERE ownerUid = :uid AND isDeleted = 0")
    suspend fun getGoals(uid: String): List<SavingsGoalEntity>

    @Query("SELECT * FROM savings_goals WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): SavingsGoalEntity?

    @Query("SELECT * FROM goal_contributions WHERE goalId = :goalId AND isDeleted = 0 ORDER BY dateMillis DESC")
    fun observeContributions(goalId: String): Flow<List<GoalContributionEntity>>

    @Query("SELECT * FROM goal_contributions WHERE goalId = :goalId AND isDeleted = 0")
    suspend fun getContributions(goalId: String): List<GoalContributionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGoal(goal: SavingsGoalEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGoals(goals: List<SavingsGoalEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertContribution(contribution: GoalContributionEntity)

    @Query("UPDATE goal_contributions SET isDeleted = 1, updatedAt = :updatedAt, syncState = 'PENDING' WHERE id = :id")
    suspend fun softDeleteContribution(id: String, updatedAt: Long)

    @Query("UPDATE savings_goals SET isDeleted = 1, updatedAt = :updatedAt, syncState = 'PENDING' WHERE id = :id")
    suspend fun softDeleteGoal(id: String, updatedAt: Long)
}

@Dao
interface ReminderDao {
    @Query("SELECT * FROM reminders WHERE ownerUid = :uid AND isDeleted = 0 ORDER BY isCompleted ASC, dueDateMillis ASC")
    fun observeAll(uid: String): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders WHERE ownerUid = :uid AND isDeleted = 0 AND isCompleted = 0 ORDER BY dueDateMillis ASC")
    fun observeUpcoming(uid: String): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders WHERE isDeleted = 0 AND isCompleted = 0 AND isNotified = 0")
    suspend fun getPendingToNotify(): List<ReminderEntity>

    @Query("SELECT * FROM reminders WHERE ownerUid = :uid AND isDeleted = 0")
    suspend fun getAllActive(uid: String): List<ReminderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(reminder: ReminderEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(reminders: List<ReminderEntity>)

    @Query("UPDATE reminders SET isCompleted = :completed, updatedAt = :updatedAt, syncState = 'PENDING' WHERE id = :id")
    suspend fun setCompleted(id: String, completed: Boolean, updatedAt: Long)

    @Query("UPDATE reminders SET isNotified = 1 WHERE id = :id")
    suspend fun markNotified(id: String)

    @Query("UPDATE reminders SET isDeleted = 1, updatedAt = :updatedAt, syncState = 'PENDING' WHERE id = :id")
    suspend fun softDelete(id: String, updatedAt: Long)
}

@Dao
interface DebtDao {
    @Query("SELECT * FROM debts WHERE ownerUid = :uid AND isDeleted = 0 ORDER BY isSettled ASC, dateMillis DESC")
    fun observeAll(uid: String): Flow<List<DebtEntity>>

    @Query("SELECT * FROM debts WHERE ownerUid = :uid AND isDeleted = 0")
    suspend fun getAllActive(uid: String): List<DebtEntity>

    @Query("SELECT * FROM debts WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): DebtEntity?

    @Query("SELECT * FROM debt_payments WHERE debtId = :debtId AND isDeleted = 0 ORDER BY dateMillis DESC")
    fun observePayments(debtId: String): Flow<List<DebtPaymentEntity>>

    @Query("SELECT * FROM debt_payments WHERE debtId = :debtId AND isDeleted = 0")
    suspend fun getPayments(debtId: String): List<DebtPaymentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDebt(debt: DebtEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDebts(debts: List<DebtEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPayment(payment: DebtPaymentEntity)

    @Query("UPDATE debts SET isDeleted = 1, updatedAt = :updatedAt, syncState = 'PENDING' WHERE id = :id")
    suspend fun softDeleteDebt(id: String, updatedAt: Long)
}
