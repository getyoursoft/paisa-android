package com.paisa.finance.domain.logic

import com.paisa.finance.core.common.CurrencyFormatter
import com.paisa.finance.domain.model.AnalyticsSnapshot
import com.paisa.finance.domain.model.FinancialInsight
import com.paisa.finance.domain.model.TransactionType
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object AnalyticsEngine {

    data class TxRecord(
        val type: TransactionType,
        val amountPaise: Long,
        val dateMillis: Long,
        val categoryName: String,
        val categoryColor: Long,
        val isDeleted: Boolean = false
    )

    data class AccountRecord(
        val name: String,
        val balancePaise: Long,
        val colorHex: Long
    )

    private val dayFormatter = DateTimeFormatter.ofPattern("d", Locale.ENGLISH)
    private val monthShortFormatter = DateTimeFormatter.ofPattern("MMM", Locale.ENGLISH)

    fun compute(
        transactions: List<TxRecord>,
        accounts: List<AccountRecord>,
        currencyCode: String = "INR",
        referenceMonth: YearMonth = YearMonth.now(),
        zone: ZoneId = ZoneId.systemDefault()
    ): AnalyticsSnapshot {
        val active = transactions.filter { !it.isDeleted }
        val totalIncome = active.filter { it.type == TransactionType.INCOME }.sumOf { it.amountPaise }
        val totalExpense = active.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountPaise }
        val netSavings = totalIncome - totalExpense

        // Daily spending (last 10 days up to reference month end or today)
        val endDay = minOf(referenceMonth.atEndOfMonth(), LocalDate.now(zone))
        val dailyMap = mutableMapOf<LocalDate, Long>()
        for (i in 9 downTo 0) {
            dailyMap[endDay.minusDays(i.toLong())] = 0L
        }
        active.filter { it.type == TransactionType.EXPENSE }.forEach { tx ->
            val d = Instant.ofEpochMilli(tx.dateMillis).atZone(zone).toLocalDate()
            if (d in dailyMap) {
                dailyMap[d] = (dailyMap[d] ?: 0L) + tx.amountPaise
            }
        }
        val dailySpending = dailyMap.entries.map { it.key.format(dayFormatter) to it.value }

        // Weekly spending (last 4 weeks ending on endDay)
        val weeklySpending = (3 downTo 0).map { weeksAgo ->
            val wEnd = endDay.minusDays((weeksAgo * 7).toLong())
            val wStart = wEnd.minusDays(6)
            val sum = active.filter { tx ->
                tx.type == TransactionType.EXPENSE &&
                    Instant.ofEpochMilli(tx.dateMillis).atZone(zone).toLocalDate().let {
                        !it.isBefore(wStart) && !it.isAfter(wEnd)
                    }
            }.sumOf { it.amountPaise }
            "W${4 - weeksAgo}" to sum
        }

        // Monthly income vs expense (last 6 months ending at referenceMonth)
        val monthlyComparison = (5 downTo 0).map { offset ->
            val ym = referenceMonth.minusMonths(offset.toLong())
            val monthTxs = active.filter {
                val d = Instant.ofEpochMilli(it.dateMillis).atZone(zone).toLocalDate()
                YearMonth.from(d) == ym
            }
            val inc = monthTxs.filter { it.type == TransactionType.INCOME }.sumOf { it.amountPaise }
            val exp = monthTxs.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountPaise }
            Triple(ym.format(monthShortFormatter), inc, exp)
        }

        // Yearly spending (grouped by year, last 3 years)
        val currYear = referenceMonth.year
        val yearlySpending = (currYear - 2..currYear).map { y ->
            val sum = active.filter {
                it.type == TransactionType.EXPENSE &&
                    Instant.ofEpochMilli(it.dateMillis).atZone(zone).year == y
            }.sumOf { it.amountPaise }
            y.toString() to sum
        }

        // Category breakdown (expenses only)
        val catTotals = active
            .filter { it.type == TransactionType.EXPENSE }
            .groupBy { it.categoryName }
            .map { (name, list) ->
                Triple(name, list.sumOf { it.amountPaise }, list.first().categoryColor)
            }
            .sortedByDescending { it.second }

        val highestCategories = catTotals.take(5).map { (name, amt, _) ->
            Triple(name, amt, MoneyCalculator.percentage(amt, totalExpense))
        }

        val accountDist = accounts
            .filter { it.balancePaise > 0L }
            .sortedByDescending { it.balancePaise }
            .map { Triple(it.name, it.balancePaise, it.colorHex) }

        val insights = buildHonestInsights(
            totalIncome = totalIncome,
            totalExpense = totalExpense,
            highestCategories = highestCategories,
            monthlyComparison = monthlyComparison,
            currencyCode = currencyCode
        )

        return AnalyticsSnapshot(
            totalIncomePaise = totalIncome,
            totalExpensePaise = totalExpense,
            netSavingsPaise = netSavings,
            dailySpending = dailySpending,
            weeklySpending = weeklySpending,
            monthlyComparison = monthlyComparison,
            yearlySpending = yearlySpending,
            categoryBreakdown = catTotals,
            accountDistribution = accountDist,
            highestCategories = highestCategories,
            insights = insights
        )
    }

    /**
     * Generates factual insights strictly derived from recorded database figures.
     * Never fabricates numbers or investment advice.
     */
    private fun buildHonestInsights(
        totalIncome: Long,
        totalExpense: Long,
        highestCategories: List<Triple<String, Long, Int>>,
        monthlyComparison: List<Triple<String, Long, Long>>,
        currencyCode: String
    ): List<FinancialInsight> {
        val insights = mutableListOf<FinancialInsight>()
        if (totalIncome == 0L && totalExpense == 0L) {
            return listOf(
                FinancialInsight(
                    title = "No activity recorded yet",
                    description = "Add income or expense entries to unlock factual spending trends and category insights."
                )
            )
        }
        highestCategories.firstOrNull()?.let { (name, amt, pct) ->
            insights += FinancialInsight(
                title = "Top category: $name ($pct%)",
                description = "You recorded ${CurrencyFormatter.format(amt, currencyCode, showDecimals = false)} in $name during the selected period."
            )
        }
        if (totalIncome > 0L) {
            val saved = totalIncome - totalExpense
            if (saved >= 0L) {
                val savePct = MoneyCalculator.percentage(saved, totalIncome)
                insights += FinancialInsight(
                    title = "Saved $savePct% of recorded income",
                    description = "Net cashflow is ${CurrencyFormatter.format(saved, currencyCode, showDecimals = false)} positive."
                )
            } else {
                insights += FinancialInsight(
                    title = "Expenses exceed recorded income",
                    description = "Recorded outflows are ${CurrencyFormatter.format(-saved, currencyCode, showDecimals = false)} higher than inflows.",
                    isWarning = true
                )
            }
        }
        if (monthlyComparison.size >= 2) {
            val prev = monthlyComparison[monthlyComparison.size - 2].third
            val curr = monthlyComparison.last().third
            if (prev > 0L && curr > 0L) {
                val diff = curr - prev
                val pct = MoneyCalculator.percentage(kotlin.math.abs(diff), prev)
                if (diff > 0L) {
                    insights += FinancialInsight(
                        title = "Spending up $pct% vs last month",
                        description = "Recorded expenses increased by ${CurrencyFormatter.format(diff, currencyCode, showDecimals = false)} compared to ${monthlyComparison[monthlyComparison.size - 2].first}.",
                        isWarning = pct >= 25
                    )
                } else if (diff < 0L) {
                    insights += FinancialInsight(
                        title = "Spending down $pct% vs last month",
                        description = "You spent ${CurrencyFormatter.format(-diff, currencyCode, showDecimals = false)} less than in ${monthlyComparison[monthlyComparison.size - 2].first}."
                    )
                }
            }
        }
        return insights
    }
}
