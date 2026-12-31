package com.paisa.finance.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.paisa.finance.data.local.dao.AccountDao
import com.paisa.finance.data.local.dao.BudgetDao
import com.paisa.finance.data.local.dao.CategoryDao
import com.paisa.finance.data.local.dao.ChatDao
import com.paisa.finance.data.local.dao.DebtDao
import com.paisa.finance.data.local.dao.FamilyDao
import com.paisa.finance.data.local.dao.RecurringDao
import com.paisa.finance.data.local.dao.ReminderDao
import com.paisa.finance.data.local.dao.SavingsGoalDao
import com.paisa.finance.data.local.dao.SearchHistoryDao
import com.paisa.finance.data.local.dao.SyncMetadataDao
import com.paisa.finance.data.local.dao.TransactionDao
import com.paisa.finance.data.local.dao.UserProfileDao
import com.paisa.finance.data.local.entity.AccountEntity
import com.paisa.finance.data.local.entity.BudgetAlertLogEntity
import com.paisa.finance.data.local.entity.BudgetEntity
import com.paisa.finance.data.local.entity.CategoryEntity
import com.paisa.finance.data.local.entity.ChatConversationEntity
import com.paisa.finance.data.local.entity.ChatMessageEntity
import com.paisa.finance.data.local.entity.DebtEntity
import com.paisa.finance.data.local.entity.DebtPaymentEntity
import com.paisa.finance.data.local.entity.FamilyEntity
import com.paisa.finance.data.local.entity.FamilyMemberEntity
import com.paisa.finance.data.local.entity.GoalContributionEntity
import com.paisa.finance.data.local.entity.RecurringExecutionEntity
import com.paisa.finance.data.local.entity.RecurringTransactionEntity
import com.paisa.finance.data.local.entity.ReminderEntity
import com.paisa.finance.data.local.entity.SavingsGoalEntity
import com.paisa.finance.data.local.entity.SearchHistoryEntity
import com.paisa.finance.data.local.entity.SyncMetadataEntity
import com.paisa.finance.data.local.entity.TransactionEntity
import com.paisa.finance.data.local.entity.UserProfileEntity

@Database(
    entities = [
        UserProfileEntity::class,
        AccountEntity::class,
        CategoryEntity::class,
        TransactionEntity::class,
        BudgetEntity::class,
        BudgetAlertLogEntity::class,
        RecurringTransactionEntity::class,
        RecurringExecutionEntity::class,
        SavingsGoalEntity::class,
        GoalContributionEntity::class,
        ReminderEntity::class,
        DebtEntity::class,
        DebtPaymentEntity::class,
        FamilyEntity::class,
        FamilyMemberEntity::class,
        SyncMetadataEntity::class,
        ChatConversationEntity::class,
        ChatMessageEntity::class,
        SearchHistoryEntity::class
    ],
    version = 2,
    exportSchema = true
)
@TypeConverters(PaisaTypeConverters::class)
abstract class PaisaDatabase : RoomDatabase() {
    abstract fun userProfileDao(): UserProfileDao
    abstract fun accountDao(): AccountDao
    abstract fun categoryDao(): CategoryDao
    abstract fun transactionDao(): TransactionDao
    abstract fun budgetDao(): BudgetDao
    abstract fun recurringDao(): RecurringDao
    abstract fun savingsGoalDao(): SavingsGoalDao
    abstract fun reminderDao(): ReminderDao
    abstract fun debtDao(): DebtDao
    abstract fun familyDao(): FamilyDao
    abstract fun syncMetadataDao(): SyncMetadataDao
    abstract fun chatDao(): ChatDao
    abstract fun searchHistoryDao(): SearchHistoryDao

    companion object {
        const val DB_NAME = "paisa_finance.db"

        /**
         * Preserves all existing user financial data when upgrading from schema v1 to v2.
         * Never drops tables or deletes user records.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `search_history` (
                        `id` TEXT NOT NULL,
                        `ownerUid` TEXT NOT NULL,
                        `query` TEXT NOT NULL,
                        `usedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_search_history_ownerUid_query` ON `search_history` (`ownerUid`, `query`)"
                )
            }
        }
    }
}
