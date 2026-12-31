package com.paisa.finance.presentation.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.paisa.finance.core.common.DateUtils
import com.paisa.finance.core.preferences.UserPreferencesStore
import com.paisa.finance.data.local.entity.AccountEntity
import com.paisa.finance.data.local.entity.CategoryEntity
import com.paisa.finance.data.local.entity.ReminderEntity
import com.paisa.finance.data.local.entity.SavingsGoalEntity
import com.paisa.finance.data.local.entity.TransactionEntity
import com.paisa.finance.data.repository.AuthRepository
import com.paisa.finance.data.repository.AuthSessionState
import com.paisa.finance.data.repository.LedgerRepository
import com.paisa.finance.data.repository.PlanningRepository
import com.paisa.finance.domain.logic.AnalyticsEngine
import com.paisa.finance.domain.logic.MoneyCalculator
import com.paisa.finance.domain.model.BudgetStatus
import com.paisa.finance.domain.model.DashboardSection
import com.paisa.finance.domain.model.FinancialInsight
import com.paisa.finance.domain.model.TransactionType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.YearMonth
import javax.inject.Inject

data class DashboardUiState(
    val isLoading: Boolean = true,
    val selectedMonth: YearMonth = YearMonth.now(),
    val selectedAccountId: String? = null,
    val accounts: List<AccountEntity> = emptyList(),
    val categoriesById: Map<String, CategoryEntity> = emptyMap(),
    val totalBalancePaise: Long = 0L,
    val monthlyIncomePaise: Long = 0L,
    val monthlyExpensePaise: Long = 0L,
    val todayExpensePaise: Long = 0L,
    val overallBudget: BudgetStatus? = null,
    val budgetStatuses: List<BudgetStatus> = emptyList(),
    val expenseByCategory: List<Triple<String, Long, Long>> = emptyList(),
    val recentTransactions: List<TransactionEntity> = emptyList(),
    val upcomingBills: List<ReminderEntity> = emptyList(),
    val savingsGoals: List<SavingsGoalEntity> = emptyList(),
    val insights: List<FinancialInsight> = emptyList(),
    val hiddenSections: Set<String> = emptySet(),
    val currencyCode: String = "INR",
    val hideBalances: Boolean = false,
    val language: String = "en",
    val userName: String = "User"
)

@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val ledgerRepository: LedgerRepository,
    private val planningRepository: PlanningRepository,
    private val preferencesStore: UserPreferencesStore
) : ViewModel() {

    private val _selectedMonth = MutableStateFlow(YearMonth.now())
    private val _selectedAccountId = MutableStateFlow<String?>(null)

    val uiState: StateFlow<DashboardUiState> = authRepository.sessionState
        .flatMapLatest { session ->
            val profile = (session as? AuthSessionState.Authenticated)?.profile
                ?: return@flatMapLatest flowOf(DashboardUiState(isLoading = false))
            val uid = profile.uid
            combine(
                combine(
                    ledgerRepository.observeActiveAccounts(uid),
                    ledgerRepository.observeCategories(uid),
                    ledgerRepository.observeTransactions(uid),
                    ledgerRepository.observeBudgets(uid),
                    planningRepository.observeUpcomingReminders(uid)
                ) { accounts, categories, txs, budgets, reminders ->
                    DataBundle(accounts, categories, txs, budgets, reminders)
                },
                combine(
                    planningRepository.observeGoals(uid),
                    preferencesStore.preferencesFlow,
                    _selectedMonth,
                    _selectedAccountId
                ) { goals, prefs, month, accountId ->
                    FilterBundle(goals, prefs, month, accountId)
                }
            ) { data, filter ->
                val catsById = data.categories.associateBy { it.id }
                val filteredAccounts = if (filter.accountId != null) {
                    data.accounts.filter { it.id == filter.accountId }
                } else data.accounts
                val totalBal = filteredAccounts.sumOf { it.currentBalancePaise }

                val (mStart, mEnd) = DateUtils.monthBounds(filter.month)
                val (tStart, tEnd) = DateUtils.todayBounds()

                val acctTxs = if (filter.accountId != null) {
                    data.txs.filter { it.accountId == filter.accountId || it.transferToAccountId == filter.accountId }
                } else data.txs

                val monthTxs = acctTxs.filter { it.dateMillis in mStart..mEnd }
                val monthInputs = monthTxs.map {
                    MoneyCalculator.TxBalanceInput(it.type, it.amountPaise, it.accountId, it.transferToAccountId, it.isDeleted)
                }
                val monthlyIncome = MoneyCalculator.totalIncome(monthInputs)
                val monthlyExpense = MoneyCalculator.totalExpense(monthInputs)
                val todayExpense = acctTxs
                    .filter { it.type == TransactionType.EXPENSE && it.dateMillis in tStart..tEnd }
                    .sumOf { it.amountPaise }

                val monthKey = DateUtils.monthKey(filter.month)
                val activeBudgets = data.budgets.filter { it.monthKey == monthKey || it.monthKey == null }
                val budgetStatuses = ledgerRepository.computeBudgetStatuses(activeBudgets, data.txs, catsById)
                val overallBudget = budgetStatuses.firstOrNull { it.categoryId == null }

                val catBreakdown = monthTxs
                    .filter { it.type == TransactionType.EXPENSE }
                    .groupBy { it.categoryId }
                    .map { (catId, list) ->
                        val cat = catsById[catId]
                        Triple(cat?.name ?: "Other", list.sumOf { it.amountPaise }, cat?.colorHex ?: 0xFF64748BL)
                    }
                    .sortedByDescending { it.second }

                val analytics = AnalyticsEngine.compute(
                    transactions = data.txs.map {
                        AnalyticsEngine.TxRecord(
                            type = it.type,
                            amountPaise = it.amountPaise,
                            dateMillis = it.dateMillis,
                            categoryName = catsById[it.categoryId]?.name ?: "Other",
                            categoryColor = catsById[it.categoryId]?.colorHex ?: 0xFF64748BL,
                            isDeleted = it.isDeleted
                        )
                    },
                    accounts = data.accounts.map {
                        AnalyticsEngine.AccountRecord(it.name, it.currentBalancePaise, it.colorHex)
                    },
                    currencyCode = filter.prefs.currencyCode,
                    referenceMonth = filter.month
                )

                DashboardUiState(
                    isLoading = false,
                    selectedMonth = filter.month,
                    selectedAccountId = filter.accountId,
                    accounts = data.accounts,
                    categoriesById = catsById,
                    totalBalancePaise = totalBal,
                    monthlyIncomePaise = monthlyIncome,
                    monthlyExpensePaise = monthlyExpense,
                    todayExpensePaise = todayExpense,
                    overallBudget = overallBudget,
                    budgetStatuses = budgetStatuses,
                    expenseByCategory = catBreakdown,
                    recentTransactions = acctTxs.take(8),
                    upcomingBills = data.reminders.take(4),
                    savingsGoals = filter.goals.take(3),
                    insights = analytics.insights.take(3),
                    hiddenSections = filter.prefs.hiddenDashboardSections,
                    currencyCode = filter.prefs.currencyCode,
                    hideBalances = filter.prefs.hideBalances,
                    language = filter.prefs.preferredLanguage,
                    userName = profile.fullName.substringBefore(" ")
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardUiState())

    fun previousMonth() { _selectedMonth.value = _selectedMonth.value.minusMonths(1) }
    fun nextMonth() { _selectedMonth.value = _selectedMonth.value.plusMonths(1) }
    fun selectAccount(accountId: String?) { _selectedAccountId.value = accountId }

    fun toggleHideBalances() {
        viewModelScope.launch { preferencesStore.setHideBalances(!uiState.value.hideBalances) }
    }

    fun toggleSection(section: DashboardSection, visible: Boolean) {
        viewModelScope.launch { preferencesStore.toggleDashboardSection(section, visible) }
    }

    private data class DataBundle(
        val accounts: List<AccountEntity>,
        val categories: List<CategoryEntity>,
        val txs: List<TransactionEntity>,
        val budgets: List<com.paisa.finance.data.local.entity.BudgetEntity>,
        val reminders: List<ReminderEntity>
    )

    private data class FilterBundle(
        val goals: List<SavingsGoalEntity>,
        val prefs: com.paisa.finance.core.preferences.UserPreferences,
        val month: YearMonth,
        val accountId: String?
    )
}
