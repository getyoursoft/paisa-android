package com.paisa.finance.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.paisa.finance.domain.model.DebtDirection
import com.paisa.finance.domain.model.SyncState

@Entity(
    tableName = "reminders",
    indices = [Index(value = ["ownerUid", "dueDateMillis"]), Index(value = ["isCompleted"])]
)
data class ReminderEntity(
    @PrimaryKey val id: String,
    val ownerUid: String,
    val title: String,
    val amountPaise: Long? = null,
    val dueDateMillis: Long,
    val remindBeforeHours: Int = 24,
    val categoryId: String? = null,
    val debtId: String? = null,
    val notes: String? = null,
    val isCompleted: Boolean = false,
    val isNotified: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val syncState: SyncState = SyncState.PENDING,
    val isDeleted: Boolean = false
)

@Entity(
    tableName = "debts",
    indices = [Index(value = ["ownerUid", "direction"]), Index(value = ["isSettled"])]
)
data class DebtEntity(
    @PrimaryKey val id: String,
    val ownerUid: String,
    val personName: String,
    val direction: DebtDirection,
    val amountPaise: Long,
    val repaidPaise: Long = 0L,
    val dateMillis: Long,
    val dueDateMillis: Long? = null,
    val notes: String? = null,
    val isSettled: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val syncState: SyncState = SyncState.PENDING,
    val isDeleted: Boolean = false
)

@Entity(
    tableName = "debt_payments",
    foreignKeys = [
        ForeignKey(
            entity = DebtEntity::class,
            parentColumns = ["id"],
            childColumns = ["debtId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["debtId"]), Index(value = ["dateMillis"])]
)
data class DebtPaymentEntity(
    @PrimaryKey val id: String,
    val debtId: String,
    val amountPaise: Long,
    val dateMillis: Long = System.currentTimeMillis(),
    val note: String? = null,
    val updatedAt: Long = System.currentTimeMillis(),
    val syncState: SyncState = SyncState.PENDING,
    val isDeleted: Boolean = false
)
