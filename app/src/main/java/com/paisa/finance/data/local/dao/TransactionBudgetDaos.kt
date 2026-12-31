package com.paisa.finance.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.paisa.finance.data.local.entity.BudgetAlertLogEntity
import com.paisa.finance.data.local.entity.BudgetEntity
import com.paisa.finance.data.local.entity.SearchHistoryEntity
import com.paisa.finance.data.local.entity.TransactionEntity
import com.paisa.finance.domain.model.SyncState
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions WHERE ownerUid = :uid AND isDeleted = 0 ORDER BY dateMillis DESC, createdAt DESC")
    fun observeAll(uid: String): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE ownerUid = :uid AND isDeleted = 0 AND dateMillis BETWEEN :startMillis AND :endMillis ORDER BY dateMillis DESC, createdAt DESC")
    fun observeInRange(uid: String, startMillis: Long, endMillis: Long): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE ownerUid = :uid AND isDeleted = 0 AND (accountId = :accountId OR transferToAccountId = :accountId) ORDER BY dateMillis DESC")
    fun observeForAccount(uid: String, accountId: String): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE familyId = :familyId AND isDeleted = 0 ORDER BY dateMillis DESC")
    fun observeForFamily(familyId: String): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE ownerUid = :uid AND isDeleted = 0")
    suspend fun getAllActive(uid: String): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE ownerUid = :uid")
    suspend fun getAllIncludingDeleted(uid: String): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE ownerUid = :uid AND syncState != 'SYNCED'")
    suspend fun getPendingSync(uid: String): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): TransactionEntity?

    @Query("SELECT * FROM transactions WHERE ownerUid = :uid AND (accountId = :accountId OR transferToAccountId = :accountId) AND isDeleted = 0")
    suspend fun getActiveForAccount(uid: String, accountId: String): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE ownerUid = :uid AND isDeleted = 0 AND dateMillis BETWEEN :startMillis AND :endMillis")
    suspend fun getInRange(uid: String, startMillis: Long, endMillis: Long): List<TransactionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(tx: TransactionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(txs: List<TransactionEntity>)

    @Update
    suspend fun update(tx: TransactionEntity)

    @Query("UPDATE transactions SET isDeleted = 1, updatedAt = :updatedAt, syncState = 'PENDING' WHERE id = :id")
    suspend fun softDelete(id: String, updatedAt: Long)

    @Query("UPDATE transactions SET isDeleted = 1, updatedAt = :updatedAt, syncState = 'PENDING' WHERE id IN (:ids)")
    suspend fun softDeleteBulk(ids: List<String>, updatedAt: Long)

    @Query("UPDATE transactions SET syncState = :syncState WHERE id = :id")
    suspend fun updateSyncState(id: String, syncState: SyncState)
}

@Dao
interface BudgetDao {
    @Query("SELECT * FROM budgets WHERE ownerUid = :uid AND isDeleted = 0 ORDER BY categoryId IS NOT NULL ASC, name ASC")
    fun observeAll(uid: String): Flow<List<BudgetEntity>>

    @Query("SELECT * FROM budgets WHERE ownerUid = :uid AND isDeleted = 0 AND (monthKey = :monthKey OR period = 'CUSTOM')")
    fun observeForMonth(uid: String, monthKey: String): Flow<List<BudgetEntity>>

    @Query("SELECT * FROM budgets WHERE ownerUid = :uid AND isDeleted = 0")
    suspend fun getAllActive(uid: String): List<BudgetEntity>

    @Query("SELECT * FROM budgets WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): BudgetEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(budget: BudgetEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(budgets: List<BudgetEntity>)

    @Query("UPDATE budgets SET isDeleted = 1, updatedAt = :updatedAt, syncState = 'PENDING' WHERE id = :id")
    suspend fun softDelete(id: String, updatedAt: Long)

    @Query("SELECT thresholdPercent FROM budget_alert_logs WHERE budgetId = :budgetId AND periodKey = :periodKey")
    suspend fun getAlertedThresholds(budgetId: String, periodKey: String): List<Int>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun logAlert(alert: BudgetAlertLogEntity): Long
}

@Dao
interface SearchHistoryDao {
    @Query("SELECT * FROM search_history WHERE ownerUid = :uid ORDER BY usedAt DESC LIMIT 12")
    fun observeRecent(uid: String): Flow<List<SearchHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: SearchHistoryEntity)

    @Query("DELETE FROM search_history WHERE ownerUid = :uid")
    suspend fun clearAll(uid: String)
}
