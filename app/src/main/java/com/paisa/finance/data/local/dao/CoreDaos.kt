package com.paisa.finance.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.paisa.finance.data.local.entity.AccountEntity
import com.paisa.finance.data.local.entity.CategoryEntity
import com.paisa.finance.data.local.entity.UserProfileEntity
import com.paisa.finance.domain.model.CategoryKind
import kotlinx.coroutines.flow.Flow

@Dao
interface UserProfileDao {
    @Query("SELECT * FROM user_profiles WHERE uid = :uid LIMIT 1")
    fun observeProfile(uid: String): Flow<UserProfileEntity?>

    @Query("SELECT * FROM user_profiles WHERE uid = :uid LIMIT 1")
    suspend fun getProfile(uid: String): UserProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(profile: UserProfileEntity)

    @Query("DELETE FROM user_profiles WHERE uid = :uid")
    suspend fun deleteByUid(uid: String)
}

@Dao
interface AccountDao {
    @Query("SELECT * FROM accounts WHERE ownerUid = :uid AND isDeleted = 0 ORDER BY isArchived ASC, createdAt ASC")
    fun observeAccounts(uid: String): Flow<List<AccountEntity>>

    @Query("SELECT * FROM accounts WHERE ownerUid = :uid AND isDeleted = 0 AND isArchived = 0 ORDER BY createdAt ASC")
    fun observeActiveAccounts(uid: String): Flow<List<AccountEntity>>

    @Query("SELECT * FROM accounts WHERE ownerUid = :uid AND isDeleted = 0")
    suspend fun getAccounts(uid: String): List<AccountEntity>

    @Query("SELECT * FROM accounts WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): AccountEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(account: AccountEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(accounts: List<AccountEntity>)

    @Update
    suspend fun update(account: AccountEntity)

    @Query("UPDATE accounts SET currentBalancePaise = :balancePaise, updatedAt = :updatedAt WHERE id = :accountId")
    suspend fun updateBalance(accountId: String, balancePaise: Long, updatedAt: Long)

    @Query("UPDATE accounts SET isArchived = :archived, updatedAt = :updatedAt, syncState = 'PENDING' WHERE id = :accountId")
    suspend fun setArchived(accountId: String, archived: Boolean, updatedAt: Long)

    @Query("SELECT COUNT(*) FROM accounts WHERE ownerUid = :uid AND isDeleted = 0")
    suspend fun countForUser(uid: String): Int
}

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories WHERE ownerUid = :uid AND isDeleted = 0 ORDER BY sortOrder ASC, name ASC")
    fun observeAll(uid: String): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories WHERE ownerUid = :uid AND kind = :kind AND isDeleted = 0 ORDER BY sortOrder ASC, name ASC")
    fun observeByKind(uid: String, kind: CategoryKind): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories WHERE ownerUid = :uid AND isDeleted = 0 ORDER BY sortOrder ASC")
    suspend fun getAll(uid: String): List<CategoryEntity>

    @Query("SELECT * FROM categories WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): CategoryEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(categories: List<CategoryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(category: CategoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(categories: List<CategoryEntity>)

    @Query("UPDATE categories SET usageCount = usageCount + 1, lastUsedAt = :usedAt WHERE id = :categoryId")
    suspend fun recordUsage(categoryId: String, usedAt: Long)

    @Query("UPDATE categories SET sortOrder = :sortOrder, updatedAt = :updatedAt, syncState = 'PENDING' WHERE id = :categoryId")
    suspend fun updateSortOrder(categoryId: String, sortOrder: Int, updatedAt: Long)

    @Query("UPDATE categories SET isDeleted = 1, updatedAt = :updatedAt, syncState = 'PENDING' WHERE id = :categoryId AND isDefault = 0")
    suspend fun softDeleteCustom(categoryId: String, updatedAt: Long): Int

    @Query("SELECT COUNT(*) FROM categories WHERE ownerUid = :uid AND isDeleted = 0")
    suspend fun countForUser(uid: String): Int
}
