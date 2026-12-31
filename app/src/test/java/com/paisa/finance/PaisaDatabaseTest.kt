package com.paisa.finance

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.paisa.finance.data.local.PaisaDatabase
import com.paisa.finance.data.local.SeedData
import com.paisa.finance.data.local.entity.AccountEntity
import com.paisa.finance.data.local.entity.BudgetAlertLogEntity
import com.paisa.finance.data.local.entity.RecurringExecutionEntity
import com.paisa.finance.data.repository.LedgerRepository
import com.paisa.finance.domain.model.AccountType
import com.paisa.finance.domain.model.TransactionType
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PaisaDatabaseTest {

    private lateinit var db: PaisaDatabase
    private lateinit var ledgerRepo: LedgerRepository
    private val uid = "test_user"

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, PaisaDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        ledgerRepo = LedgerRepository(
            db = db,
            accountDao = db.accountDao(),
            categoryDao = db.categoryDao(),
            transactionDao = db.transactionDao(),
            budgetDao = db.budgetDao(),
            searchHistoryDao = db.searchHistoryDao()
        )
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun transactionPersistenceEditTransferAndDeleteMaintainExactBalances() = runTest {
        val cats = SeedData.defaultCategoriesForUser(uid)
        db.categoryDao().insertAllIgnore(cats)
        val bank = AccountEntity("bank_1", uid, "Bank", AccountType.BANK, 100_000_00L, 100_000_00L, 0xFF56B4E9L, "bank")
        val cash = AccountEntity("cash_1", uid, "Cash", AccountType.CASH, 0L, 0L, 0xFF22C58BL, "cash")
        db.accountDao().upsertAll(listOf(bank, cash))

        val foodCat = cats.first { it.name == "Food" }.id
        val added = ledgerRepo.addOrUpdateTransaction(
            uid = uid,
            amountPaise = 250_00L,
            type = TransactionType.EXPENSE,
            categoryId = foodCat,
            accountId = "bank_1",
            dateMillis = System.currentTimeMillis(),
            description = "Lunch"
        )
        assertTrue(added is com.paisa.finance.core.common.AppResult.Success)
        assertEquals(99_750_00L, db.accountDao().getById("bank_1")!!.currentBalancePaise)

        // Atomic transfer between bank and cash
        ledgerRepo.addOrUpdateTransaction(
            uid = uid,
            amountPaise = 5_000_00L,
            type = TransactionType.TRANSFER,
            categoryId = foodCat,
            accountId = "bank_1",
            transferToAccountId = "cash_1",
            dateMillis = System.currentTimeMillis(),
            description = "ATM Withdrawal"
        )
        assertEquals(94_750_00L, db.accountDao().getById("bank_1")!!.currentBalancePaise)
        assertEquals(5_000_00L, db.accountDao().getById("cash_1")!!.currentBalancePaise)

        // Delete lunch -> balance restored
        val txId = (added as com.paisa.finance.core.common.AppResult.Success).data.id
        ledgerRepo.deleteTransaction(txId)
        assertEquals(95_000_00L, db.accountDao().getById("bank_1")!!.currentBalancePaise)
    }

    @Test
    fun duplicatePreventionEnforcedOnRecurringExecutionsAndBudgetAlerts() = runTest {
        val firstExec = db.recurringDao().insertExecutionIgnore(
            RecurringExecutionEntity("e1", "rec1", "rec1_2026-12-01", "tx1", 1000L)
        )
        val dupExec = db.recurringDao().insertExecutionIgnore(
            RecurringExecutionEntity("e2", "rec1", "rec1_2026-12-01", "tx2", 1000L)
        )
        assertTrue(firstExec > 0L)
        assertEquals(-1L, dupExec)

        val firstAlert = db.budgetDao().logAlert(BudgetAlertLogEntity("a1", "b1", 75, "2026-12"))
        val dupAlert = db.budgetDao().logAlert(BudgetAlertLogEntity("a2", "b1", 75, "2026-12"))
        assertTrue(firstAlert > 0L)
        assertEquals(-1L, dupAlert)
    }
}
