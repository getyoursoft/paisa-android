package com.paisa.finance.presentation.accounts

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Unarchive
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.paisa.finance.core.common.AppResult
import com.paisa.finance.core.common.CurrencyFormatter
import com.paisa.finance.core.preferences.UserPreferencesStore
import com.paisa.finance.core.ui.components.CategoryIcon
import com.paisa.finance.core.ui.components.CategoryIconRegistry
import com.paisa.finance.core.ui.components.EmptyState
import com.paisa.finance.core.ui.components.GlassBottomSheet
import com.paisa.finance.core.ui.components.GlassButton
import com.paisa.finance.core.ui.components.GlassCard
import com.paisa.finance.core.ui.components.GlassIconButton
import com.paisa.finance.core.ui.components.GlassTextField
import com.paisa.finance.core.ui.theme.CategoryChartPalette
import com.paisa.finance.core.ui.theme.PaisaTheme
import com.paisa.finance.data.local.entity.AccountEntity
import com.paisa.finance.data.local.entity.CategoryEntity
import com.paisa.finance.data.repository.AuthRepository
import com.paisa.finance.data.repository.AuthSessionState
import com.paisa.finance.data.repository.LedgerRepository
import com.paisa.finance.domain.model.AccountType
import com.paisa.finance.domain.model.CategoryKind
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ManageState(
    val accounts: List<AccountEntity> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val currencyCode: String = "INR",
    val hideBalances: Boolean = false,
    val message: String? = null
)

@HiltViewModel
class AccountsCategoriesViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val ledgerRepository: LedgerRepository,
    private val preferencesStore: UserPreferencesStore
) : ViewModel() {

    private val _msg = MutableStateFlow<String?>(null)

    val uiState: StateFlow<ManageState> = authRepository.sessionState
        .flatMapLatest { s ->
            val uid = (s as? AuthSessionState.Authenticated)?.profile?.uid
                ?: return@flatMapLatest flowOf(ManageState())
            combine(
                ledgerRepository.observeAccounts(uid),
                ledgerRepository.observeCategories(uid),
                preferencesStore.preferencesFlow,
                _msg
            ) { accs, cats, prefs, msg ->
                ManageState(accs, cats, prefs.currencyCode, prefs.hideBalances, msg)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ManageState())

    fun createAccount(name: String, type: AccountType, openingBalancePaise: Long) {
        val uid = authRepository.currentUid ?: return
        viewModelScope.launch {
            when (val r = ledgerRepository.createAccount(uid, name, type, openingBalancePaise)) {
                is AppResult.Success -> _msg.value = "Account created."
                is AppResult.Error -> _msg.value = r.message
            }
        }
    }

    fun toggleArchive(accountId: String, archived: Boolean) {
        viewModelScope.launch { ledgerRepository.setAccountArchived(accountId, archived) }
    }

    fun createCategory(name: String, kind: CategoryKind, iconKey: String, colorHex: Long) {
        val uid = authRepository.currentUid ?: return
        viewModelScope.launch {
            when (val r = ledgerRepository.createCategory(uid, name, kind, iconKey, colorHex)) {
                is AppResult.Success -> _msg.value = "Category created."
                is AppResult.Error -> _msg.value = r.message
            }
        }
    }

    fun deleteCategory(categoryId: String) {
        viewModelScope.launch {
            when (val r = ledgerRepository.deleteCustomCategory(categoryId)) {
                is AppResult.Success -> _msg.value = "Custom category deleted."
                is AppResult.Error -> _msg.value = r.message
            }
        }
    }

    fun moveCategory(kind: CategoryKind, index: Int, delta: Int) {
        val list = uiState.value.categories.filter { it.kind == kind }.toMutableList()
        val target = index + delta
        if (target !in list.indices) return
        val item = list.removeAt(index)
        list.add(target, item)
        viewModelScope.launch { ledgerRepository.reorderCategories(list.map { it.id }) }
    }
}

@Composable
fun AccountsScreen(
    onBack: () -> Unit,
    viewModel: AccountsCategoriesViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = PaisaTheme.colors
    var showAdd by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onBack)
                Text("Accounts & Wallets", style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary)
            }
            GlassIconButton(Icons.Rounded.Add, "Add account", { showAdd = true }, tint = colors.emeraldAccent)
        }

        val totalActive = state.accounts.filter { !it.isArchived }.sumOf { it.currentBalancePaise }
        GlassCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), accentGlow = colors.emeraldAccent) {
            Column {
                Text("Combined Active Balance", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                Text(
                    CurrencyFormatter.format(totalActive, state.currencyCode, masked = state.hideBalances),
                    style = MaterialTheme.typography.displayMedium,
                    color = colors.textPrimary
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))

        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (state.accounts.isEmpty()) {
                item {
                    EmptyState("No accounts yet", "Create your Cash, Bank, UPI, or Savings wallet.", actionLabel = "Add Account", onAction = { showAdd = true })
                }
            } else {
                items(state.accounts, key = { it.id }) { acc ->
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            CategoryIcon(acc.iconKey, Color(acc.colorHex), size = 44.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(acc.name + if (acc.isArchived) " (Archived)" else "", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                                Text(acc.type.name, style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    CurrencyFormatter.format(acc.currentBalancePaise, state.currencyCode, masked = state.hideBalances),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (acc.currentBalancePaise >= 0L) colors.income else colors.expense
                                )
                                Icon(
                                    imageVector = if (acc.isArchived) Icons.Rounded.Unarchive else Icons.Rounded.Archive,
                                    contentDescription = "Archive toggle",
                                    tint = colors.textTertiary,
                                    modifier = Modifier.size(18.dp).clickable { viewModel.toggleArchive(acc.id, !acc.isArchived) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        var name by remember { mutableStateOf("") }
        var openingText by remember { mutableStateOf("") }
        var type by remember { mutableStateOf(AccountType.BANK) }
        GlassBottomSheet(onDismissRequest = { showAdd = false }, title = "Create Account") {
            GlassTextField(name, { name = it }, label = "Account Name", placeholder = "e.g. HDFC Savings")
            Spacer(modifier = Modifier.height(10.dp))
            GlassTextField(openingText, { openingText = it }, label = "Opening Balance (${state.currencyCode})", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
            Spacer(modifier = Modifier.height(10.dp))
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AccountType.entries.forEach { t ->
                    Box(
                        modifier = Modifier.clip(CircleShape)
                            .background(if (type == t) colors.emeraldAccent.copy(alpha = 0.22f) else colors.glassSurfaceSubtle)
                            .clickable { type = t }.padding(horizontal = 12.dp, vertical = 7.dp)
                    ) { Text(t.name, style = MaterialTheme.typography.labelMedium, color = colors.textPrimary) }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            GlassButton("Save Account", onClick = {
                val bal = CurrencyFormatter.parseToPaise(openingText) ?: 0L
                viewModel.createAccount(name, type, bal)
                showAdd = false
            }, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
fun CategoriesScreen(
    onBack: () -> Unit,
    viewModel: AccountsCategoriesViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = PaisaTheme.colors
    var kind by remember { mutableStateOf(CategoryKind.EXPENSE) }
    var showAdd by remember { mutableStateOf(false) }

    val filtered = state.categories.filter { it.kind == kind }

    Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onBack)
                Text("Categories", style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary)
            }
            GlassIconButton(Icons.Rounded.Add, "Create category", { showAdd = true }, tint = colors.emeraldAccent)
        }

        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CategoryKind.entries.forEach { k ->
                val sel = kind == k
                Box(
                    modifier = Modifier.weight(1f).clip(CircleShape)
                        .background(if (sel) colors.emeraldAccent.copy(alpha = 0.22f) else colors.glassSurface)
                        .border(1.dp, if (sel) colors.emeraldAccent else colors.glassBorderTop.copy(alpha = 0.4f), CircleShape)
                        .clickable { kind = k }.padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) { Text(k.name, style = MaterialTheme.typography.labelLarge, color = colors.textPrimary) }
            }
        }
        state.message?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = colors.emeraldAccent, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
        }

        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(filtered.size, key = { filtered[it].id }) { index ->
                val cat = filtered[index]
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CategoryIcon(cat.iconKey, Color(cat.colorHex), size = 40.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(cat.name, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                            Text(if (cat.isDefault) "Default (protected)" else "Custom", style = MaterialTheme.typography.labelSmall, color = colors.textTertiary)
                        }
                        Icon(Icons.Rounded.ArrowUpward, "Move up", tint = colors.textSecondary, modifier = Modifier.size(20.dp).clickable { viewModel.moveCategory(kind, index, -1) })
                        Icon(Icons.Rounded.ArrowDownward, "Move down", tint = colors.textSecondary, modifier = Modifier.size(20.dp).clickable { viewModel.moveCategory(kind, index, 1) })
                        if (!cat.isDefault) {
                            Icon(Icons.Rounded.DeleteOutline, "Delete", tint = colors.expense, modifier = Modifier.size(20.dp).clickable { viewModel.deleteCategory(cat.id) })
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        var name by remember { mutableStateOf("") }
        var iconKey by remember { mutableStateOf("other") }
        var colorLong by remember { mutableStateOf(CategoryChartPalette.first().toArgb().toLong() and 0xFFFFFFFFL) }
        GlassBottomSheet(onDismissRequest = { showAdd = false }, title = "New ${kind.name.lowercase()} Category") {
            GlassTextField(name, { name = it }, label = "Category Name")
            Spacer(modifier = Modifier.height(10.dp))
            Text("Icon", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CategoryIconRegistry.allIconKeys.forEach { key ->
                    Box(
                        modifier = Modifier.clip(CircleShape)
                            .border(2.dp, if (iconKey == key) colors.emeraldAccent else Color.Transparent, CircleShape)
                            .clickable { iconKey = key }.padding(2.dp)
                    ) { CategoryIcon(key, Color(colorLong), size = 38.dp) }
                }
            }
            Text("Color", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CategoryChartPalette.forEach { c ->
                    val hex = c.toArgb().toLong() and 0xFFFFFFFFL
                    Box(
                        modifier = Modifier.size(32.dp).clip(CircleShape).background(c)
                            .border(2.dp, if (colorLong == hex) Color.White else Color.Transparent, CircleShape)
                            .clickable { colorLong = hex }
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            GlassButton("Save Category", onClick = {
                viewModel.createCategory(name, kind, iconKey, colorLong)
                showAdd = false
            }, modifier = Modifier.fillMaxWidth())
        }
    }
}
