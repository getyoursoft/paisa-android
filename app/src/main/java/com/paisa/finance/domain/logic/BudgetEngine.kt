package com.paisa.finance.domain.logic

import com.paisa.finance.domain.model.BudgetPeriod
import com.paisa.finance.domain.model.BudgetStatus

object BudgetEngine {

    val allThresholds: List<Int> = listOf(50, 75, 90, 100)

    fun evaluate(
        budgetId: String,
        name: String,
        categoryId: String?,
        categoryName: String?,
        limitPaise: Long,
        spentPaise: Long,
        enabledThresholds: List<Int>,
        period: BudgetPeriod,
        monthKey: String?,
        startDateMillis: Long,
        endDateMillis: Long
    ): BudgetStatus {
        val safeSpent = spentPaise.coerceAtLeast(0L)
        val remaining = limitPaise - safeSpent
        val pct = MoneyCalculator.percentage(safeSpent, limitPaise)
        val crossed = enabledThresholds.filter { it in allThresholds && pct >= it }.sorted()
        return BudgetStatus(
            budgetId = budgetId,
            name = name,
            categoryId = categoryId,
            categoryName = categoryName,
            limitPaise = limitPaise,
            spentPaise = safeSpent,
            remainingPaise = remaining,
            percentageUsed = pct,
            crossedThresholds = crossed,
            period = period,
            monthKey = monthKey,
            startDateMillis = startDateMillis,
            endDateMillis = endDateMillis
        )
    }

    /**
     * Returns only the highest newly crossed threshold that has not yet been alerted,
     * preventing duplicate or noisy budget notifications.
     */
    fun nextThresholdToAlert(
        crossedThresholds: List<Int>,
        alreadyAlertedThresholds: Set<Int>
    ): Int? {
        val unalerted = crossedThresholds.filter { it !in alreadyAlertedThresholds }
        return unalerted.maxOrNull()
    }
}
