package com.paisa.finance.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.paisa.finance.domain.model.CategoryKind
import com.paisa.finance.domain.model.SyncState

@Entity(
    tableName = "categories",
    indices = [Index(value = ["ownerUid", "kind"]), Index(value = ["sortOrder"])]
)
data class CategoryEntity(
    @PrimaryKey val id: String,
    val ownerUid: String,
    val name: String,
    val kind: CategoryKind,
    val iconKey: String,
    val colorHex: Long,
    val isDefault: Boolean = false,
    val sortOrder: Int = 0,
    val usageCount: Int = 0,
    val lastUsedAt: Long = 0L,
    val updatedAt: Long = System.currentTimeMillis(),
    val syncState: SyncState = SyncState.PENDING,
    val isDeleted: Boolean = false
)
