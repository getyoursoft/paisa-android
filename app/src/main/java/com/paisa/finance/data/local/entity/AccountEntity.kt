package com.paisa.finance.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.paisa.finance.domain.model.AccountType
import com.paisa.finance.domain.model.SyncState

@Entity(
    tableName = "accounts",
    indices = [Index(value = ["ownerUid"]), Index(value = ["isArchived"])]
)
data class AccountEntity(
    @PrimaryKey val id: String,
    val ownerUid: String,
    val name: String,
    val type: AccountType,
    val openingBalancePaise: Long,
    val currentBalancePaise: Long,
    val colorHex: Long,
    val iconKey: String,
    val isArchived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val syncState: SyncState = SyncState.PENDING,
    val isDeleted: Boolean = false
)
