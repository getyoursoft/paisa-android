package com.paisa.finance.presentation.reports

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.paisa.finance.core.common.AppResult
import com.paisa.finance.core.common.CurrencyFormatter
import com.paisa.finance.core.common.DateUtils
import com.paisa.finance.core.preferences.UserPreferencesStore
import com.paisa.finance.data.repository.AuthRepository
import com.paisa.finance.data.repository.AuthSessionState
import com.paisa.finance.data.repository.BackupRepository
import com.paisa.finance.data.repository.LedgerRepository
import com.paisa.finance.domain.logic.AnalyticsEngine
import com.paisa.finance.domain.model.AnalyticsSnapshot
import com.paisa.finance.core.ui.components.BarDatum
import com.paisa.finance.core.ui.components.ChartSlice
import com.paisa.finance.core.ui.components.FinancialBarChart
import com.paisa.finance.core.ui.components.FinancialDonutChart
import com.paisa.finance.core.ui.components.FinancialTrendChart
import com.paisa.finance.core.ui.components.GlassButton
import com.paisa.finance.core.ui.components.GlassCard
import com.paisa.finance.core.ui.components.GlassProgressBar
import com.paisa.finance.core.ui.components.LoadingState
import com.paisa.finance.core.ui.components.ResponsiveBox
import com.paisa.finance.core.ui.theme.PaisaTheme
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.time.YearMonth
import javax.inject.Inject

data class ReportsUiState(
    val isLoading: Boolean = true,
    val month: YearMonth = YearMonth.now(),
    val snapshot: AnalyticsSnapshot? = null,
    val currencyCode: String = "INR",
    val hideBalances: Boolean = false,
    val exportMessage: String? = null
)

@HiltViewModel
class ReportsViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val ledgerRepository: LedgerRepository,
    private val backupRepository: BackupRepository,
    private val preferencesStore: UserPreferencesStore
) : ViewModel() {

    private val _month = MutableStateFlow(YearMonth.now())
    private val _exportMsg = MutableStateFlow<String?>(null)

    val uiState: StateFlow<ReportsUiState> = authRepository.sessionState
        .flatMapLatest { session ->
            val uid = (session as? AuthSessionState.Authenticated)?.profile?.uid
                ?: return@flatMapLatest flowOf(ReportsUiState(isLoading = false))
            combine(
                ledgerRepository.observeTransactions(uid),
                ledgerRepository.observeActiveAccounts(uid),
                ledgerRepository.observeCategories(uid),
                preferencesStore.preferencesFlow,
                _month,
                _exportMsg
            ) { values ->
                @Suppress("UNCHECKED_CAST")
                val txs = values[0] as List<com.paisa.finance.data.local.entity.TransactionEntity>
                @Suppress("UNCHECKED_CAST")
                val accs = values[1] as List<com.paisa.finance.data.local.entity.AccountEntity>
                @Suppress("UNCHECKED_CAST")
                val cats = values[2] as List<com.paisa.finance.data.local.entity.CategoryEntity>
                val prefs = values[3] as com.paisa.finance.core.preferences.UserPreferences
                val month = values[4] as YearMonth
                val msg = values[5] as String?

                val catsById = cats.associateBy { it.id }
                val snap = AnalyticsEngine.compute(
                    transactions = txs.map {
                        AnalyticsEngine.TxRecord(
                            type = it.type,
                            amountPaise = it.amountPaise,
                            dateMillis = it.dateMillis,
                            categoryName = catsById[it.categoryId]?.name ?: "Other",
                            categoryColor = catsById[it.categoryId]?.colorHex ?: 0xFF64748BL,
                            isDeleted = it.isDeleted
                        )
                    },
                    accounts = accs.map { AnalyticsEngine.AccountRecord(it.name, it.currentBalancePaise, it.colorHex) },
                    currencyCode = prefs.currencyCode,
                    referenceMonth = month
                )
                ReportsUiState(false, month, snap, prefs.currencyCode, prefs.hideBalances, msg)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ReportsUiState())

    fun exportCsv(onReady: (File) -> Unit) {
        val uid = authRepository.currentUid ?: return
        viewModelScope.launch {
            when (val res = backupRepository.exportCsv(uid, uiState.value.currencyCode)) {
                is AppResult.Success -> { _exportMsg.value = "CSV exported."; onReady(res.data) }
                is AppResult.Error -> _exportMsg.value = res.message
            }
        }
    }

    fun exportPdf(onReady: (File) -> Unit) {
        val uid = authRepository.currentUid ?: return
        val ym = uiState.value.month
        val (s, e) = DateUtils.yearBounds(ym.year)
        viewModelScope.launch {
            when (val res = backupRepository.exportPdf(uid, "${ym.year}", uiState.value.currencyCode, s, e)) {
                is AppResult.Success -> { _exportMsg.value = "PDF exported."; onReady(res.data) }
                is AppResult.Error -> _exportMsg.value = res.message
            }
        }
    }
}

@Composable
fun ReportsScreen(viewModel: ReportsViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = PaisaTheme.colors
    val context = LocalContext.current
    var shareError by remember { mutableStateOf<String?>(null) }

    fun shareFile(file: File, mime: String) {
        runCatching {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mime
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Share PAISA Report"))
        }.onFailure { shareError = it.localizedMessage }
    }

    if (state.isLoading || state.snapshot == null) {
        LoadingState(modifier = Modifier.statusBarsPadding())
        return
    }
    val snap = state.snapshot!!

    ResponsiveBox(maxContentWidth = 840.dp, modifier = Modifier.statusBarsPadding()) { info ->
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = info.horizontalPadding, end = info.horizontalPadding, top = 12.dp, bottom = 116.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Financial Analytics", style = MaterialTheme.typography.headlineLarge, color = colors.textPrimary)
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassButton(
                    "Export CSV",
                    leadingIcon = Icons.Rounded.FileDownload,
                    isPrimary = false,
                    onClick = { viewModel.exportCsv { shareFile(it, "text/csv") } },
                    modifier = Modifier.weight(1f)
                )
                GlassButton(
                    "Export PDF",
                    leadingIcon = Icons.Rounded.PictureAsPdf,
                    onClick = { viewModel.exportPdf { shareFile(it, "application/pdf") } },
                    modifier = Modifier.weight(1f)
                )
            }
            (shareError ?: state.exportMessage)?.let {
                Spacer(modifier = Modifier.height(4.dp))
                Text(it, style = MaterialTheme.typography.bodySmall, color = colors.emeraldAccent)
            }
        }

        // Savings Overview
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), accentGlow = colors.emeraldAccent) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("Income", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                        Text(CurrencyFormatter.format(snap.totalIncomePaise, state.currencyCode, showDecimals = false, masked = state.hideBalances), style = MaterialTheme.typography.titleLarge, color = colors.income)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Expenses", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                        Text(CurrencyFormatter.format(snap.totalExpensePaise, state.currencyCode, showDecimals = false, masked = state.hideBalances), style = MaterialTheme.typography.titleLarge, color = colors.expense)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Net Saved", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                        Text(
                            CurrencyFormatter.format(snap.netSavingsPaise, state.currencyCode, showDecimals = false, includeSign = true, masked = state.hideBalances),
                            style = MaterialTheme.typography.titleLarge,
                            color = if (snap.netSavingsPaise >= 0L) colors.emeraldAccent else colors.expense
                        )
                    }
                }
            }
        }

        // Monthly Income vs Expense
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column {
                    Text("Income vs Expense (6 Months)", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                    Spacer(modifier = Modifier.height(10.dp))
                    FinancialBarChart(
                        data = snap.monthlyComparison.map { BarDatum(it.first, it.second, it.third) },
                        primaryColor = colors.income,
                        secondaryColor = colors.expense
                    )
                }
            }
        }

        // Daily Spending Trend
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column {
                    Text("Daily Spending Trend (Last 10 Days)", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                    Spacer(modifier = Modifier.height(10.dp))
                    FinancialTrendChart(
                        data = snap.dailySpending.map { BarDatum(it.first, it.second) },
                        lineColor = colors.expense
                    )
                }
            }
        }

        // Weekly Spending Bars
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column {
                    Text("Weekly Spending", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                    Spacer(modifier = Modifier.height(10.dp))
                    FinancialBarChart(
                        data = snap.weeklySpending.map { BarDatum(it.first, it.second) },
                        primaryColor = colors.warning
                    )
                }
            }
        }

        // Yearly Spending Bars
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column {
                    Text("Yearly Spending Comparison", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                    Spacer(modifier = Modifier.height(10.dp))
                    FinancialBarChart(
                        data = snap.yearlySpending.map { BarDatum(it.first, it.second) },
                        primaryColor = colors.emeraldAccent
                    )
                }
            }
        }

        // Category Distribution
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column {
                    Text("Category Distribution", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                    Spacer(modifier = Modifier.height(10.dp))
                    FinancialDonutChart(
                        slices = snap.categoryBreakdown.map { ChartSlice(it.first, it.second, Color(it.third)) },
                        currencyCode = state.currencyCode,
                        hideBalances = state.hideBalances
                    )
                }
            }
        }

        // Account Distribution
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column {
                    Text("Account Distribution", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                    Spacer(modifier = Modifier.height(10.dp))
                    FinancialDonutChart(
                        slices = snap.accountDistribution.map { ChartSlice(it.first, it.second, Color(it.third)) },
                        currencyCode = state.currencyCode,
                        hideBalances = state.hideBalances,
                        centerTitle = "Balances"
                    )
                }
            }
        }

        // Highest Spending Categories
        if (snap.highestCategories.isNotEmpty()) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Highest Spending Categories", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                        snap.highestCategories.forEach { (name, amt, pct) ->
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(name, style = MaterialTheme.typography.bodyMedium, color = colors.textPrimary)
                                    Text(
                                        "${CurrencyFormatter.format(amt, state.currencyCode, showDecimals = false, masked = state.hideBalances)} ($pct%)",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.textSecondary
                                    )
                                }
                                GlassProgressBar(progress = pct / 100f, color = colors.expense)
                            }
                        }
                    }
                }
            }
        }

        // Honest Insights
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Factual Insights", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                    snap.insights.forEach { ins ->
                        Column {
                            Text(ins.title, style = MaterialTheme.typography.titleSmall, color = if (ins.isWarning) colors.warning else colors.emeraldAccent)
                            Text(ins.description, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                        }
                    }
                }
            }
        }
    }
    }
}
