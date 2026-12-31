package com.paisa.finance.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.paisa.finance.domain.model.FamilyRole
import com.paisa.finance.domain.model.SyncState

@Entity(
    tableName = "families",
    indices = [Index(value = ["inviteCode"], unique = true)]
)
data class FamilyEntity(
    @PrimaryKey val id: String,
    val name: String,
    val ownerUid: String,
    val inviteCode: String,
    val sharedMonthlyBudgetPaise: Long = 0L,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val syncState: SyncState = SyncState.PENDING
)

@Entity(
    tableName = "family_members",
    foreignKeys = [
        ForeignKey(
            entity = FamilyEntity::class,
            parentColumns = ["id"],
            childColumns = ["familyId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["familyId", "memberUid"], unique = true)]
)
data class FamilyMemberEntity(
    @PrimaryKey val id: String,
    val familyId: String,
    val memberUid: String,
    val displayName: String,
    val email: String,
    val role: FamilyRole = FamilyRole.MEMBER,
    val joinedAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "sync_metadata")
data class SyncMetadataEntity(
    @PrimaryKey val entityType: String,
    val lastSyncedAt: Long = 0L,
    val pendingCount: Int = 0,
    val conflictCount: Int = 0,
    val lastError: String? = null
)

@Entity(
    tableName = "chat_conversations",
    indices = [Index(value = ["ownerUid", "updatedAt"])]
)
data class ChatConversationEntity(
    @PrimaryKey val id: String,
    val ownerUid: String,
    val title: String,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "chat_messages",
    foreignKeys = [
        ForeignKey(
            entity = ChatConversationEntity::class,
            parentColumns = ["id"],
            childColumns = ["conversationId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["conversationId", "createdAt"])]
)
data class ChatMessageEntity(
    @PrimaryKey val id: String,
    val conversationId: String,
    val role: String, // "user", "assistant", "system"
    val content: String,
    val proposalJson: String? = null,
    val proposalExecuted: Boolean = false,
    val isError: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "search_history",
    indices = [Index(value = ["ownerUid", "query"], unique = true)]
)
data class SearchHistoryEntity(
    @PrimaryKey val id: String,
    val ownerUid: String,
    val query: String,
    val usedAt: Long = System.currentTimeMillis()
)
