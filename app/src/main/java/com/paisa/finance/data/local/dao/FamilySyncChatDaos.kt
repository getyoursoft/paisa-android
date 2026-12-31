package com.paisa.finance.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.paisa.finance.data.local.entity.ChatConversationEntity
import com.paisa.finance.data.local.entity.ChatMessageEntity
import com.paisa.finance.data.local.entity.FamilyEntity
import com.paisa.finance.data.local.entity.FamilyMemberEntity
import com.paisa.finance.data.local.entity.SyncMetadataEntity
import com.paisa.finance.domain.model.FamilyRole
import kotlinx.coroutines.flow.Flow

@Dao
interface FamilyDao {
    @Query("SELECT * FROM families ORDER BY createdAt DESC")
    fun observeFamilies(): Flow<List<FamilyEntity>>

    @Query("SELECT * FROM families WHERE id = :id LIMIT 1")
    suspend fun getFamily(id: String): FamilyEntity?

    @Query("SELECT * FROM families WHERE inviteCode = :code LIMIT 1")
    suspend fun getFamilyByInviteCode(code: String): FamilyEntity?

    @Query("SELECT * FROM family_members WHERE familyId = :familyId ORDER BY role ASC, joinedAt ASC")
    fun observeMembers(familyId: String): Flow<List<FamilyMemberEntity>>

    @Query("SELECT * FROM family_members WHERE familyId = :familyId AND memberUid = :uid LIMIT 1")
    suspend fun getMember(familyId: String, uid: String): FamilyMemberEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFamily(family: FamilyEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMember(member: FamilyMemberEntity)

    @Query("UPDATE family_members SET role = :role, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateMemberRole(id: String, role: FamilyRole, updatedAt: Long)

    @Query("DELETE FROM family_members WHERE id = :id")
    suspend fun removeMember(id: String)

    @Query("DELETE FROM families WHERE id = :familyId")
    suspend fun deleteFamily(familyId: String)
}

@Dao
interface SyncMetadataDao {
    @Query("SELECT * FROM sync_metadata ORDER BY entityType ASC")
    fun observeAll(): Flow<List<SyncMetadataEntity>>

    @Query("SELECT * FROM sync_metadata WHERE entityType = :entityType LIMIT 1")
    suspend fun get(entityType: String): SyncMetadataEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(meta: SyncMetadataEntity)
}

@Dao
interface ChatDao {
    @Query("SELECT * FROM chat_conversations WHERE ownerUid = :uid ORDER BY updatedAt DESC")
    fun observeConversations(uid: String): Flow<List<ChatConversationEntity>>

    @Query("SELECT * FROM chat_messages WHERE conversationId = :conversationId ORDER BY createdAt ASC")
    fun observeMessages(conversationId: String): Flow<List<ChatMessageEntity>>

    @Query("SELECT * FROM chat_messages WHERE conversationId = :conversationId ORDER BY createdAt ASC")
    suspend fun getMessages(conversationId: String): List<ChatMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConversation(conversation: ChatConversationEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMessage(message: ChatMessageEntity)

    @Query("UPDATE chat_messages SET content = :content, proposalJson = :proposalJson, isError = :isError WHERE id = :id")
    suspend fun updateMessage(id: String, content: String, proposalJson: String?, isError: Boolean)

    @Query("UPDATE chat_messages SET proposalExecuted = 1 WHERE id = :id")
    suspend fun markProposalExecuted(id: String)

    @Query("UPDATE chat_conversations SET updatedAt = :updatedAt, title = :title WHERE id = :id")
    suspend fun touchConversation(id: String, title: String, updatedAt: Long)

    @Query("DELETE FROM chat_messages WHERE conversationId = :conversationId")
    suspend fun clearConversationMessages(conversationId: String)

    @Query("DELETE FROM chat_conversations WHERE id = :conversationId")
    suspend fun deleteConversation(conversationId: String)
}
