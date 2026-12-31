package com.paisa.finance.domain.model

import kotlinx.serialization.Serializable

data class UserProfile(
    val uid: String,
    val fullName: String,
    val email: String,
    val photoUrl: String? = null,
    val preferredLanguage: String = "en",
    val currencyCode: String = "INR",
    val themePreference: String = "DARK",
    val isOfflineLocal: Boolean = false,
    val emailVerified: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

data class AccountSummary(
    val id: String,
    val name: String,
    val type: AccountType,
    val openingBalancePaise: Long,
    val currentBalancePaise: Long,
    val colorHex: Long,
    val iconKey: String,
    val isArchived: Boolean
)

data class BudgetStatus(
    val budgetId: String,
    val name: String,
    val categoryId: String?,
    val categoryName: String?,
    val limitPaise: Long,
    val spentPaise: Long,
    val remainingPaise: Long,
    val percentageUsed: Int,
    val crossedThresholds: List<Int>,
    val period: BudgetPeriod,
    val monthKey: String?,
    val startDateMillis: Long,
    val endDateMillis: Long
)

data class SavingsGoalSummary(
    val id: String,
    val name: String,
    val targetPaise: Long,
    val savedPaise: Long,
    val targetDateMillis: Long?,
    val description: String?,
    val iconKey: String,
    val isCompleted: Boolean,
    val progressPercent: Int
)

data class DebtSummary(
    val id: String,
    val personName: String,
    val direction: DebtDirection,
    val totalPaise: Long,
    val repaidPaise: Long,
    val remainingPaise: Long,
    val dateMillis: Long,
    val dueDateMillis: Long?,
    val notes: String?,
    val isSettled: Boolean
)

@Serializable
data class AnshActionProposal(
    val actionType: String, // "ADD_TRANSACTION", "CREATE_BUDGET", "CREATE_REMINDER", "NAVIGATE"
    val title: String,
    val summary: String,
    val amountPaise: Long? = null,
    val transactionType: TransactionType? = null,
    val categoryName: String? = null,
    val accountName: String? = null,
    val description: String? = null,
    val dateMillis: Long? = null,
    val dueDateMillis: Long? = null,
    val targetRoute: String? = null,
    val isExecuted: Boolean = false
)

data class FinancialInsight(
    val title: String,
    val description: String,
    val isWarning: Boolean = false
)

data class AnalyticsSnapshot(
    val totalIncomePaise: Long,
    val totalExpensePaise: Long,
    val netSavingsPaise: Long,
    val dailySpending: List<Pair<String, Long>>,
    val weeklySpending: List<Pair<String, Long>>,
    val monthlyComparison: List<Triple<String, Long, Long>>, // label, income, expense
    val yearlySpending: List<Pair<String, Long>>,
    val categoryBreakdown: List<Triple<String, Long, Long>>, // name, amountPaise, colorHex
    val accountDistribution: List<Triple<String, Long, Long>>, // name, balancePaise, colorHex
    val highestCategories: List<Triple<String, Long, Int>>, // name, amountPaise, percent
    val insights: List<FinancialInsight>
)
