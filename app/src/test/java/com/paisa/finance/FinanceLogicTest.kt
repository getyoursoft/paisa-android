package com.paisa.finance

import com.paisa.finance.core.common.CurrencyFormatter
import com.paisa.finance.domain.logic.AnalyticsEngine
import com.paisa.finance.domain.logic.AnshCommandParser
import com.paisa.finance.domain.logic.BudgetEngine
import com.paisa.finance.domain.logic.MoneyCalculator
import com.paisa.finance.domain.logic.RecurrenceCalculator
import com.paisa.finance.domain.model.BudgetPeriod
import com.paisa.finance.domain.model.DebtDirection
import com.paisa.finance.domain.model.RecurrenceFrequency
import com.paisa.finance.domain.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class FinanceLogicTest {

    @Test
    fun indianCurrencyFormattingAndPaiseParsingAreExact() {
        assertEquals("₹1,23,456.78", CurrencyFormatter.format(12_345_678L, "INR"))
        assertEquals("₹500.00", CurrencyFormatter.format(50_000L, "INR"))
        assertEquals("₹1,000", CurrencyFormatter.format(100_000L, "INR", showDecimals = false))
        assertEquals("₹••••••", CurrencyFormatter.format(100_000L, "INR", masked = true))
        assertEquals(125_050L, CurrencyFormatter.parseToPaise("1,250.50"))
        assertEquals(15_000L, CurrencyFormatter.parseToPaise("150"))
        assertNull(CurrencyFormatter.parseToPaise("12.345"))
        assertNull(CurrencyFormatter.parseToPaise("-50"))
        assertEquals("1250.50", CurrencyFormatter.paiseToEditableString(125_050L))
        assertEquals("₹1.5L", CurrencyFormatter.formatCompact(15_000_000L, "INR"))
        assertEquals("₹2Cr", CurrencyFormatter.formatCompact(200_000_000_0L, "INR"))
    }

    @Test
    fun accountBalanceAndTransfersExcludeIncomeExpenseInflation() {
        val txs = listOf(
            MoneyCalculator.TxBalanceInput(TransactionType.INCOME, 50_000_00L, "bank"),
            MoneyCalculator.TxBalanceInput(TransactionType.EXPENSE, 12_500_50L, "bank"),
            MoneyCalculator.TxBalanceInput(TransactionType.TRANSFER, 10_000_00L, "bank", transferToAccountId = "cash"),
            MoneyCalculator.TxBalanceInput(TransactionType.EXPENSE, 2_000_00L, "cash"),
            MoneyCalculator.TxBalanceInput(TransactionType.EXPENSE, 999_00L, "cash", isDeleted = true)
        )
        assertEquals(10_000_00L + 50_000_00L - 12_500_50L - 10_000_00L, MoneyCalculator.calculateAccountBalance("bank", 10_000_00L, txs))
        assertEquals(10_000_00L - 2_000_00L, MoneyCalculator.calculateAccountBalance("cash", 0L, txs))
        assertEquals(50_000_00L, MoneyCalculator.totalIncome(txs))
        assertEquals(14_500_50L, MoneyCalculator.totalExpense(txs))
        assertNotNull(MoneyCalculator.validateTransfer("bank", "bank", 5000L))
        assertNotNull(MoneyCalculator.validateTransfer("bank", "cash", 0L))
        assertNull(MoneyCalculator.validateTransfer("bank", "cash", 5000L))
    }

    @Test
    fun budgetEngineDetectsThresholdsAndDeduplicatesAlerts() {
        val status = BudgetEngine.evaluate(
            budgetId = "b1",
            name = "Food",
            categoryId = "cat_food",
            categoryName = "Food",
            limitPaise = 10_000_00L,
            spentPaise = 9_200_00L,
            enabledThresholds = listOf(50, 75, 90, 100),
            period = BudgetPeriod.MONTHLY,
            monthKey = "2026-12",
            startDateMillis = 0L,
            endDateMillis = 100L
        )
        assertEquals(92, status.percentageUsed)
        assertEquals(800_00L, status.remainingPaise)
        assertEquals(listOf(50, 75, 90), status.crossedThresholds)
        assertEquals(90, BudgetEngine.nextThresholdToAlert(status.crossedThresholds, setOf(50, 75)))
        assertNull(BudgetEngine.nextThresholdToAlert(status.crossedThresholds, setOf(50, 75, 90)))
    }

    @Test
    fun recurrenceCalculatorHandlesMonthEndLeapYearsAndIntervals() {
        assertEquals(LocalDate.of(2024, 2, 29), RecurrenceCalculator.nextOccurrenceDate(LocalDate.of(2024, 1, 31), RecurrenceFrequency.MONTHLY))
        assertEquals(LocalDate.of(2026, 1, 8), RecurrenceCalculator.nextOccurrenceDate(LocalDate.of(2026, 1, 1), RecurrenceFrequency.WEEKLY))
        assertEquals(LocalDate.of(2026, 1, 15), RecurrenceCalculator.nextOccurrenceDate(LocalDate.of(2026, 1, 1), RecurrenceFrequency.CUSTOM_DAYS, 14))
        val due = RecurrenceCalculator.dueOccurrences(
            nextDueMillis = 1_000_000L,
            frequency = RecurrenceFrequency.DAILY,
            intervalDays = 1,
            nowMillis = 1_000_000L + 3 * 86_400_000L
        )
        assertEquals(4, due.size)
    }

    @Test
    fun savingsAndUdhaarCalculationsAreAccurate() {
        assertEquals(15_000_00L, MoneyCalculator.savingsSavedPaise(listOf(10_000_00L, 7_000_00L, -2_000_00L)))
        assertEquals(300_00L, MoneyCalculator.debtRemaining(1_000_00L, listOf(400_00L, 300_00L)))
        assertEquals(0L, MoneyCalculator.debtRemaining(1_000_00L, listOf(1_200_00L)))
        val net = MoneyCalculator.netUdhaarPosition(
            listOf(
                Triple(DebtDirection.LENT, 5_000_00L, 1_000_00L),
                Triple(DebtDirection.BORROWED, 2_000_00L, 500_00L)
            )
        )
        assertEquals(2_500_00L, net)
    }

    @Test
    fun analyticsEngineNeverFabricatesAndComputesRealTotals() {
        val empty = AnalyticsEngine.compute(emptyList(), emptyList(), "INR", YearMonth.of(2026, 12))
        assertEquals(0L, empty.totalIncomePaise)
        assertEquals(0L, empty.totalExpensePaise)
        assertTrue(empty.insights.first().title.contains("No activity"))

        val now = System.currentTimeMillis()
        val snap = AnalyticsEngine.compute(
            transactions = listOf(
                AnalyticsEngine.TxRecord(TransactionType.INCOME, 100_000_00L, now, "Salary", 0xFF22C58BL),
                AnalyticsEngine.TxRecord(TransactionType.EXPENSE, 20_000_00L, now, "Rent", 0xFF94A3B8L),
                AnalyticsEngine.TxRecord(TransactionType.TRANSFER, 50_000_00L, now, "Other", 0xFF64748BL)
            ),
            accounts = listOf(AnalyticsEngine.AccountRecord("Bank", 80_000_00L, 0xFF56B4E9L)),
            currencyCode = "INR",
            referenceMonth = YearMonth.now()
        )
        assertEquals(100_000_00L, snap.totalIncomePaise)
        assertEquals(20_000_00L, snap.totalExpensePaise)
        assertEquals(80_000_00L, snap.netSavingsPaise)
        assertEquals("Rent", snap.highestCategories.first().first)
    }

    @Test
    fun anshCommandParserExtractsHinglishExpensesAndSkipsQuestions() {
        val prop = AnshCommandParser.parseUserInputToProposal("Aaj 150 rupaye food par kharch hue.")
        assertNotNull(prop)
        assertEquals("ADD_TRANSACTION", prop!!.actionType)
        assertEquals(15_000L, prop.amountPaise)
        assertEquals(TransactionType.EXPENSE, prop.transactionType)
        assertEquals("Food", prop.categoryName)

        assertNull(AnshCommandParser.parseUserInputToProposal("Ansh, mera is month ka total kharcha kitna hai?"))

        val aiJson = """
            Got it! Please confirm below.
            ```paisa_action
            {"actionType":"ADD_TRANSACTION","title":"Add Grocery","summary":"₹200","amountPaise":20000,"transactionType":"EXPENSE","categoryName":"Groceries","description":"Milk & veggies"}
            ```
        """.trimIndent()
        val parsed = AnshCommandParser.extractProposalFromAiResponse(aiJson)
        assertNotNull(parsed)
        assertEquals(20_000L, parsed!!.amountPaise)
        assertEquals("Groceries", parsed.categoryName)
        assertEquals("Got it! Please confirm below.", AnshCommandParser.stripActionBlock(aiJson))
    }
}
