package com.paisa.finance.di

import android.content.Context
import androidx.room.Room
import com.paisa.finance.data.local.PaisaDatabase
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
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): PaisaDatabase =
        Room.databaseBuilder(context, PaisaDatabase::class.java, PaisaDatabase.DB_NAME)
            .addMigrations(PaisaDatabase.MIGRATION_1_2)
            .build()

    @Provides fun provideUserProfileDao(db: PaisaDatabase): UserProfileDao = db.userProfileDao()
    @Provides fun provideAccountDao(db: PaisaDatabase): AccountDao = db.accountDao()
    @Provides fun provideCategoryDao(db: PaisaDatabase): CategoryDao = db.categoryDao()
    @Provides fun provideTransactionDao(db: PaisaDatabase): TransactionDao = db.transactionDao()
    @Provides fun provideBudgetDao(db: PaisaDatabase): BudgetDao = db.budgetDao()
    @Provides fun provideRecurringDao(db: PaisaDatabase): RecurringDao = db.recurringDao()
    @Provides fun provideSavingsGoalDao(db: PaisaDatabase): SavingsGoalDao = db.savingsGoalDao()
    @Provides fun provideReminderDao(db: PaisaDatabase): ReminderDao = db.reminderDao()
    @Provides fun provideDebtDao(db: PaisaDatabase): DebtDao = db.debtDao()
    @Provides fun provideFamilyDao(db: PaisaDatabase): FamilyDao = db.familyDao()
    @Provides fun provideSyncMetadataDao(db: PaisaDatabase): SyncMetadataDao = db.syncMetadataDao()
    @Provides fun provideChatDao(db: PaisaDatabase): ChatDao = db.chatDao()
    @Provides fun provideSearchHistoryDao(db: PaisaDatabase): SearchHistoryDao = db.searchHistoryDao()

    @Provides
    @Singleton
    fun provideHttpClient(): HttpClient = HttpClient(OkHttp) {
        install(ContentNegotiation) {
            json(Json { ignoreUnknownKeys = true; encodeDefaults = true })
        }
        install(HttpTimeout) {
            requestTimeoutMillis = 60_000L
            connectTimeoutMillis = 15_000L
            socketTimeoutMillis = 60_000L
        }
    }
}
