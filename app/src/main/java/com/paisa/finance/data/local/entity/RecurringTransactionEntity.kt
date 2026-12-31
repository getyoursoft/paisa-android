package com.paisa.finance.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.paisa.finance.domain.model.RecurrenceFrequency
import com.paisa.finance.domain.model.SyncState
import com.paisa.finance.domain.model.TransactionType

@Entity(
    tableName = "recurring_transactions",
    indices = [Index(value = ["ownerUid", "isPaused", "nextDueMillis"])]
)
data class RecurringTransactionEntity(
    @PrimaryKey val id: String,
    val ownerUid: String,
    val title: String,
    val amountPaise: Long,
    val type: TransactionType,
    val categoryId: String,
    val accountId: String,
    val frequency: RecurrenceFrequency,
    val intervalDays: Int = 1,
    val startDateMillis: Long,
    val nextDueMillis: Long,
    val endDateMillis: Long? = null,
    val remindBeforeHours: Int = 24,
    val notes: String? = null,
    val isPaused: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val syncState: SyncState = SyncState.PENDING,
    val isDeleted: Boolean = false
)

@Entity(
    tableName = "recurring_executions",
    indices = [
        Index(value = ["recurringId", "occurrenceKey"], unique = true),
        Index(value = ["executedAt"])
    ]
)
data class RecurringExecutionEntity(
    @PrimaryKey val id: String,
    val recurringId: String,
    val occurrenceKey: String,
    val transactionId: String,
    val occurrenceDateMillis: Long,
    val executedAt: Long = System.currentTimeMillis()
)
