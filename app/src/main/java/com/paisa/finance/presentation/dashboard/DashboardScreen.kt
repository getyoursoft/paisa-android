package com.paisa.finance.presentation.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBackIos
import androidx.compose.material.icons.automirrored.rounded.ArrowForwardIos
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.paisa.finance.core.common.CurrencyFormatter
import com.paisa.finance.core.common.DateUtils
import com.paisa.finance.core.common.PaisaCopy
import com.paisa.finance.core.ui.components.AnimatedBalance
import com.paisa.finance.core.ui.components.AnshIdentityOrb
import com.paisa.finance.core.ui.components.ChartSlice
import com.paisa.finance.core.ui.components.EmptyState
import com.paisa.finance.core.ui.components.FinancialDonutChart
import com.paisa.finance.core.ui.components.GlassBottomSheet
import com.paisa.finance.core.ui.components.GlassCard
import com.paisa.finance.core.ui.components.GlassIconButton
import com.paisa.finance.core.ui.components.GlassProgressBar
import com.paisa.finance.core.ui.components.LoadingState
import com.paisa.finance.core.ui.components.ResponsiveBox
import com.paisa.finance.core.ui.components.TransactionCard
import com.paisa.finance.core.ui.components.TransactionCardItem
import com.paisa.finance.core.ui.theme.PaisaTheme
import com.paisa.finance.domain.logic.MoneyCalculator
import com.paisa.finance.domain.model.DashboardSection
import com.paisa.finance.presentation.navigation.PaisaRoute

@Composable
fun DashboardScreen(
    onNavigate: (String) -> Unit,
    onEditTransaction: (String) -> Unit,
    onViewTransaction: (String) -> Unit,
    viewModel: DashboardViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = PaisaTheme.colors
    var showCustomizeSheet by remember { mutableStateOf(false) }

    if (state.isLoading) {
        LoadingState(modifier = Modifier.statusBarsPadding().padding(top = 24.dp))
        return
    }

    val accountsById = remember(state.accounts) { state.accounts.associateBy { it.id } }
    fun visible(section: DashboardSection) = section.key !in state.hiddenSections

    ResponsiveBox(maxContentWidth = 840.dp, modifier = Modifier.statusBarsPadding()) { info ->
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = info.horizontalPadding, end = info.horizontalPadding, top = 12.dp, bottom = 116.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header Bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = PaisaCopy.pick(state.language, "Namaste, ${state.userName}", "नमस्ते, ${state.userName}"),
                        style = MaterialTheme.typography.headlineMedium,
                        color = colors.textPrimary
                    )
                    Text(
                        text = PaisaCopy.pick(state.language, "Your Money. Your Control.", "आपका पैसा। आपका नियंत्रण।"),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.emeraldAccent
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassIconButton(
                        icon = if (state.hideBalances) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                        contentDescription = "Toggle balance visibility",
                        onClick = viewModel::toggleHideBalances
                    )
                    GlassIconButton(
                        icon = Icons.Rounded.Tune,
                        contentDescription = "Customize dashboard",
                        onClick = { showCustomizeSheet = true }
                    )
                    GlassIconButton(
                        icon = Icons.Rounded.AutoAwesome,
                        contentDescription = "Open ANSH AI",
                        tint = colors.emeraldAccent,
                        onClick = { onNavigate(PaisaRoute.ANSH) }
                    )
                }
            }
        }

        // Month Selector
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                GlassCard(
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBackIos,
                            contentDescription = "Previous month",
                            tint = colors.textSecondary,
                            modifier = Modifier.size(16.dp).clickable { viewModel.previousMonth() }
                        )
                        Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = colors.emeraldAccent, modifier = Modifier.size(16.dp))
                        Text(DateUtils.formatMonthYear(state.selectedMonth), style = MaterialTheme.typography.labelLarge, color = colors.textPrimary)
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowForwardIos,
                            contentDescription = "Next month",
                            tint = colors.textSecondary,
                            modifier = Modifier.size(16.dp).clickable { viewModel.nextMonth() }
                        )
                    }
                }
                Text(
                    text = "Today: ${CurrencyFormatter.format(state.todayExpensePaise, state.currencyCode, showDecimals = false, masked = state.hideBalances)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.expense
                )
            }
        }

        // Account Filter Chips
        if (state.accounts.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChipPill("All Accounts", state.selectedAccountId == null) { viewModel.selectAccount(null) }
                    state.accounts.forEach { acc ->
                        FilterChipPill(acc.name, state.selectedAccountId == acc.id) { viewModel.selectAccount(acc.id) }
                    }
                }
            }
        }

        // Hero Balance Command Card
        item {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                accentGlow = colors.emeraldAccent,
                contentPadding = PaddingValues(20.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = PaisaCopy.pick(state.language, "TOTAL BALANCE", "कुल बैलेंस"),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    AnimatedBalance(
                        amountPaise = state.totalBalancePaise,
                        currencyCode = state.currencyCode,
                        masked = state.hideBalances,
                        style = if (info.isNarrowPhone) MaterialTheme.typography.displayMedium else MaterialTheme.typography.displayLarge,
                        color = colors.textPrimary
                    )
                    if (visible(DashboardSection.MONTHLY_SUMMARY)) {
                        Spacer(modifier = Modifier.height(16.dp))
                        val remBudget = state.overallBudget?.remainingPaise
                        if (info.isNarrowPhone) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    StatPill(
                                        label = PaisaCopy.pick(state.language, "Income", "आय"),
                                        value = CurrencyFormatter.format(state.monthlyIncomePaise, state.currencyCode, showDecimals = false, masked = state.hideBalances),
                                        color = colors.income,
                                        modifier = Modifier.weight(1f)
                                    )
                                    StatPill(
                                        label = PaisaCopy.pick(state.language, "Expenses", "खर्च"),
                                        value = CurrencyFormatter.format(state.monthlyExpensePaise, state.currencyCode, showDecimals = false, masked = state.hideBalances),
                                        color = colors.expense,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                StatPill(
                                    label = PaisaCopy.pick(state.language, "Budget Left", "शेष बजट"),
                                    value = remBudget?.let { CurrencyFormatter.format(it, state.currencyCode, showDecimals = false, masked = state.hideBalances) } ?: "Not set",
                                    color = if (remBudget != null && remBudget < 0L) colors.expense else colors.emeraldAccent,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        } else {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                StatPill(
                                    label = PaisaCopy.pick(state.language, "Income", "आय"),
                                    value = CurrencyFormatter.format(state.monthlyIncomePaise, state.currencyCode, showDecimals = false, masked = state.hideBalances),
                                    color = colors.income,
                                    modifier = Modifier.weight(1f)
                                )
                                StatPill(
                                    label = PaisaCopy.pick(state.language, "Expenses", "खर्च"),
                                    value = CurrencyFormatter.format(state.monthlyExpensePaise, state.currencyCode, showDecimals = false, masked = state.hideBalances),
                                    color = colors.expense,
                                    modifier = Modifier.weight(1f)
                                )
                                StatPill(
                                    label = PaisaCopy.pick(state.language, "Budget Left", "शेष बजट"),
                                    value = remBudget?.let { CurrencyFormatter.format(it, state.currencyCode, showDecimals = false, masked = state.hideBalances) } ?: "Not set",
                                    color = if (remBudget != null && remBudget < 0L) colors.expense else colors.emeraldAccent,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Quick Actions Grid
        if (visible(DashboardSection.QUICK_ACTIONS)) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickActionTile("Add", Icons.Rounded.Add, colors.emeraldAccent) { onNavigate(PaisaRoute.ADD_TRANSACTION) }
                    QuickActionTile("Accounts", Icons.Rounded.AccountBalanceWallet, colors.transfer) { onNavigate(PaisaRoute.ACCOUNTS) }
                    QuickActionTile("Savings", Icons.Rounded.Savings, Color(0xFFF5B841)) { onNavigate(PaisaRoute.SAVINGS) }
                    QuickActionTile("Udhaar", Icons.Rounded.Handshake, Color(0xFFA78BFA)) { onNavigate(PaisaRoute.UDHAAR) }
                    QuickActionTile("Recurring", Icons.Rounded.Repeat, Color(0xFFFB923C)) { onNavigate(PaisaRoute.RECURRING) }
                    QuickActionTile("Bills", Icons.Rounded.NotificationsActive, Color(0xFFEF6B6B)) { onNavigate(PaisaRoute.REMINDERS) }
                    QuickActionTile("Family", Icons.Rounded.Groups, Color(0xFF2DD4BF)) { onNavigate(PaisaRoute.FAMILY) }
                    QuickActionTile("Transfer", Icons.Rounded.SwapHoriz, colors.transfer) { onNavigate(PaisaRoute.ADD_TRANSACTION) }
                }
            }
        }

        // ANSH AI Entry Card
        if (visible(DashboardSection.ANSH_CARD)) {
            item {
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    accentGlow = colors.emeraldAccent.copy(alpha = 0.7f),
                    onClick = { onNavigate(PaisaRoute.ANSH) }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        AnshIdentityOrb(size = 44.dp, isActive = false)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Ask ANSH", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                            Text(
                                "\"Aaj 150 rupaye food par kharch hue\" or \"Mera budget batao\"",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text("ANSH — Powered by Groq", style = MaterialTheme.typography.labelSmall, color = colors.emeraldAccent)
                        }
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = colors.textSecondary)
                    }
                }
            }
        }

        // Budget Progress
        if (visible(DashboardSection.BUDGET_PROGRESS) && state.budgetStatuses.isNotEmpty()) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), onClick = { onNavigate(PaisaRoute.BUDGETS) }) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionHeader("Budget Progress", "Manage") { onNavigate(PaisaRoute.BUDGETS) }
                        state.budgetStatuses.take(3).forEach { b ->
                            val barColor = when {
                                b.percentageUsed >= 100 -> colors.expense
                                b.percentageUsed >= 75 -> colors.warning
                                else -> colors.emeraldAccent
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(b.name, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                                    Text("${b.percentageUsed}%", style = MaterialTheme.typography.labelMedium, color = barColor)
                                }
                                GlassProgressBar(progress = b.percentageUsed / 100f, color = barColor)
                                Text(
                                    "${CurrencyFormatter.format(b.spentPaise, state.currencyCode, showDecimals = false, masked = state.hideBalances)} of ${CurrencyFormatter.format(b.limitPaise, state.currencyCode, showDecimals = false, masked = state.hideBalances)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textTertiary
                                )
                            }
                        }
                    }
                }
            }
        }

        // Expense Distribution Chart
        if (visible(DashboardSection.EXPENSE_CHART)) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column {
                        SectionHeader("Expense Distribution", "Reports") { onNavigate(PaisaRoute.REPORTS) }
                        Spacer(modifier = Modifier.height(10.dp))
                        FinancialDonutChart(
                            slices = state.expenseByCategory.map { (name, amt, color) ->
                                ChartSlice(name, amt, Color(color))
                            },
                            currencyCode = state.currencyCode,
                            hideBalances = state.hideBalances,
                            centerTitle = "Expenses"
                        )
                    }
                }
            }
        }

        // Upcoming Bills
        if (visible(DashboardSection.UPCOMING_BILLS) && state.upcomingBills.isNotEmpty()) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionHeader("Upcoming Bills", "View all") { onNavigate(PaisaRoute.REMINDERS) }
                        state.upcomingBills.forEach { bill ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(bill.title, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                                    Text("Due ${DateUtils.formatRelativeDate(bill.dueDateMillis)}", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                                }
                                bill.amountPaise?.let {
                                    Text(
                                        CurrencyFormatter.format(it, state.currencyCode, showDecimals = false, masked = state.hideBalances),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colors.warning
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Savings Goals
        if (visible(DashboardSection.SAVINGS_GOALS) && state.savingsGoals.isNotEmpty()) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionHeader("Savings Goals", "View all") { onNavigate(PaisaRoute.SAVINGS) }
                        state.savingsGoals.forEach { goal ->
                            val pct = MoneyCalculator.percentage(goal.savedPaise, goal.targetPaise)
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(goal.name, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                                    Text("$pct%", style = MaterialTheme.typography.labelMedium, color = colors.emeraldAccent)
                                }
                                GlassProgressBar(progress = pct / 100f, color = colors.emeraldAccent)
                            }
                        }
                    }
                }
            }
        }

        // Honest Financial Insights
        if (visible(DashboardSection.INSIGHTS) && state.insights.isNotEmpty()) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Financial Insights", style = MaterialTheme.typography.titleLarge, color = colors.textPrimary)
                        state.insights.forEach { ins ->
                            Column {
                                Text(
                                    ins.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (ins.isWarning) colors.warning else colors.emeraldAccent
                                )
                                Text(ins.description, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                            }
                        }
                    }
                }
            }
        }

        // Recent Transactions
        if (visible(DashboardSection.RECENT_TX)) {
            item {
                SectionHeader("Recent Transactions", "See all") { onNavigate(PaisaRoute.ACTIVITY) }
            }
            if (state.recentTransactions.isEmpty()) {
                item {
                    EmptyState(
                        title = "No transactions yet",
                        subtitle = "Tap + to record your first real income, expense, or account transfer.",
                        actionLabel = "Add Transaction",
                        onAction = { onNavigate(PaisaRoute.ADD_TRANSACTION) }
                    )
                }
            } else {
                items(state.recentTransactions, key = { it.id }) { tx ->
                    val cat = state.categoriesById[tx.categoryId]
                    TransactionCard(
                        item = TransactionCardItem(
                            id = tx.id,
                            title = tx.description,
                            categoryName = cat?.name ?: "Other",
                            categoryIcon = cat?.iconKey ?: "other",
                            categoryColor = cat?.colorHex ?: 0xFF64748BL,
                            accountName = accountsById[tx.accountId]?.name ?: "Account",
                            toAccountName = tx.transferToAccountId?.let { accountsById[it]?.name },
                            amountPaise = tx.amountPaise,
                            type = tx.type,
                            dateMillis = tx.dateMillis,
                            notes = tx.notes,
                            hasReceipt = !tx.receiptUri.isNullOrBlank()
                        ),
                        currencyCode = state.currencyCode,
                        hideBalances = state.hideBalances,
                        onEdit = { onEditTransaction(tx.id) },
                        onViewDetails = { onViewTransaction(tx.id) }
                    )
                }
            }
        }
    }
    }

    if (showCustomizeSheet) {
        GlassBottomSheet(onDismissRequest = { showCustomizeSheet = false }, title = "Customize Dashboard") {
            DashboardSection.entries.forEach { section ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(section.label, style = MaterialTheme.typography.bodyLarge, color = colors.textPrimary)
                    Switch(
                        checked = section.key !in state.hiddenSections,
                        onCheckedChange = { checked -> viewModel.toggleSection(section, checked) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String, actionText: String, onAction: () -> Unit) {
    val colors = PaisaTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(title, style = MaterialTheme.typography.titleLarge, color = colors.textPrimary)
        TextButton(onClick = onAction) {
            Text(actionText, style = MaterialTheme.typography.labelMedium, color = colors.emeraldAccent)
        }
    }
}

@Composable
private fun StatPill(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    val colors = PaisaTheme.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(colors.glassSurfaceSubtle)
            .padding(horizontal = 10.dp, vertical = 9.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = colors.textSecondary, maxLines = 1)
        Spacer(modifier = Modifier.height(2.dp))
        Text(value, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun QuickActionTile(label: String, icon: ImageVector, color: Color, onClick: () -> Unit) {
    val colors = PaisaTheme.colors
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(66.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(color.copy(alpha = 0.16f))
                .border(1.dp, color.copy(alpha = 0.35f), RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = label, tint = color, modifier = Modifier.size(22.dp))
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = colors.textSecondary, maxLines = 1)
    }
}

@Composable
private fun FilterChipPill(label: String, selected: Boolean, onClick: () -> Unit) {
    val colors = PaisaTheme.colors
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (selected) colors.emeraldAccent.copy(alpha = 0.22f) else colors.glassSurface)
            .border(1.dp, if (selected) colors.emeraldAccent else colors.glassBorderTop.copy(alpha = 0.4f), CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = if (selected) colors.emeraldAccent else colors.textSecondary)
    }
}
