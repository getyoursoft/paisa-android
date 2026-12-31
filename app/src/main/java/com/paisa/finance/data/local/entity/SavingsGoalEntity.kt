package com.paisa.finance.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.paisa.finance.domain.model.SyncState

@Entity(
    tableName = "savings_goals",
    indices = [Index(value = ["ownerUid"])]
)
data class SavingsGoalEntity(
    @PrimaryKey val id: String,
    val ownerUid: String,
    val name: String,
    val targetPaise: Long,
    val savedPaise: Long = 0L,
    val targetDateMillis: Long? = null,
    val description: String? = null,
    val iconKey: String = "savings",
    val isCompleted: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val syncState: SyncState = SyncState.PENDING,
    val isDeleted: Boolean = false
)

@Entity(
    tableName = "goal_contributions",
    foreignKeys = [
        ForeignKey(
            entity = SavingsGoalEntity::class,
            parentColumns = ["id"],
            childColumns = ["goalId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["goalId"]), Index(value = ["dateMillis"])]
)
data class GoalContributionEntity(
    @PrimaryKey val id: String,
    val goalId: String,
    val amountPaise: Long, // positive = add, negative = withdrawal
    val dateMillis: Long = System.currentTimeMillis(),
    val note: String? = null,
    val linkedTransferTxId: String? = null,
    val updatedAt: Long = System.currentTimeMillis(),
    val syncState: SyncState = SyncState.PENDING,
    val isDeleted: Boolean = false
)
