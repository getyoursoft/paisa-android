package com.paisa.finance.presentation.planning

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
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
import com.paisa.finance.core.common.DateUtils
import com.paisa.finance.core.preferences.UserPreferencesStore
import com.paisa.finance.core.ui.components.EmptyState
import com.paisa.finance.core.ui.components.GlassBottomSheet
import com.paisa.finance.core.ui.components.GlassButton
import com.paisa.finance.core.ui.components.GlassCard
import com.paisa.finance.core.ui.components.GlassIconButton
import com.paisa.finance.core.ui.components.GlassProgressBar
import com.paisa.finance.core.ui.components.GlassTextField
import com.paisa.finance.core.ui.theme.PaisaTheme
import com.paisa.finance.data.local.entity.AccountEntity
import com.paisa.finance.data.local.entity.CategoryEntity
import com.paisa.finance.data.local.entity.DebtEntity
import com.paisa.finance.data.local.entity.RecurringTransactionEntity
import com.paisa.finance.data.local.entity.ReminderEntity
import com.paisa.finance.data.local.entity.SavingsGoalEntity
import com.paisa.finance.data.repository.AuthRepository
import com.paisa.finance.data.repository.AuthSessionState
import com.paisa.finance.data.repository.LedgerRepository
import com.paisa.finance.data.repository.PlanningRepository
import com.paisa.finance.domain.logic.MoneyCalculator
import com.paisa.finance.domain.model.DebtDirection
import com.paisa.finance.domain.model.RecurrenceFrequency
import com.paisa.finance.domain.model.TransactionType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PlanningState(
    val goals: List<SavingsGoalEntity> = emptyList(),
    val debts: List<DebtEntity> = emptyList(),
    val recurring: List<RecurringTransactionEntity> = emptyList(),
    val reminders: List<ReminderEntity> = emptyList(),
    val accounts: List<AccountEntity> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val currencyCode: String = "INR",
    val hideBalances: Boolean = false
)

@HiltViewModel
class PlanningViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val planningRepository: PlanningRepository,
    private val ledgerRepository: LedgerRepository,
    private val preferencesStore: UserPreferencesStore
) : ViewModel() {

    val uiState: StateFlow<PlanningState> = authRepository.sessionState
        .flatMapLatest { s ->
            val uid = (s as? AuthSessionState.Authenticated)?.profile?.uid
                ?: return@flatMapLatest flowOf(PlanningState())
            combine(
                combine(
                    planningRepository.observeGoals(uid),
                    planningRepository.observeDebts(uid),
                    planningRepository.observeRecurring(uid),
                    planningRepository.observeReminders(uid)
                ) { g, d, r, rem -> Quad(g, d, r, rem) },
                combine(
                    ledgerRepository.observeActiveAccounts(uid),
                    ledgerRepository.observeCategories(uid),
                    preferencesStore.preferencesFlow
                ) { a, c, p -> Triple(a, c, p) }
            ) { q, t ->
                PlanningState(q.g, q.d, q.r, q.rem, t.first, t.second, t.third.currencyCode, t.third.hideBalances)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PlanningState())

    fun saveGoal(name: String, targetPaise: Long, desc: String?) {
        val uid = authRepository.currentUid ?: return
        viewModelScope.launch { planningRepository.saveGoal(uid, name = name, targetPaise = targetPaise, targetDateMillis = null, description = desc, iconKey = "savings") }
    }
    fun contributeGoal(goalId: String, amountPaise: Long) {
        viewModelScope.launch { planningRepository.addGoalContribution(goalId, amountPaise) }
    }
    fun deleteGoal(goalId: String) {
        viewModelScope.launch { planningRepository.deleteGoal(goalId) }
    }

    fun saveDebt(person: String, direction: DebtDirection, amountPaise: Long, dueDaysFromNow: Int?, notes: String?) {
        val uid = authRepository.currentUid ?: return
        val now = System.currentTimeMillis()
        val due = dueDaysFromNow?.takeIf { it > 0 }?.let { now + it * 86_400_000L }
        viewModelScope.launch { planningRepository.saveDebt(uid, personName = person, direction = direction, amountPaise = amountPaise, dateMillis = now, dueDateMillis = due, notes = notes) }
    }
    fun recordRepayment(debtId: String, amountPaise: Long) {
        viewModelScope.launch { planningRepository.recordDebtPayment(debtId, amountPaise) }
    }
    fun deleteDebt(debtId: String) {
        viewModelScope.launch { planningRepository.deleteDebt(debtId) }
    }

    fun saveRecurring(title: String, amountPaise: Long, type: TransactionType, frequency: RecurrenceFrequency, intervalDays: Int, accountId: String, categoryId: String) {
        val uid = authRepository.currentUid ?: return
        viewModelScope.launch {
            val accId = accountId.ifBlank { ledgerRepository.ensureDefaultAccountIfEmpty(uid).id }
            planningRepository.saveRecurring(uid, title = title, amountPaise = amountPaise, type = type, categoryId = categoryId, accountId = accId, frequency = frequency, intervalDays = intervalDays, startDateMillis = System.currentTimeMillis())
        }
    }
    fun toggleRecurringPaused(id: String, paused: Boolean) {
        viewModelScope.launch { planningRepository.setRecurringPaused(id, paused) }
    }
    fun deleteRecurring(id: String) {
        viewModelScope.launch { planningRepository.deleteRecurring(id) }
    }

    fun saveReminder(title: String, amountPaise: Long?, daysFromNow: Int, notes: String?) {
        val uid = authRepository.currentUid ?: return
        val due = System.currentTimeMillis() + daysFromNow.coerceAtLeast(0) * 86_400_000L
        viewModelScope.launch { planningRepository.saveReminder(uid, title = title, amountPaise = amountPaise, dueDateMillis = due, notes = notes) }
    }
    fun toggleReminderDone(id: String, done: Boolean) {
        viewModelScope.launch { planningRepository.setReminderCompleted(id, done) }
    }
    fun deleteReminder(id: String) {
        viewModelScope.launch { planningRepository.deleteReminder(id) }
    }

    private data class Quad<A, B, C, D>(val g: A, val d: B, val r: C, val rem: D)
}

@Composable
fun SavingsScreen(onBack: () -> Unit, viewModel: PlanningViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = PaisaTheme.colors
    var showAdd by remember { mutableStateOf(false) }
    var contributeGoalId by remember { mutableStateOf<String?>(null) }

    Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
        TopScreenBar("Savings Goals", onBack) { showAdd = true }
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (state.goals.isEmpty()) {
                item { EmptyState("No savings goals yet", "Goal contributions remain separate from normal expenses.", actionLabel = "New Goal", onAction = { showAdd = true }) }
            } else {
                items(state.goals, key = { it.id }) { goal ->
                    val pct = MoneyCalculator.percentage(goal.savedPaise, goal.targetPaise)
                    GlassCard(modifier = Modifier.fillMaxWidth(), accentGlow = if (goal.isCompleted) colors.income else null) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(goal.name + if (goal.isCompleted) " ✓" else "", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                                Icon(Icons.Rounded.DeleteOutline, "Delete", tint = colors.expense, modifier = Modifier.size(20.dp).clickable { viewModel.deleteGoal(goal.id) })
                            }
                            GlassProgressBar(progress = pct / 100f, color = colors.emeraldAccent)
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${CurrencyFormatter.format(goal.savedPaise, state.currencyCode, showDecimals = false, masked = state.hideBalances)} / ${CurrencyFormatter.format(goal.targetPaise, state.currencyCode, showDecimals = false, masked = state.hideBalances)}", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                                Text("$pct%", style = MaterialTheme.typography.labelMedium, color = colors.emeraldAccent)
                            }
                            GlassButton("Add / Withdraw", isPrimary = false, onClick = { contributeGoalId = goal.id }, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        var name by remember { mutableStateOf("") }
        var target by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        GlassBottomSheet(onDismissRequest = { showAdd = false }, title = "New Savings Goal") {
            GlassTextField(name, { name = it }, label = "Goal Name", placeholder = "Emergency Fund / Laptop")
            Spacer(modifier = Modifier.height(10.dp))
            GlassTextField(target, { target = it }, label = "Target (${state.currencyCode})", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
            Spacer(modifier = Modifier.height(10.dp))
            GlassTextField(desc, { desc = it }, label = "Description (optional)")
            Spacer(modifier = Modifier.height(14.dp))
            GlassButton("Save Goal", onClick = {
                val p = CurrencyFormatter.parseToPaise(target) ?: 0L
                if (name.isNotBlank() && p > 0L) { viewModel.saveGoal(name, p, desc); showAdd = false }
            }, modifier = Modifier.fillMaxWidth())
        }
    }

    contributeGoalId?.let { gid ->
        var amt by remember { mutableStateOf("") }
        GlassBottomSheet(onDismissRequest = { contributeGoalId = null }, title = "Update Goal Contribution") {
            GlassTextField(amt, { amt = it }, label = "Amount (${state.currencyCode})", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
            Spacer(modifier = Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                GlassButton("Withdraw", isPrimary = false, onClick = {
                    CurrencyFormatter.parseToPaise(amt)?.let { viewModel.contributeGoal(gid, -it) }
                    contributeGoalId = null
                }, modifier = Modifier.weight(1f))
                GlassButton("Add Funds", onClick = {
                    CurrencyFormatter.parseToPaise(amt)?.let { viewModel.contributeGoal(gid, it) }
                    contributeGoalId = null
                }, modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun UdhaarScreen(onBack: () -> Unit, viewModel: PlanningViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = PaisaTheme.colors
    var showAdd by remember { mutableStateOf(false) }
    var repayDebtId by remember { mutableStateOf<String?>(null) }

    val totalLent = state.debts.filter { it.direction == DebtDirection.LENT }.sumOf { (it.amountPaise - it.repaidPaise).coerceAtLeast(0L) }
    val totalBorrowed = state.debts.filter { it.direction == DebtDirection.BORROWED }.sumOf { (it.amountPaise - it.repaidPaise).coerceAtLeast(0L) }

    Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
        TopScreenBar("Udhaar Tracker", onBack) { showAdd = true }
        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GlassCard(modifier = Modifier.weight(1f), accentGlow = colors.income) {
                Column {
                    Text("To Receive (Given)", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                    Text(CurrencyFormatter.format(totalLent, state.currencyCode, showDecimals = false, masked = state.hideBalances), style = MaterialTheme.typography.titleLarge, color = colors.income)
                }
            }
            GlassCard(modifier = Modifier.weight(1f), accentGlow = colors.expense) {
                Column {
                    Text("To Pay (Borrowed)", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                    Text(CurrencyFormatter.format(totalBorrowed, state.currencyCode, showDecimals = false, masked = state.hideBalances), style = MaterialTheme.typography.titleLarge, color = colors.expense)
                }
            }
        }
        Text("Lending/borrowing never distorts income or expense totals.", style = MaterialTheme.typography.bodySmall, color = colors.textTertiary, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))

        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (state.debts.isEmpty()) {
                item { EmptyState("No Udhaar entries", "Track money given or borrowed with partial repayments and reminders.", actionLabel = "Add Udhaar", onAction = { showAdd = true }) }
            } else {
                items(state.debts, key = { it.id }) { debt ->
                    val rem = (debt.amountPaise - debt.repaidPaise).coerceAtLeast(0L)
                    val accent = if (debt.direction == DebtDirection.LENT) colors.income else colors.expense
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(debt.personName + if (debt.isSettled) " (Settled)" else "", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                                    Text("${if (debt.direction == DebtDirection.LENT) "You gave" else "You borrowed"} • ${DateUtils.formatShortDate(debt.dateMillis)}", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                                }
                                Text(CurrencyFormatter.format(rem, state.currencyCode, showDecimals = false, masked = state.hideBalances), style = MaterialTheme.typography.titleMedium, color = accent)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (!debt.isSettled) {
                                    GlassButton("Record Repayment", isPrimary = false, onClick = { repayDebtId = debt.id }, modifier = Modifier.weight(1f))
                                }
                                GlassIconButton(Icons.Rounded.DeleteOutline, "Delete", { viewModel.deleteDebt(debt.id) }, tint = colors.expense)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        var person by remember { mutableStateOf("") }
        var amount by remember { mutableStateOf("") }
        var dueDays by remember { mutableStateOf("7") }
        var dir by remember { mutableStateOf(DebtDirection.LENT) }
        var notes by remember { mutableStateOf("") }
        GlassBottomSheet(onDismissRequest = { showAdd = false }, title = "Add Udhaar Entry") {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                DebtDirection.entries.forEach { d ->
                    Box(
                        modifier = Modifier.weight(1f).clip(CircleShape)
                            .background(if (dir == d) colors.emeraldAccent.copy(alpha = 0.22f) else colors.glassSurfaceSubtle)
                            .clickable { dir = d }.padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) { Text(if (d == DebtDirection.LENT) "Given (Lent)" else "Borrowed", style = MaterialTheme.typography.labelLarge, color = colors.textPrimary) }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            GlassTextField(person, { person = it }, label = "Person Name")
            Spacer(modifier = Modifier.height(8.dp))
            GlassTextField(amount, { amount = it }, label = "Amount (${state.currencyCode})", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
            Spacer(modifier = Modifier.height(8.dp))
            GlassTextField(dueDays, { dueDays = it }, label = "Reminder in (days)", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            Spacer(modifier = Modifier.height(8.dp))
            GlassTextField(notes, { notes = it }, label = "Notes (optional)")
            Spacer(modifier = Modifier.height(14.dp))
            GlassButton("Save Entry", onClick = {
                val p = CurrencyFormatter.parseToPaise(amount) ?: 0L
                if (person.isNotBlank() && p > 0L) {
                    viewModel.saveDebt(person, dir, p, dueDays.toIntOrNull(), notes)
                    showAdd = false
                }
            }, modifier = Modifier.fillMaxWidth())
        }
    }

    repayDebtId?.let { did ->
        var amt by remember { mutableStateOf("") }
        GlassBottomSheet(onDismissRequest = { repayDebtId = null }, title = "Record Repayment") {
            GlassTextField(amt, { amt = it }, label = "Repayment Amount (${state.currencyCode})", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
            Spacer(modifier = Modifier.height(14.dp))
            GlassButton("Save Payment", onClick = {
                CurrencyFormatter.parseToPaise(amt)?.let { if (it > 0L) viewModel.recordRepayment(did, it) }
                repayDebtId = null
            }, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
fun RecurringScreen(onBack: () -> Unit, viewModel: PlanningViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = PaisaTheme.colors
    var showAdd by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
        TopScreenBar("Recurring", onBack) { showAdd = true }
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (state.recurring.isEmpty()) {
                item { EmptyState("No recurring schedules", "Automate monthly rent, bills, subscriptions, or salary with duplicate-safe WorkManager posting.", actionLabel = "Create Schedule", onAction = { showAdd = true }) }
            } else {
                items(state.recurring, key = { it.id }) { rec ->
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(rec.title + if (rec.isPaused) " (Paused)" else "", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                                Text("${rec.frequency.name} • Next: ${DateUtils.formatFullDate(rec.nextDueMillis)}", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                                Text(CurrencyFormatter.format(rec.amountPaise, state.currencyCode, showDecimals = false, masked = state.hideBalances), style = MaterialTheme.typography.labelLarge, color = if (rec.type == TransactionType.INCOME) colors.income else colors.expense)
                            }
                            GlassIconButton(if (rec.isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause, "Pause/Resume", { viewModel.toggleRecurringPaused(rec.id, !rec.isPaused) })
                            GlassIconButton(Icons.Rounded.DeleteOutline, "Delete", { viewModel.deleteRecurring(rec.id) }, tint = colors.expense)
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        var title by remember { mutableStateOf("") }
        var amount by remember { mutableStateOf("") }
        var freq by remember { mutableStateOf(RecurrenceFrequency.MONTHLY) }
        var type by remember { mutableStateOf(TransactionType.EXPENSE) }
        var interval by remember { mutableStateOf("30") }
        GlassBottomSheet(onDismissRequest = { showAdd = false }, title = "New Recurring Transaction") {
            GlassTextField(title, { title = it }, label = "Title", placeholder = "House Rent / Salary / Wi-Fi")
            Spacer(modifier = Modifier.height(8.dp))
            GlassTextField(amount, { amount = it }, label = "Amount (${state.currencyCode})", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RecurrenceFrequency.entries.forEach { f ->
                    Box(modifier = Modifier.clip(CircleShape).background(if (freq == f) colors.emeraldAccent.copy(alpha = 0.22f) else colors.glassSurfaceSubtle).clickable { freq = f }.padding(horizontal = 12.dp, vertical = 7.dp)) {
                        Text(f.name, style = MaterialTheme.typography.labelMedium, color = colors.textPrimary)
                    }
                }
            }
            if (freq == RecurrenceFrequency.CUSTOM_DAYS) {
                Spacer(modifier = Modifier.height(8.dp))
                GlassTextField(interval, { interval = it }, label = "Every N days", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(TransactionType.EXPENSE, TransactionType.INCOME).forEach { t ->
                    Box(modifier = Modifier.weight(1f).clip(CircleShape).background(if (type == t) colors.emeraldAccent.copy(alpha = 0.22f) else colors.glassSurfaceSubtle).clickable { type = t }.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                        Text(t.name, style = MaterialTheme.typography.labelMedium, color = colors.textPrimary)
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            GlassButton("Save Schedule", onClick = {
                val p = CurrencyFormatter.parseToPaise(amount) ?: 0L
                val catId = state.categories.firstOrNull()?.id ?: return@GlassButton
                val accId = state.accounts.firstOrNull()?.id.orEmpty()
                if (title.isNotBlank() && p > 0L) {
                    viewModel.saveRecurring(title, p, type, freq, interval.toIntOrNull() ?: 30, accId, catId)
                    showAdd = false
                }
            }, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
fun RemindersScreen(onBack: () -> Unit, viewModel: PlanningViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = PaisaTheme.colors
    var showAdd by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
        TopScreenBar("Bill Reminders", onBack) { showAdd = true }
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (state.reminders.isEmpty()) {
                item { EmptyState("No reminders scheduled", "Stay ahead of electricity, broadband, EMI, and Udhaar due dates.", actionLabel = "Add Reminder", onAction = { showAdd = true }) }
            } else {
                items(state.reminders, key = { it.id }) { rem ->
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(
                                Icons.Rounded.CheckCircle,
                                contentDescription = "Mark complete",
                                tint = if (rem.isCompleted) colors.income else colors.textTertiary,
                                modifier = Modifier.size(26.dp).clickable { viewModel.toggleReminderDone(rem.id, !rem.isCompleted) }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(rem.title, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                                Text("Due ${DateUtils.formatFullDate(rem.dueDateMillis)}", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                            }
                            rem.amountPaise?.let {
                                Text(CurrencyFormatter.format(it, state.currencyCode, showDecimals = false, masked = state.hideBalances), style = MaterialTheme.typography.labelLarge, color = colors.warning)
                            }
                            GlassIconButton(Icons.Rounded.DeleteOutline, "Delete", { viewModel.deleteReminder(rem.id) }, size = 34.dp, tint = colors.expense)
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        var title by remember { mutableStateOf("") }
        var amount by remember { mutableStateOf("") }
        var days by remember { mutableStateOf("3") }
        var notes by remember { mutableStateOf("") }
        GlassBottomSheet(onDismissRequest = { showAdd = false }, title = "New Bill Reminder") {
            GlassTextField(title, { title = it }, label = "Bill Title", placeholder = "Electricity Bill")
            Spacer(modifier = Modifier.height(8.dp))
            GlassTextField(amount, { amount = it }, label = "Estimated Amount (optional)", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
            Spacer(modifier = Modifier.height(8.dp))
            GlassTextField(days, { days = it }, label = "Due in (days)", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            Spacer(modifier = Modifier.height(8.dp))
            GlassTextField(notes, { notes = it }, label = "Notes (optional)")
            Spacer(modifier = Modifier.height(14.dp))
            GlassButton("Save Reminder", onClick = {
                if (title.isNotBlank()) {
                    viewModel.saveReminder(title, CurrencyFormatter.parseToPaise(amount), days.toIntOrNull() ?: 1, notes)
                    showAdd = false
                }
            }, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun TopScreenBar(title: String, onBack: () -> Unit, onAdd: () -> Unit) {
    val colors = PaisaTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GlassIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onBack)
            Text(title, style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary)
        }
        GlassIconButton(Icons.Rounded.Add, "Add", onAdd, tint = colors.emeraldAccent)
    }
}
