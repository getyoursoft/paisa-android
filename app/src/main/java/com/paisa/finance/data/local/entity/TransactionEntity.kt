package com.paisa.finance.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.paisa.finance.domain.model.SyncState
import com.paisa.finance.domain.model.TransactionType

@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["accountId"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["ownerUid", "dateMillis"]),
        Index(value = ["accountId"]),
        Index(value = ["transferToAccountId"]),
        Index(value = ["categoryId"]),
        Index(value = ["type"]),
        Index(value = ["familyId"]),
        Index(value = ["syncState"])
    ]
)
data class TransactionEntity(
    @PrimaryKey val id: String,
    val ownerUid: String,
    val amountPaise: Long,
    val type: TransactionType,
    val categoryId: String,
    val accountId: String,
    val transferToAccountId: String? = null,
    val dateMillis: Long,
    val description: String,
    val notes: String? = null,
    val receiptUri: String? = null,
    val familyId: String? = null,
    val recurringId: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val syncState: SyncState = SyncState.PENDING,
    val isDeleted: Boolean = false
)
