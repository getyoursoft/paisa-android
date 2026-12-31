package com.paisa.finance.presentation.family

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.paisa.finance.core.common.AppResult
import com.paisa.finance.core.common.CurrencyFormatter
import com.paisa.finance.core.preferences.UserPreferencesStore
import com.paisa.finance.core.ui.components.EmptyState
import com.paisa.finance.core.ui.components.GlassBottomSheet
import com.paisa.finance.core.ui.components.GlassButton
import com.paisa.finance.core.ui.components.GlassCard
import com.paisa.finance.core.ui.components.GlassIconButton
import com.paisa.finance.core.ui.components.GlassTextField
import com.paisa.finance.core.ui.theme.PaisaTheme
import com.paisa.finance.data.local.entity.FamilyEntity
import com.paisa.finance.data.local.entity.FamilyMemberEntity
import com.paisa.finance.data.local.entity.TransactionEntity
import com.paisa.finance.data.repository.AuthRepository
import com.paisa.finance.data.repository.AuthSessionState
import com.paisa.finance.data.repository.CloudSyncAndFamilyRepository
import com.paisa.finance.data.repository.LedgerRepository
import com.paisa.finance.domain.model.FamilyRole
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

data class FamilyUiState(
    val families: List<FamilyEntity> = emptyList(),
    val selectedFamily: FamilyEntity? = null,
    val members: List<FamilyMemberEntity> = emptyList(),
    val sharedTransactions: List<TransactionEntity> = emptyList(),
    val currencyCode: String = "INR",
    val feedback: String? = null
)

@HiltViewModel
class FamilyViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val familyRepo: CloudSyncAndFamilyRepository,
    private val ledgerRepository: LedgerRepository,
    private val preferencesStore: UserPreferencesStore
) : ViewModel() {

    private val _selectedId = MutableStateFlow<String?>(null)
    private val _feedback = MutableStateFlow<String?>(null)

    val uiState: StateFlow<FamilyUiState> = combine(
        familyRepo.observeFamilies(),
        _selectedId,
        preferencesStore.preferencesFlow,
        _feedback
    ) { families, selId, prefs, fb ->
        Quad(families, selId ?: families.firstOrNull()?.id, prefs.currencyCode, fb)
    }.flatMapLatest { (families, activeId, currency, fb) ->
        if (activeId == null) {
            flowOf(FamilyUiState(families, null, emptyList(), emptyList(), currency, fb))
        } else {
            combine(
                familyRepo.observeMembers(activeId),
                ledgerRepository.observeFamilyTransactions(activeId)
            ) { members, sharedTxs ->
                FamilyUiState(families, families.firstOrNull { it.id == activeId }, members, sharedTxs, currency, fb)
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), FamilyUiState())

    fun createWorkspace(name: String, budgetPaise: Long) {
        val profile = (authRepository.sessionState.value as? AuthSessionState.Authenticated)?.profile ?: return
        viewModelScope.launch {
            when (val r = familyRepo.createFamilyWorkspace(profile.uid, profile.fullName, profile.email, name, budgetPaise)) {
                is AppResult.Success -> { _selectedId.value = r.data.id; _feedback.value = "Workspace created! Invite code: ${r.data.inviteCode}" }
                is AppResult.Error -> _feedback.value = r.message
            }
        }
    }

    fun joinByCode(code: String) {
        val profile = (authRepository.sessionState.value as? AuthSessionState.Authenticated)?.profile ?: return
        viewModelScope.launch {
            when (val r = familyRepo.joinFamilyByCode(profile.uid, profile.fullName, profile.email, code)) {
                is AppResult.Success -> { _selectedId.value = r.data.id; _feedback.value = "Joined ${r.data.name}." }
                is AppResult.Error -> _feedback.value = r.message
            }
        }
    }

    fun removeMember(familyId: String, member: FamilyMemberEntity) {
        val uid = authRepository.currentUid ?: return
        viewModelScope.launch {
            when (val r = familyRepo.removeMember(uid, familyId, member)) {
                is AppResult.Success -> _feedback.value = "Member removed."
                is AppResult.Error -> _feedback.value = r.message
            }
        }
    }

    private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)
}

@Composable
fun FamilyScreen(onBack: () -> Unit, viewModel: FamilyViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = PaisaTheme.colors
    var showCreate by remember { mutableStateOf(false) }
    var showJoin by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onBack)
                Text("Family Workspace", style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                GlassIconButton(Icons.Rounded.GroupAdd, "Join", { showJoin = true })
                GlassIconButton(Icons.Rounded.Add, "Create", { showCreate = true }, tint = colors.emeraldAccent)
            }
        }

        state.feedback?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = colors.emeraldAccent, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
        }

        val family = state.selectedFamily
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (family == null) {
                item {
                    EmptyState(
                        "No family workspace yet",
                        "Create a shared workspace or join with an invite code. Private personal transactions always remain strictly private.",
                        actionLabel = "Create Workspace",
                        onAction = { showCreate = true }
                    )
                }
            } else {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth(), accentGlow = colors.emeraldAccent) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(family.name, style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary)
                            Text("Invite Code: ${family.inviteCode}", style = MaterialTheme.typography.titleMedium, color = colors.emeraldAccent)
                            Text(
                                "Shared Monthly Budget: ${CurrencyFormatter.format(family.sharedMonthlyBudgetPaise, state.currencyCode, showDecimals = false)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary
                            )
                            Text(
                                "Shared Expenses Recorded: ${CurrencyFormatter.format(state.sharedTransactions.sumOf { it.amountPaise }, state.currencyCode, showDecimals = false)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                    }
                }
                item { Text("Members (${state.members.size})", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary) }
                items(state.members, key = { it.id }) { m ->
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(m.displayName, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
                                Text("${m.email} • ${m.role.name}", style = MaterialTheme.typography.bodySmall, color = colors.textSecondary)
                            }
                            if (m.role != FamilyRole.OWNER) {
                                GlassIconButton(Icons.Rounded.PersonRemove, "Remove", { viewModel.removeMember(family.id, m) }, size = 34.dp, tint = colors.expense)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreate) {
        var name by remember { mutableStateOf("") }
        var budget by remember { mutableStateOf("") }
        GlassBottomSheet(onDismissRequest = { showCreate = false }, title = "Create Family Workspace") {
            GlassTextField(name, { name = it }, label = "Workspace Name", placeholder = "Home Finances")
            Spacer(modifier = Modifier.height(10.dp))
            GlassTextField(budget, { budget = it }, label = "Shared Monthly Budget", keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
            Spacer(modifier = Modifier.height(14.dp))
            GlassButton("Create Workspace", onClick = {
                viewModel.createWorkspace(name, CurrencyFormatter.parseToPaise(budget) ?: 0L)
                showCreate = false
            }, modifier = Modifier.fillMaxWidth())
        }
    }

    if (showJoin) {
        var code by remember { mutableStateOf("") }
        GlassBottomSheet(onDismissRequest = { showJoin = false }, title = "Join Family Workspace") {
            GlassTextField(code, { code = it }, label = "Invite Code", placeholder = "e.g. A1B2C3")
            Spacer(modifier = Modifier.height(14.dp))
            GlassButton("Join Workspace", onClick = { viewModel.joinByCode(code); showJoin = false }, modifier = Modifier.fillMaxWidth())
        }
    }
}
