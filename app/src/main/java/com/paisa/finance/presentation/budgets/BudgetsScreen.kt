package com.paisa.finance.presentation.budgets

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.paisa.finance.core.common.CurrencyFormatter
import com.paisa.finance.core.preferences.UserPreferencesStore
import com.paisa.finance.core.ui.components.EmptyState
import com.paisa.finance.core.ui.components.GlassBottomSheet
import com.paisa.finance.core.ui.components.GlassButton
import com.paisa.finance.core.ui.components.GlassCard
import com.paisa.finance.core.ui.components.GlassIconButton
import com.paisa.finance.core.ui.components.GlassProgressBar
import com.paisa.finance.core.ui.components.GlassTextField
import com.paisa.finance.core.ui.components.LoadingState
import com.paisa.finance.core.ui.components.ResponsiveBox
import com.paisa.finance.core.ui.theme.PaisaTheme
import com.paisa.finance.data.local.entity.CategoryEntity
import com.paisa.finance.data.repository.AuthRepository
import com.paisa.finance.data.repository.AuthSessionState
import com.paisa.finance.data.repository.LedgerRepository
import com.paisa.finance.domain.model.BudgetPeriod
import com.paisa.finance.domain.model.BudgetStatus
import com.paisa.finance.domain.model.CategoryKind
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.YearMonth
import javax.inject.Inject

data class BudgetsUiState(
    val isLoading: Boolean = true,
    val statuses: List<BudgetStatus> = emptyList(),
    val expenseCategories: List<CategoryEntity> = emptyList(),
    val currencyCode: String = "INR",
    val hideBalances: Boolean = false
)

@HiltViewModel
class BudgetsViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val ledgerRepository: LedgerRepository,
    private val preferencesStore: UserPreferencesStore
) : ViewModel() {

    val uiState: StateFlow<BudgetsUiState> = authRepository.sessionState
        .flatMapLatest { session ->
            val uid = (session as? AuthSessionState.Authenticated)?.profile?.uid
                ?: return@flatMapLatest flowOf(BudgetsUiState(isLoading = false))
            combine(
                ledgerRepository.observeBudgets(uid),
                ledgerRepository.observeTransactions(uid),
                ledgerRepository.observeCategories(uid),
                preferencesStore.preferencesFlow
            ) { budgets, txs, cats, prefs ->
                val catsById = cats.associateBy { it.id }
                BudgetsUiState(
                    isLoading = false,
                    statuses = ledgerRepository.computeBudgetStatuses(budgets, txs, catsById),
                    expenseCategories = cats.filter { it.kind == CategoryKind.EXPENSE },
                    currencyCode = prefs.currencyCode,
                    hideBalances = prefs.hideBalances
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), BudgetsUiState())

    fun saveBudget(
        name: String,
        categoryId: String?,
        limitPaise: Long,
        period: BudgetPeriod,
        t50: Boolean,
        t75: Boolean,
        t90: Boolean,
        t100: Boolean
    ) {
        val uid = authRepository.currentUid ?: return
        viewModelScope.launch {
            ledgerRepository.saveBudget(
                uid = uid,
                name = name,
                categoryId = categoryId,
                limitPaise = limitPaise,
                period = period,
                yearMonth = YearMonth.now(),
                notifyAt50 = t50,
                notifyAt75 = t75,
                notifyAt90 = t90,
                notifyAt100 = t100
            )
        }
    }

    fun deleteBudget(id: String) {
        viewModelScope.launch { ledgerRepository.deleteBudget(id) }
    }
}

@Composable
fun BudgetsScreen(viewModel: BudgetsViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = PaisaTheme.colors
    var showCreate by remember { mutableStateOf(false) }

    if (state.isLoading) {
        LoadingState(modifier = Modifier.statusBarsPadding())
        return
    }

    ResponsiveBox(maxContentWidth = 760.dp, modifier = Modifier.statusBarsPadding()) { info ->
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Budgets", style = MaterialTheme.typography.headlineLarge, color = colors.textPrimary)
            GlassIconButton(Icons.Rounded.Add, "Create budget", { showCreate = true }, tint = colors.emeraldAccent)
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (state.statuses.isEmpty()) {
                item {
                    EmptyState(
                        title = "No budgets yet",
                        subtitle = "Create a monthly overall or category budget with 50%, 75%, 90%, and 100% alerts.",
                        actionLabel = "Create Budget",
                        onAction = { showCreate = true }
                    )
                }
            } else {
                items(state.statuses, key = { it.budgetId }) { b ->
                    val statusColor = when {
                        b.percentageUsed >= 100 -> colors.expense
                        b.percentageUsed >= 75 -> colors.warning
                        else -> colors.emeraldAccent
                    }
                    GlassCard(modifier = Modifier.fillMaxWidth(), accentGlow = statusColor) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(b.name, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                                    Text(
                                        "${b.categoryName ?: "Overall"} • ${b.monthKey ?: b.period.name}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.textSecondary
                                    )
                                }
                                GlassIconButton(
                                    Icons.Rounded.DeleteOutline, "Delete budget",
                                    onClick = { viewModel.deleteBudget(b.budgetId) },
                                    size = 34.dp,
                                    tint = colors.expense
                                )
                            }
                            GlassProgressBar(progress = b.percentageUsed / 100f, color = statusColor, height = 10.dp)
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(
                                    "Spent: ${CurrencyFormatter.format(b.spentPaise, state.currencyCode, showDecimals = false, masked = state.hideBalances)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.textPrimary
                                )
                                Text(
                                    "${b.percentageUsed}%",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = statusColor
                                )
                            }
                            Text(
                                if (b.remainingPaise >= 0L)
                                    "Remaining: ${CurrencyFormatter.format(b.remainingPaise, state.currencyCode, showDecimals = false, masked = state.hideBalances)} of ${CurrencyFormatter.format(b.limitPaise, state.currencyCode, showDecimals = false, masked = state.hideBalances)}"
                                else
                                    "Exceeded by ${CurrencyFormatter.format(-b.remainingPaise, state.currencyCode, showDecimals = false, masked = state.hideBalances)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (b.remainingPaise < 0L) colors.expense else colors.textSecondary
                            )
                        }
                    }
                }
            }
        }
    }
    }

    if (showCreate) {
        var name by remember { mutableStateOf("") }
        var limitText by remember { mutableStateOf("") }
        var selectedCatId by remember { mutableStateOf<String?>(null) }
        var t50 by remember { mutableStateOf(true) }
        var t75 by remember { mutableStateOf(true) }
        var t90 by remember { mutableStateOf(true) }
        var t100 by remember { mutableStateOf(true) }
        var err by remember { mutableStateOf<String?>(null) }

        GlassBottomSheet(onDismissRequest = { showCreate = false }, title = "Create Monthly Budget") {
            GlassTextField(name, { name = it }, label = "Budget Name", placeholder = "e.g. Monthly Budget or Food")
            Spacer(modifier = Modifier.height(10.dp))
            GlassTextField(
                limitText, { limitText = it }, label = "Limit (${state.currencyCode})",
                placeholder = "10000", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text("Scope", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
            Spacer(modifier = Modifier.height(6.dp))
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier.clip(CircleShape)
                        .background(if (selectedCatId == null) colors.emeraldAccent.copy(alpha = 0.22f) else colors.glassSurfaceSubtle)
                        .clickable { selectedCatId = null }.padding(horizontal = 12.dp, vertical = 7.dp)
                ) { Text("Overall", style = MaterialTheme.typography.labelMedium, color = colors.textPrimary) }
                state.expenseCategories.forEach { cat ->
                    Box(
                        modifier = Modifier.clip(CircleShape)
                            .background(if (selectedCatId == cat.id) colors.emeraldAccent.copy(alpha = 0.22f) else colors.glassSurfaceSubtle)
                            .clickable { selectedCatId = cat.id; if (name.isBlank()) name = "${cat.name} Budget" }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    ) { Text(cat.name, style = MaterialTheme.typography.labelMedium, color = colors.textPrimary) }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text("Alert Thresholds (deduplicated)", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(t50, { t50 = it }); Text("50%", style = MaterialTheme.typography.bodySmall) }
                Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(t75, { t75 = it }); Text("75%", style = MaterialTheme.typography.bodySmall) }
                Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(t90, { t90 = it }); Text("90%", style = MaterialTheme.typography.bodySmall) }
                Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(t100, { t100 = it }); Text("100%", style = MaterialTheme.typography.bodySmall) }
            }
            err?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = colors.expense) }
            Spacer(modifier = Modifier.height(12.dp))
            GlassButton(
                "Save Budget",
                onClick = {
                    val paise = CurrencyFormatter.parseToPaise(limitText)
                    if (paise == null || paise <= 0L) {
                        err = "Enter a valid budget limit."
                    } else {
                        viewModel.saveBudget(name, selectedCatId, paise, BudgetPeriod.MONTHLY, t50, t75, t90, t100)
                        showCreate = false
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
