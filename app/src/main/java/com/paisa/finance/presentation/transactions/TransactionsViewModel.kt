package com.paisa.finance.presentation.transactions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.paisa.finance.core.common.AppResult
import com.paisa.finance.core.preferences.UserPreferencesStore
import com.paisa.finance.data.local.entity.AccountEntity
import com.paisa.finance.data.local.entity.CategoryEntity
import com.paisa.finance.data.local.entity.SearchHistoryEntity
import com.paisa.finance.data.local.entity.TransactionEntity
import com.paisa.finance.data.repository.AuthRepository
import com.paisa.finance.data.repository.AuthSessionState
import com.paisa.finance.data.repository.LedgerRepository
import com.paisa.finance.domain.logic.AnshCommandParser
import com.paisa.finance.domain.model.SortOrder
import com.paisa.finance.domain.model.TransactionType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class TransactionsUiState(
    val isLoading: Boolean = true,
    val transactions: List<TransactionEntity> = emptyList(),
    val accounts: List<AccountEntity> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val recentSearches: List<SearchHistoryEntity> = emptyList(),
    val searchQuery: String = "",
    val filterType: TransactionType? = null,
    val filterCategoryId: String? = null,
    val filterAccountId: String? = null,
    val dateRangeStart: Long? = null,
    val dateRangeEnd: Long? = null,
    val sortOrder: SortOrder = SortOrder.DATE_DESC,
    val selectedIds: Set<String> = emptySet(),
    val currencyCode: String = "INR",
    val hideBalances: Boolean = false,
    val feedback: String? = null,
    val error: String? = null
)

@HiltViewModel
class TransactionsViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val ledgerRepository: LedgerRepository,
    private val preferencesStore: UserPreferencesStore
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    private val _filterType = MutableStateFlow<TransactionType?>(null)
    private val _filterCategoryId = MutableStateFlow<String?>(null)
    private val _filterAccountId = MutableStateFlow<String?>(null)
    private val _dateStart = MutableStateFlow<Long?>(null)
    private val _dateEnd = MutableStateFlow<Long?>(null)
    private val _sortOrder = MutableStateFlow(SortOrder.DATE_DESC)
    private val _selectedIds = MutableStateFlow<Set<String>>(emptySet())
    private val _feedback = MutableStateFlow<String?>(null)
    private val _error = MutableStateFlow<String?>(null)

    val uiState: StateFlow<TransactionsUiState> = authRepository.sessionState
        .flatMapLatest { session ->
            val uid = (session as? AuthSessionState.Authenticated)?.profile?.uid
                ?: return@flatMapLatest flowOf(TransactionsUiState(isLoading = false))
            combine(
                combine(
                    ledgerRepository.observeTransactions(uid),
                    ledgerRepository.observeActiveAccounts(uid),
                    ledgerRepository.observeCategories(uid),
                    ledgerRepository.observeRecentSearches(uid),
                    preferencesStore.preferencesFlow
                ) { txs, accs, cats, searches, prefs ->
                    BaseData(txs, accs, cats, searches, prefs.currencyCode, prefs.hideBalances)
                },
                combine(_searchQuery, _filterType, _filterCategoryId, _filterAccountId, _sortOrder) { q, t, c, a, s ->
                    QueryFilter(q, t, c, a, s)
                },
                combine(_dateStart, _dateEnd, _selectedIds, _feedback, _error) { ds, de, sel, fb, err ->
                    ExtraState(ds, de, sel, fb, err)
                }
            ) { base, f, e ->
                val catsById = base.cats.associateBy { it.id }
                val accsById = base.accs.associateBy { it.id }
                val qLower = f.query.trim().lowercase()

                val filtered = base.txs.filter { tx ->
                    if (f.type != null && tx.type != f.type) return@filter false
                    if (f.categoryId != null && tx.categoryId != f.categoryId) return@filter false
                    if (f.accountId != null && tx.accountId != f.accountId && tx.transferToAccountId != f.accountId) return@filter false
                    if (e.dateStart != null && tx.dateMillis < e.dateStart) return@filter false
                    if (e.dateEnd != null && tx.dateMillis > e.dateEnd) return@filter false
                    if (qLower.isNotBlank()) {
                        val hay = buildString {
                            append(tx.description.lowercase())
                            append(' ')
                            append(tx.notes?.lowercase().orEmpty())
                            append(' ')
                            append(catsById[tx.categoryId]?.name?.lowercase().orEmpty())
                            append(' ')
                            append(accsById[tx.accountId]?.name?.lowercase().orEmpty())
                            append(' ')
                            append((tx.amountPaise / 100L).toString())
                        }
                        if (!hay.contains(qLower)) return@filter false
                    }
                    true
                }

                val sorted = when (f.sort) {
                    SortOrder.DATE_DESC -> filtered.sortedByDescending { it.dateMillis }
                    SortOrder.DATE_ASC -> filtered.sortedBy { it.dateMillis }
                    SortOrder.AMOUNT_DESC -> filtered.sortedByDescending { it.amountPaise }
                    SortOrder.AMOUNT_ASC -> filtered.sortedBy { it.amountPaise }
                }

                TransactionsUiState(
                    isLoading = false,
                    transactions = sorted,
                    accounts = base.accs,
                    categories = base.cats,
                    recentSearches = base.searches,
                    searchQuery = f.query,
                    filterType = f.type,
                    filterCategoryId = f.categoryId,
                    filterAccountId = f.accountId,
                    dateRangeStart = e.dateStart,
                    dateRangeEnd = e.dateEnd,
                    sortOrder = f.sort,
                    selectedIds = e.selectedIds,
                    currencyCode = base.currencyCode,
                    hideBalances = base.hideBalances,
                    feedback = e.feedback,
                    error = e.error
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TransactionsUiState())

    fun setSearchQuery(query: String) { _searchQuery.value = query }

    fun commitSearch() {
        val uid = authRepository.currentUid ?: return
        viewModelScope.launch { ledgerRepository.recordSearch(uid, _searchQuery.value) }
    }

    fun clearSearchHistory() {
        val uid = authRepository.currentUid ?: return
        viewModelScope.launch { ledgerRepository.clearSearchHistory(uid) }
    }

    fun setFilterType(type: TransactionType?) { _filterType.value = type }
    fun setFilterCategory(categoryId: String?) { _filterCategoryId.value = categoryId }
    fun setFilterAccount(accountId: String?) { _filterAccountId.value = accountId }
    fun setDateRange(start: Long?, end: Long?) { _dateStart.value = start; _dateEnd.value = end }
    fun setSortOrder(order: SortOrder) { _sortOrder.value = order }

    fun clearFilters() {
        _searchQuery.value = ""
        _filterType.value = null
        _filterCategoryId.value = null
        _filterAccountId.value = null
        _dateStart.value = null
        _dateEnd.value = null
        _sortOrder.value = SortOrder.DATE_DESC
    }

    fun toggleSelect(txId: String) {
        val current = _selectedIds.value.toMutableSet()
        if (!current.add(txId)) current.remove(txId)
        _selectedIds.value = current
    }

    fun clearSelection() { _selectedIds.value = emptySet() }

    fun deleteSelected() {
        val ids = _selectedIds.value.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            ledgerRepository.deleteTransactionsBulk(ids)
            _selectedIds.value = emptySet()
            _feedback.value = "Deleted ${ids.size} transaction(s)."
        }
    }

    fun deleteOne(txId: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            ledgerRepository.deleteTransaction(txId)
            _feedback.value = "Transaction deleted."
            onDone()
        }
    }

    fun duplicateOne(txId: String) {
        viewModelScope.launch {
            when (val res = ledgerRepository.duplicateTransaction(txId)) {
                is AppResult.Success -> _feedback.value = "Transaction duplicated."
                is AppResult.Error -> _error.value = res.message
            }
        }
    }

    fun saveTransaction(
        id: String? = null,
        amountPaise: Long,
        type: TransactionType,
        categoryId: String,
        accountId: String,
        transferToAccountId: String?,
        dateMillis: Long,
        description: String,
        notes: String?,
        receiptUri: String?,
        onSaved: () -> Unit
    ) {
        val uid = authRepository.currentUid ?: run {
            _error.value = "No active user session."
            return
        }
        viewModelScope.launch {
            val resolvedAccount = if (accountId.isBlank()) ledgerRepository.ensureDefaultAccountIfEmpty(uid).id else accountId
            when (val res = ledgerRepository.addOrUpdateTransaction(
                uid = uid,
                id = id,
                amountPaise = amountPaise,
                type = type,
                categoryId = categoryId,
                accountId = resolvedAccount,
                transferToAccountId = transferToAccountId,
                dateMillis = dateMillis,
                description = description,
                notes = notes,
                receiptUri = receiptUri
            )) {
                is AppResult.Success -> {
                    _error.value = null
                    _feedback.value = if (id == null) "Transaction saved." else "Transaction updated."
                    onSaved()
                }
                is AppResult.Error -> _error.value = res.message
            }
        }
    }

    fun parseVoiceTranscript(transcript: String) = AnshCommandParser.parseUserInputToProposal(transcript)

    fun clearFeedback() { _feedback.value = null; _error.value = null }

    suspend fun getTransactionById(id: String): TransactionEntity? = ledgerRepository.getTransaction(id)

    private data class BaseData(
        val txs: List<TransactionEntity>,
        val accs: List<AccountEntity>,
        val cats: List<CategoryEntity>,
        val searches: List<SearchHistoryEntity>,
        val currencyCode: String,
        val hideBalances: Boolean
    )

    private data class QueryFilter(
        val query: String,
        val type: TransactionType?,
        val categoryId: String?,
        val accountId: String?,
        val sort: SortOrder
    )

    private data class ExtraState(
        val dateStart: Long?,
        val dateEnd: Long?,
        val selectedIds: Set<String>,
        val feedback: String?,
        val error: String?
    )
}
