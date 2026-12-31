package com.paisa.finance.presentation.transactions

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.paisa.finance.core.common.CurrencyFormatter
import com.paisa.finance.core.common.DateUtils
import com.paisa.finance.core.ui.components.CategoryIcon
import com.paisa.finance.core.ui.components.EmptyState
import com.paisa.finance.core.ui.components.GlassBottomSheet
import com.paisa.finance.core.ui.components.GlassButton
import com.paisa.finance.core.ui.components.GlassCard
import com.paisa.finance.core.ui.components.GlassDialog
import com.paisa.finance.core.ui.components.GlassIconButton
import com.paisa.finance.core.ui.components.GlassTextField
import com.paisa.finance.core.ui.components.LoadingState
import com.paisa.finance.core.ui.components.NumericKeypad
import com.paisa.finance.core.ui.components.ResponsiveBox
import com.paisa.finance.core.ui.components.TransactionCard
import com.paisa.finance.core.ui.components.TransactionCardItem
import com.paisa.finance.core.ui.components.rememberVoiceInputLauncher
import com.paisa.finance.core.ui.theme.PaisaTheme
import com.paisa.finance.domain.model.CategoryKind
import com.paisa.finance.domain.model.SortOrder
import com.paisa.finance.domain.model.TransactionType
import java.io.File

@Composable
fun ActivityScreen(
    onAddTransaction: () -> Unit,
    onEditTransaction: (String) -> Unit,
    onViewTransaction: (String) -> Unit,
    viewModel: TransactionsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = PaisaTheme.colors
    var showFilterSheet by remember { mutableStateOf(false) }
    var deleteConfirmId by remember { mutableStateOf<String?>(null) }
    var showBulkDeleteConfirm by remember { mutableStateOf(false) }

    val catsById = remember(state.categories) { state.categories.associateBy { it.id } }
    val accsById = remember(state.accounts) { state.accounts.associateBy { it.id } }
    val selectionMode = state.selectedIds.isNotEmpty()

    if (state.isLoading) {
        LoadingState(modifier = Modifier.statusBarsPadding())
        return
    }

    ResponsiveBox(maxContentWidth = 760.dp, modifier = Modifier.statusBarsPadding().imePadding()) { info ->
    Column(modifier = Modifier.fillMaxSize()) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            if (selectionMode) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassIconButton(Icons.Rounded.Close, "Cancel selection", viewModel::clearSelection)
                    Text("${state.selectedIds.size} selected", style = MaterialTheme.typography.titleLarge, color = colors.textPrimary)
                }
                GlassIconButton(Icons.Rounded.DeleteOutline, "Delete selected", { showBulkDeleteConfirm = true }, tint = colors.expense)
            } else {
                Text("Activity", style = MaterialTheme.typography.headlineLarge, color = colors.textPrimary)
                GlassIconButton(Icons.Rounded.FilterList, "Filters & sort", { showFilterSheet = true })
            }
        }

        // Global Search Bar
        GlassTextField(
            value = state.searchQuery,
            onValueChange = viewModel::setSearchQuery,
            placeholder = "Search description, amount, category, account...",
            leadingIcon = Icons.Rounded.Search,
            trailingContent = {
                if (state.searchQuery.isNotBlank()) {
                    TextButton(onClick = { viewModel.commitSearch() }) {
                        Text("Save", color = colors.emeraldAccent, style = MaterialTheme.typography.labelSmall)
                    }
                }
            },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
        )

        // Recent Search Chips
        if (state.searchQuery.isBlank() && state.recentSearches.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                state.recentSearches.take(6).forEach { s ->
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(colors.glassSurfaceSubtle)
                            .clickable { viewModel.setSearchQuery(s.query) }
                            .padding(horizontal = 12.dp, vertical = 5.dp)
                    ) {
                        Text(s.query, style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                    }
                }
            }
        }

        // Quick Type Filter Pills
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(null to "All", TransactionType.EXPENSE to "Expenses", TransactionType.INCOME to "Income", TransactionType.TRANSFER to "Transfers").forEach { (type, label) ->
                val active = state.filterType == type
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (active) colors.emeraldAccent.copy(alpha = 0.22f) else colors.glassSurface)
                        .border(1.dp, if (active) colors.emeraldAccent else colors.glassBorderTop.copy(alpha = 0.35f), CircleShape)
                        .clickable { viewModel.setFilterType(type) }
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                ) {
                    Text(label, style = MaterialTheme.typography.labelMedium, color = if (active) colors.emeraldAccent else colors.textSecondary)
                }
            }
        }

        // List
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (state.transactions.isEmpty()) {
                item {
                    EmptyState(
                        title = "No matching transactions",
                        subtitle = "Adjust filters or record a new transaction to see it here.",
                        actionLabel = "Add Transaction",
                        onAction = onAddTransaction
                    )
                }
            } else {
                items(state.transactions, key = { it.id }) { tx ->
                    val cat = catsById[tx.categoryId]
                    TransactionCard(
                        item = TransactionCardItem(
                            id = tx.id,
                            title = tx.description,
                            categoryName = cat?.name ?: "Other",
                            categoryIcon = cat?.iconKey ?: "other",
                            categoryColor = cat?.colorHex ?: 0xFF64748BL,
                            accountName = accsById[tx.accountId]?.name ?: "Account",
                            toAccountName = tx.transferToAccountId?.let { accsById[it]?.name },
                            amountPaise = tx.amountPaise,
                            type = tx.type,
                            dateMillis = tx.dateMillis,
                            notes = tx.notes,
                            hasReceipt = !tx.receiptUri.isNullOrBlank()
                        ),
                        currencyCode = state.currencyCode,
                        hideBalances = state.hideBalances,
                        selectionMode = selectionMode,
                        isSelected = tx.id in state.selectedIds,
                        onClick = { if (selectionMode) viewModel.toggleSelect(tx.id) },
                        onLongClick = { viewModel.toggleSelect(tx.id) },
                        onViewDetails = { onViewTransaction(tx.id) },
                        onEdit = { onEditTransaction(tx.id) },
                        onDuplicate = { viewModel.duplicateOne(tx.id) },
                        onDelete = { deleteConfirmId = tx.id }
                    )
                }
            }
        }
    }
    }

    if (showFilterSheet) {
        GlassBottomSheet(onDismissRequest = { showFilterSheet = false }, title = "Filter & Sort") {
            Text("Sort Order", style = MaterialTheme.typography.titleSmall, color = colors.textSecondary)
            Spacer(modifier = Modifier.height(6.dp))
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    SortOrder.DATE_DESC to "Newest",
                    SortOrder.DATE_ASC to "Oldest",
                    SortOrder.AMOUNT_DESC to "Highest ₹",
                    SortOrder.AMOUNT_ASC to "Lowest ₹"
                ).forEach { (ord, lbl) ->
                    val active = state.sortOrder == ord
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (active) colors.emeraldAccent.copy(alpha = 0.22f) else colors.glassSurfaceSubtle)
                            .clickable { viewModel.setSortOrder(ord) }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Text(lbl, style = MaterialTheme.typography.labelMedium, color = if (active) colors.emeraldAccent else colors.textPrimary)
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text("Account", style = MaterialTheme.typography.titleSmall, color = colors.textSecondary)
            Spacer(modifier = Modifier.height(6.dp))
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val allAcc = state.filterAccountId == null
                Box(
                    modifier = Modifier.clip(CircleShape).background(if (allAcc) colors.emeraldAccent.copy(alpha = 0.22f) else colors.glassSurfaceSubtle)
                        .clickable { viewModel.setFilterAccount(null) }.padding(horizontal = 12.dp, vertical = 7.dp)
                ) { Text("All", style = MaterialTheme.typography.labelMedium, color = colors.textPrimary) }
                state.accounts.forEach { acc ->
                    val sel = state.filterAccountId == acc.id
                    Box(
                        modifier = Modifier.clip(CircleShape).background(if (sel) colors.emeraldAccent.copy(alpha = 0.22f) else colors.glassSurfaceSubtle)
                            .clickable { viewModel.setFilterAccount(acc.id) }.padding(horizontal = 12.dp, vertical = 7.dp)
                    ) { Text(acc.name, style = MaterialTheme.typography.labelMedium, color = colors.textPrimary) }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text("Category", style = MaterialTheme.typography.titleSmall, color = colors.textSecondary)
            Spacer(modifier = Modifier.height(6.dp))
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                state.categories.take(16).forEach { cat ->
                    val sel = state.filterCategoryId == cat.id
                    Box(
                        modifier = Modifier.clip(CircleShape).background(if (sel) colors.emeraldAccent.copy(alpha = 0.22f) else colors.glassSurfaceSubtle)
                            .clickable { viewModel.setFilterCategory(if (sel) null else cat.id) }.padding(horizontal = 12.dp, vertical = 7.dp)
                    ) { Text(cat.name, style = MaterialTheme.typography.labelMedium, color = colors.textPrimary) }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                GlassButton("Reset All", isPrimary = false, onClick = { viewModel.clearFilters(); showFilterSheet = false }, modifier = Modifier.weight(1f))
                GlassButton("Apply", onClick = { showFilterSheet = false }, modifier = Modifier.weight(1f))
            }
        }
    }

    deleteConfirmId?.let { id ->
        GlassDialog(
            onDismissRequest = { deleteConfirmId = null },
            title = "Delete Transaction?",
            message = "This will recalculate your affected account balances atomically.",
            confirmText = "Delete",
            isDestructive = true,
            onConfirm = { viewModel.deleteOne(id); deleteConfirmId = null }
        )
    }

    if (showBulkDeleteConfirm) {
        GlassDialog(
            onDismissRequest = { showBulkDeleteConfirm = false },
            title = "Delete ${state.selectedIds.size} Transactions?",
            message = "All selected transactions will be removed and account balances recalculated.",
            confirmText = "Delete All",
            isDestructive = true,
            onConfirm = { viewModel.deleteSelected(); showBulkDeleteConfirm = false }
        )
    }
}

@Composable
fun AddEditTransactionScreen(
    editTxId: String? = null,
    onDone: () -> Unit,
    viewModel: TransactionsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = PaisaTheme.colors
    val context = LocalContext.current

    var txType by remember { mutableStateOf(TransactionType.EXPENSE) }
    var amountText by remember { mutableStateOf("") }
    var selectedCategoryId by remember { mutableStateOf("") }
    var selectedAccountId by remember { mutableStateOf("") }
    var toAccountId by remember { mutableStateOf<String?>(null) }
    var description by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var receiptUri by remember { mutableStateOf<String?>(null) }
    var dateMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var validationError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(editTxId) {
        if (editTxId != null) {
            viewModel.getTransactionById(editTxId)?.let { tx ->
                txType = tx.type
                amountText = CurrencyFormatter.paiseToEditableString(tx.amountPaise)
                selectedCategoryId = tx.categoryId
                selectedAccountId = tx.accountId
                toAccountId = tx.transferToAccountId
                description = tx.description
                notes = tx.notes.orEmpty()
                receiptUri = tx.receiptUri
                dateMillis = tx.dateMillis
            }
        }
    }

    LaunchedEffect(state.accounts, state.categories, txType) {
        if (selectedAccountId.isBlank() && state.accounts.isNotEmpty()) {
            selectedAccountId = state.accounts.first().id
        }
        if (toAccountId == null && state.accounts.size > 1) {
            toAccountId = state.accounts.firstOrNull { it.id != selectedAccountId }?.id
        }
        val kind = if (txType == TransactionType.INCOME) CategoryKind.INCOME else CategoryKind.EXPENSE
        val validCats = state.categories.filter { it.kind == kind }
        if (validCats.none { it.id == selectedCategoryId } && validCats.isNotEmpty()) {
            selectedCategoryId = validCats.first().id
        }
    }

    val receiptPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                val dir = File(context.filesDir, "receipts").apply { mkdirs() }
                val dest = File(dir, "rcpt_${System.currentTimeMillis()}.bin")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    dest.outputStream().use { output -> input.copyTo(output) }
                }
                receiptUri = dest.absolutePath
            }.onFailure { validationError = "Could not copy receipt attachment." }
        }
    }

    val launchVoice = rememberVoiceInputLauncher(
        onResult = { spoken ->
            val proposal = viewModel.parseVoiceTranscript(spoken)
            if (proposal != null) {
                proposal.amountPaise?.let { amountText = CurrencyFormatter.paiseToEditableString(it) }
                proposal.transactionType?.let { txType = it }
                description = proposal.description ?: spoken
                proposal.categoryName?.let { name ->
                    state.categories.firstOrNull { it.name.equals(name, ignoreCase = true) }?.let {
                        selectedCategoryId = it.id
                    }
                }
                validationError = null
            } else {
                description = spoken
            }
        },
        onError = { validationError = it }
    )

    val displayKind = if (txType == TransactionType.INCOME) CategoryKind.INCOME else CategoryKind.EXPENSE
    val sortedCats = remember(state.categories, displayKind) {
        state.categories.filter { it.kind == displayKind }
            .sortedWith(compareByDescending<com.paisa.finance.data.local.entity.CategoryEntity> { it.usageCount }.thenBy { it.sortOrder })
    }

    ResponsiveBox(maxContentWidth = 680.dp, modifier = Modifier.statusBarsPadding().navigationBarsPadding().imePadding()) { info ->
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = info.horizontalPadding)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            GlassIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onDone)
            Text(if (editTxId == null) "Quick Entry" else "Edit Transaction", style = MaterialTheme.typography.titleLarge, color = colors.textPrimary)
            GlassIconButton(Icons.Rounded.Mic, "Voice input", launchVoice, tint = colors.emeraldAccent)
        }

        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Type Segmented Pills
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    TransactionType.EXPENSE to ("Expense" to colors.expense),
                    TransactionType.INCOME to ("Income" to colors.income),
                    TransactionType.TRANSFER to ("Transfer" to colors.transfer)
                ).forEach { (type, pair) ->
                    val active = txType == type
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (active) pair.second.copy(alpha = 0.22f) else colors.glassSurface)
                            .border(1.dp, if (active) pair.second else colors.glassBorderTop.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                            .clickable { txType = type }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(pair.first, style = MaterialTheme.typography.labelLarge, color = if (active) pair.second else colors.textSecondary)
                    }
                }
            }

            // Big Amount Display
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                accentGlow = when (txType) {
                    TransactionType.EXPENSE -> colors.expense
                    TransactionType.INCOME -> colors.income
                    TransactionType.TRANSFER -> colors.transfer
                }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    val symbol = CurrencyFormatter.specFor(state.currencyCode).symbol
                    Text(symbol, style = MaterialTheme.typography.headlineLarge, color = colors.textSecondary)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = amountText.ifBlank { "0" },
                        style = MaterialTheme.typography.displayLarge.copy(fontWeight = FontWeight.Bold),
                        color = colors.textPrimary
                    )
                }
            }

            // Frequent / Recent Categories (hidden for Transfers)
            if (txType != TransactionType.TRANSFER) {
                Text("Category (Frequent first)", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    sortedCats.forEach { cat ->
                        val selected = selectedCategoryId == cat.id
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (selected) Color(cat.colorHex).copy(alpha = 0.18f) else Color.Transparent)
                                .border(1.dp, if (selected) Color(cat.colorHex) else Color.Transparent, RoundedCornerShape(14.dp))
                                .clickable { selectedCategoryId = cat.id }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            CategoryIcon(cat.iconKey, Color(cat.colorHex), size = 40.dp)
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(cat.name, style = MaterialTheme.typography.labelSmall, color = colors.textPrimary, maxLines = 1)
                        }
                    }
                }
            }

            // Account Picker
            Text(if (txType == TransactionType.TRANSFER) "From Account" else "Account", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                state.accounts.forEach { acc ->
                    val sel = selectedAccountId == acc.id
                    Box(
                        modifier = Modifier.clip(CircleShape)
                            .background(if (sel) colors.emeraldAccent.copy(alpha = 0.22f) else colors.glassSurface)
                            .border(1.dp, if (sel) colors.emeraldAccent else colors.glassBorderTop.copy(alpha = 0.4f), CircleShape)
                            .clickable { selectedAccountId = acc.id }
                            .padding(horizontal = 14.dp, vertical = 7.dp)
                    ) { Text(acc.name, style = MaterialTheme.typography.labelMedium, color = colors.textPrimary) }
                }
            }

            if (txType == TransactionType.TRANSFER) {
                Text("To Account", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.accounts.forEach { acc ->
                        val sel = toAccountId == acc.id
                        Box(
                            modifier = Modifier.clip(CircleShape)
                                .background(if (sel) colors.transfer.copy(alpha = 0.22f) else colors.glassSurface)
                                .border(1.dp, if (sel) colors.transfer else colors.glassBorderTop.copy(alpha = 0.4f), CircleShape)
                                .clickable { toAccountId = acc.id }
                                .padding(horizontal = 14.dp, vertical = 7.dp)
                        ) { Text(acc.name, style = MaterialTheme.typography.labelMedium, color = colors.textPrimary) }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                GlassTextField(description, { description = it }, label = "Description", placeholder = "What was this for?", modifier = Modifier.weight(1f))
                GlassIconButton(
                    icon = Icons.Rounded.AttachFile,
                    contentDescription = "Attach receipt",
                    onClick = { receiptPicker.launch("image/*") },
                    tint = if (receiptUri != null) colors.emeraldAccent else colors.textSecondary,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
            if (receiptUri != null) {
                Text("Receipt attached locally", style = MaterialTheme.typography.labelSmall, color = colors.emeraldAccent)
            }

            GlassTextField(notes, { notes = it }, label = "Notes (optional)", singleLine = false, maxLines = 2)

            (validationError ?: state.error)?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = colors.expense)
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        NumericKeypad(amountText = amountText, onAmountTextChange = { amountText = it })
        Spacer(modifier = Modifier.height(10.dp))
        GlassButton(
            text = if (editTxId == null) "Save ${txType.name.lowercase().replaceFirstChar { it.uppercase() }}" else "Update Transaction",
            onClick = {
                val paise = CurrencyFormatter.parseToPaise(amountText)
                if (paise == null || paise <= 0L) {
                    validationError = "Enter a valid amount greater than zero."
                    return@GlassButton
                }
                if (txType == TransactionType.TRANSFER && selectedAccountId == toAccountId) {
                    validationError = "Source and destination accounts must differ."
                    return@GlassButton
                }
                validationError = null
                viewModel.saveTransaction(
                    id = editTxId,
                    amountPaise = paise,
                    type = txType,
                    categoryId = selectedCategoryId,
                    accountId = selectedAccountId,
                    transferToAccountId = if (txType == TransactionType.TRANSFER) toAccountId else null,
                    dateMillis = dateMillis,
                    description = description,
                    notes = notes,
                    receiptUri = receiptUri,
                    onSaved = onDone
                )
            },
            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
        )
    }
    }
}

@Composable
fun TransactionDetailScreen(
    txId: String,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    viewModel: TransactionsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val colors = PaisaTheme.colors
    var confirmDelete by remember { mutableStateOf(false) }

    val tx = state.transactions.firstOrNull { it.id == txId }
    val cat = tx?.let { t -> state.categories.firstOrNull { it.id == t.categoryId } }
    val acc = tx?.let { t -> state.accounts.firstOrNull { it.id == t.accountId } }
    val toAcc = tx?.transferToAccountId?.let { id -> state.accounts.firstOrNull { it.id == id } }

    Column(
        modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            GlassIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onBack)
            Text("Transaction Details", style = MaterialTheme.typography.headlineMedium, color = colors.textPrimary)
        }

        if (tx == null) {
            EmptyState("Transaction not found", "It may have been deleted.")
            return
        }

        GlassCard(modifier = Modifier.fillMaxWidth(), accentGlow = colors.emeraldAccent) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                CategoryIcon(
                    iconKey = if (tx.type == TransactionType.TRANSFER) "transfer" else cat?.iconKey ?: "other",
                    tintColor = if (tx.type == TransactionType.TRANSFER) colors.transfer else Color(cat?.colorHex ?: 0xFF64748BL),
                    size = 58.dp
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    CurrencyFormatter.format(tx.amountPaise, state.currencyCode, masked = state.hideBalances),
                    style = MaterialTheme.typography.displayMedium,
                    color = when (tx.type) {
                        TransactionType.INCOME -> colors.income
                        TransactionType.EXPENSE -> colors.expense
                        TransactionType.TRANSFER -> colors.transfer
                    }
                )
                Text(tx.description.ifBlank { cat?.name ?: tx.type.name }, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                Spacer(modifier = Modifier.height(4.dp))
                Text(tx.type.name, style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
            }
        }

        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                DetailRow("Date", "${DateUtils.formatFullDate(tx.dateMillis)} • ${DateUtils.formatTime(tx.dateMillis)}")
                DetailRow("Category", cat?.name ?: "-")
                DetailRow("Account", acc?.name ?: "-")
                if (toAcc != null) DetailRow("Destination", toAcc.name)
                DetailRow("Notes", tx.notes ?: "None")
                DetailRow("Sync Status", tx.syncState.name)
                DetailRow("ID", tx.id.take(16))
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            GlassButton("Edit", leadingIcon = Icons.Rounded.Edit, onClick = onEdit, modifier = Modifier.weight(1f))
            GlassButton("Copy", leadingIcon = Icons.Rounded.ContentCopy, isPrimary = false, onClick = { viewModel.duplicateOne(tx.id); onBack() }, modifier = Modifier.weight(1f))
        }
        GlassButton(
            "Delete Transaction",
            leadingIcon = Icons.Rounded.DeleteOutline,
            isPrimary = true,
            accentColor = colors.expense,
            onClick = { confirmDelete = true },
            modifier = Modifier.fillMaxWidth()
        )
    }

    if (confirmDelete) {
        GlassDialog(
            onDismissRequest = { confirmDelete = false },
            title = "Delete Transaction?",
            message = "Account balances will be recalculated automatically.",
            confirmText = "Delete",
            isDestructive = true,
            onConfirm = { viewModel.deleteOne(txId, onDone = onBack) }
        )
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    val colors = PaisaTheme.colors
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
        Text(value, style = MaterialTheme.typography.titleSmall, color = colors.textPrimary)
    }
}
