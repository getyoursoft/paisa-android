package com.paisa.finance.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class TransactionType {
    INCOME,
    EXPENSE,
    TRANSFER
}

@Serializable
enum class CategoryKind {
    EXPENSE,
    INCOME
}

@Serializable
enum class AccountType {
    CASH,
    BANK,
    UPI,
    SAVINGS,
    CUSTOM
}

@Serializable
enum class BudgetPeriod {
    MONTHLY,
    CUSTOM
}

@Serializable
enum class RecurrenceFrequency {
    DAILY,
    WEEKLY,
    MONTHLY,
    YEARLY,
    CUSTOM_DAYS
}

@Serializable
enum class DebtDirection {
    LENT,     // Money given to someone (receivable)
    BORROWED  // Money borrowed from someone (payable)
}

@Serializable
enum class FamilyRole {
    OWNER,
    ADMIN,
    MEMBER
}

@Serializable
enum class SyncState {
    PENDING,
    SYNCED,
    CONFLICT
}

@Serializable
enum class AiMode {
    PROXY,
    BYOK
}

enum class DashboardSection(val key: String, val label: String) {
    QUICK_ACTIONS("quick_actions", "Quick Actions"),
    MONTHLY_SUMMARY("monthly_summary", "Monthly Summary"),
    BUDGET_PROGRESS("budget_progress", "Budget Progress"),
    EXPENSE_CHART("expense_chart", "Expense Distribution"),
    UPCOMING_BILLS("upcoming_bills", "Upcoming Bills"),
    SAVINGS_GOALS("savings_goals", "Savings Goals"),
    INSIGHTS("insights", "Financial Insights"),
    ANSH_CARD("ansh_card", "ANSH Assistant"),
    RECENT_TX("recent_tx", "Recent Transactions")
}

enum class SortOrder {
    DATE_DESC,
    DATE_ASC,
    AMOUNT_DESC,
    AMOUNT_ASC
}
