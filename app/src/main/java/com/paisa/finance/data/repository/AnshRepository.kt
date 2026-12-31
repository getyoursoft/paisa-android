package com.paisa.finance.data.repository

import com.paisa.finance.core.common.AppResult
import com.paisa.finance.core.common.CurrencyFormatter
import com.paisa.finance.core.common.DateUtils
import com.paisa.finance.core.preferences.UserPreferencesStore
import com.paisa.finance.data.local.dao.AccountDao
import com.paisa.finance.data.local.dao.BudgetDao
import com.paisa.finance.data.local.dao.CategoryDao
import com.paisa.finance.data.local.dao.ChatDao
import com.paisa.finance.data.local.dao.SavingsGoalDao
import com.paisa.finance.data.local.dao.TransactionDao
import com.paisa.finance.data.local.entity.ChatConversationEntity
import com.paisa.finance.data.local.entity.ChatMessageEntity
import com.paisa.finance.data.remote.AnshStreamEvent
import com.paisa.finance.data.remote.GroqAiClient
import com.paisa.finance.data.remote.GroqChatMessage
import com.paisa.finance.domain.logic.AnshCommandParser
import com.paisa.finance.domain.logic.MoneyCalculator
import com.paisa.finance.domain.model.AnshActionProposal
import com.paisa.finance.domain.model.BudgetPeriod
import com.paisa.finance.domain.model.CategoryKind
import com.paisa.finance.domain.model.TransactionType
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.json.Json
import java.time.YearMonth
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Orchestrates ANSH — Powered by Groq:
 *  - Persists multi-conversation chat history in Room
 *  - Streams Groq responses via Backend Proxy or encrypted BYOK
 *  - Builds minimal authorized financial context strictly after explicit user consent
 *  - Surfaces validated action proposals (never directly mutates DB or runs SQL!)
 */
@Singleton
class AnshRepository @Inject constructor(
    private val chatDao: ChatDao,
    private val transactionDao: TransactionDao,
    private val categoryDao: CategoryDao,
    private val accountDao: AccountDao,
    private val budgetDao: BudgetDao,
    private val savingsGoalDao: SavingsGoalDao,
    private val ledgerRepository: LedgerRepository,
    private val planningRepository: PlanningRepository,
    private val authRepository: AuthRepository,
    private val preferencesStore: UserPreferencesStore,
    private val groqAiClient: GroqAiClient
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun observeConversations(uid: String): Flow<List<ChatConversationEntity>> =
        chatDao.observeConversations(uid)

    fun observeMessages(conversationId: String): Flow<List<ChatMessageEntity>> =
        chatDao.observeMessages(conversationId)

    suspend fun createConversation(uid: String, title: String = "New chat"): ChatConversationEntity {
        val now = System.currentTimeMillis()
        val conv = ChatConversationEntity(
            id = UUID.randomUUID().toString(),
            ownerUid = uid,
            title = title,
            createdAt = now,
            updatedAt = now
        )
        chatDao.upsertConversation(conv)
        return conv
    }

    suspend fun clearConversation(conversationId: String) {
        chatDao.clearConversationMessages(conversationId)
    }

    suspend fun deleteConversation(conversationId: String) {
        chatDao.deleteConversation(conversationId)
    }

    suspend fun sendMessage(
        uid: String,
        conversationId: String,
        userText: String,
        onStreamingUpdate: (String) -> Unit
    ): AppResult<ChatMessageEntity> {
        val trimmed = userText.trim()
        if (trimmed.isEmpty()) return AppResult.Error("Type a message for ANSH.")

        val now = System.currentTimeMillis()
        val userMsg = ChatMessageEntity(
            id = UUID.randomUUID().toString(),
            conversationId = conversationId,
            role = "user",
            content = trimmed,
            createdAt = now
        )
        chatDao.upsertMessage(userMsg)
        chatDao.touchConversation(conversationId, trimmed.take(38), now)

        val assistantMsgId = UUID.randomUUID().toString()
        val placeholder = ChatMessageEntity(
            id = assistantMsgId,
            conversationId = conversationId,
            role = "assistant",
            content = "",
            createdAt = now + 1L
        )
        chatDao.upsertMessage(placeholder)

        // Check deterministic local natural-language command proposal (fast Hinglish/EN action extraction)
        val localProposal = AnshCommandParser.parseUserInputToProposal(trimmed, now)
        if (localProposal != null) {
            val reply = when (localProposal.actionType) {
                "ADD_TRANSACTION" -> "Maine aapki entry parse kar li hai. Kripya neeche preview confirm karein, tabhi yeh database mein save hogi."
                "CREATE_BUDGET" -> "I prepared this budget proposal for you. Review and confirm below to save it."
                "CREATE_REMINDER" -> "I prepared a bill reminder preview. Please confirm below to schedule it."
                else -> "Please confirm the proposed action below."
            }
            val propJson = json.encodeToString(AnshActionProposal.serializer(), localProposal)
            chatDao.updateMessage(assistantMsgId, reply, propJson, isError = false)
            return AppResult.Success(placeholder.copy(content = reply, proposalJson = propJson))
        }

        val prefs = preferencesStore.current()
        if (!prefs.aiConsentGranted) {
            val msg = "Please enable AI Financial Context Consent first so ANSH can answer questions using your authorized local summaries (or use natural-language expense entry like \"Aaj 150 food kharch hue\")."
            chatDao.updateMessage(assistantMsgId, msg, null, isError = true)
            return AppResult.Error(msg)
        }

        // Build minimal, anonymized financial context strictly for authorized user records
        val contextSummary = buildMinimalFinancialContext(uid, prefs.currencyCode)
        val systemPrompt = """
            You are ANSH, the built-in AI financial assistant inside PAISA (branded: ANSH — Powered by Groq).
            Support English, Hindi, and friendly Hinglish naturally.
            Rules:
            - Only cite figures present in the authorized PAISA summary below. NEVER invent or fabricate transactions, balances, or insights.
            - You are NOT a SEBI-registered financial advisor. Never promise returns or recommend guaranteed investments.
            - Keep answers concise, crisp, and practical.
            - If the user asks to add a transaction, budget, or reminder, include ONE JSON block formatted strictly as:
              ```paisa_action
              {"actionType":"ADD_TRANSACTION","title":"...","summary":"...","amountPaise":15000,"transactionType":"EXPENSE","categoryName":"Food","description":"..."}
              ```
              Never claim the record is already saved — the user must tap Confirm in PAISA.

            AUTHORIZED PAISA SUMMARY (NO PII, NO ACCOUNT NUMBERS):
            $contextSummary
        """.trimIndent()

        val history = chatDao.getMessages(conversationId)
            .filter { it.id != assistantMsgId && !it.isError && it.content.isNotBlank() }
            .takeLast(10)
            .map { GroqChatMessage(role = it.role, content = it.content) }

        val byokKey = preferencesStore.getDecryptedByokApiKey()
        val idToken = authRepository.getFirebaseIdToken()
        val buffer = StringBuilder()
        var streamError: String? = null

        groqAiClient.streamChat(
            mode = prefs.aiMode,
            proxyBaseUrl = prefs.aiProxyUrl,
            byokApiKey = byokKey,
            firebaseIdToken = idToken,
            modelId = prefs.aiModelId,
            messages = listOf(GroqChatMessage("system", systemPrompt)) + history
        ).collect { event ->
            when (event) {
                is AnshStreamEvent.Delta -> {
                    buffer.append(event.text)
                    onStreamingUpdate(AnshCommandParser.stripActionBlock(buffer.toString()))
                }
                is AnshStreamEvent.Done -> Unit
                is AnshStreamEvent.Error -> streamError = event.message
            }
        }

        if (streamError != null && buffer.isEmpty()) {
            // Honest offline local summary fallback for direct balance/spending/budget queries
            val fallback = buildOfflineLocalAnswer(uid, trimmed, prefs.currencyCode)
            val finalContent = if (fallback != null) {
                "$fallback\n\n_(Offline local calculation — live Groq note: $streamError)_"
            } else {
                streamError!!
            }
            chatDao.updateMessage(assistantMsgId, finalContent, null, isError = fallback == null)
            return if (fallback != null) {
                AppResult.Success(placeholder.copy(content = finalContent))
            } else {
                AppResult.Error(streamError!!)
            }
        }

        val fullText = buffer.toString()
        val proposal = AnshCommandParser.extractProposalFromAiResponse(fullText, System.currentTimeMillis())
        val cleaned = AnshCommandParser.stripActionBlock(fullText).ifBlank {
            if (proposal != null) "Please review and confirm this action preview below." else "No response received."
        }
        val proposalJson = proposal?.let { json.encodeToString(AnshActionProposal.serializer(), it) }
        chatDao.updateMessage(assistantMsgId, cleaned, proposalJson, isError = false)
        return AppResult.Success(placeholder.copy(content = cleaned, proposalJson = proposalJson))
    }

    /**
     * Executes a validated ANSH proposal through the app's repositories ONLY after explicit user confirmation.
     */
    suspend fun executeConfirmedProposal(
        uid: String,
        messageId: String,
        proposal: AnshActionProposal
    ): AppResult<String> {
        val result: AppResult<String> = when (proposal.actionType) {
            "ADD_TRANSACTION" -> {
                val amount = proposal.amountPaise
                    ?: return AppResult.Error("Invalid proposal amount.")
                val type = proposal.transactionType ?: TransactionType.EXPENSE
                val accounts = accountDao.getAccounts(uid).filter { !it.isArchived }
                val account = accounts.firstOrNull {
                    !proposal.accountName.isNullOrBlank() && it.name.equals(proposal.accountName, ignoreCase = true)
                } ?: ledgerRepository.ensureDefaultAccountIfEmpty(uid)
                val targetKind = if (type == TransactionType.INCOME) CategoryKind.INCOME else CategoryKind.EXPENSE
                val cats = categoryDao.getAll(uid).filter { it.kind == targetKind }
                val cat = cats.firstOrNull {
                    it.name.equals(proposal.categoryName, ignoreCase = true)
                } ?: cats.firstOrNull { it.name.equals("Other", ignoreCase = true) }
                    ?: return AppResult.Error("No matching category found.")

                when (val saved = ledgerRepository.addOrUpdateTransaction(
                    uid = uid,
                    amountPaise = amount,
                    type = type,
                    categoryId = cat.id,
                    accountId = account.id,
                    dateMillis = proposal.dateMillis ?: System.currentTimeMillis(),
                    description = proposal.description ?: cat.name,
                    notes = "Added via ANSH (confirmed by user)"
                )) {
                    is AppResult.Success -> AppResult.Success("Saved ${CurrencyFormatter.format(amount)} (${cat.name}) to ${account.name}.")
                    is AppResult.Error -> saved
                }
            }
            "CREATE_BUDGET" -> {
                val limit = proposal.amountPaise ?: return AppResult.Error("Invalid budget amount.")
                val cats = categoryDao.getAll(uid)
                val cat = proposal.categoryName?.let { name ->
                    cats.firstOrNull { it.name.equals(name, ignoreCase = true) }
                }
                when (val saved = ledgerRepository.saveBudget(
                    uid = uid,
                    name = proposal.description ?: proposal.title,
                    categoryId = cat?.id,
                    limitPaise = limit,
                    period = BudgetPeriod.MONTHLY,
                    yearMonth = YearMonth.now()
                )) {
                    is AppResult.Success -> AppResult.Success("Budget saved: ${saved.data.name} (${CurrencyFormatter.format(limit)}).")
                    is AppResult.Error -> saved
                }
            }
            "CREATE_REMINDER" -> {
                val due = proposal.dueDateMillis ?: (System.currentTimeMillis() + 86_400_000L)
                when (val saved = planningRepository.saveReminder(
                    uid = uid,
                    title = proposal.description ?: proposal.title,
                    amountPaise = proposal.amountPaise,
                    dueDateMillis = due
                )) {
                    is AppResult.Success -> AppResult.Success("Reminder scheduled for ${DateUtils.formatFullDate(due)}.")
                    is AppResult.Error -> saved
                }
            }
            else -> AppResult.Error("Unsupported action type.")
        }

        if (result is AppResult.Success) {
            chatDao.markProposalExecuted(messageId)
        }
        return result
    }

    suspend fun fetchAvailableModels(): AppResult<List<String>> {
        val prefs = preferencesStore.current()
        val key = preferencesStore.getDecryptedByokApiKey()
        val token = authRepository.getFirebaseIdToken()
        return groqAiClient.fetchAvailableModels(prefs.aiMode, prefs.aiProxyUrl, key, token)
    }

    fun decodeProposal(proposalJson: String?): AnshActionProposal? =
        proposalJson?.let {
            runCatching { json.decodeFromString(AnshActionProposal.serializer(), it) }.getOrNull()
        }

    private suspend fun buildMinimalFinancialContext(uid: String, currencyCode: String): String {
        val ym = YearMonth.now()
        val (mStart, mEnd) = DateUtils.monthBounds(ym)
        val (tStart, tEnd) = DateUtils.todayBounds()
        val allTxs = transactionDao.getAllActive(uid)
        val monthTxs = allTxs.filter { it.dateMillis in mStart..mEnd }
        val todayExpense = allTxs.filter { it.type == TransactionType.EXPENSE && it.dateMillis in tStart..tEnd }
            .sumOf { it.amountPaise }
        val monthIncome = monthTxs.filter { it.type == TransactionType.INCOME }.sumOf { it.amountPaise }
        val monthExpense = monthTxs.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountPaise }
        val cats = categoryDao.getAll(uid).associateBy { it.id }
        val topCats = monthTxs
            .filter { it.type == TransactionType.EXPENSE }
            .groupBy { cats[it.categoryId]?.name ?: "Other" }
            .mapValues { (_, list) -> list.sumOf { it.amountPaise } }
            .entries.sortedByDescending { it.value }.take(6)
            .joinToString(", ") { "${it.key}: ${CurrencyFormatter.format(it.value, currencyCode)}" }

        val accounts = accountDao.getAccounts(uid).filter { !it.isArchived }
        val totalBalance = accounts.sumOf { it.currentBalancePaise }
        val budgets = budgetDao.getAllActive(uid)
        val budgetStatuses = ledgerRepository.computeBudgetStatuses(budgets, allTxs, cats)
        val budgetLine = budgetStatuses.joinToString("; ") {
            "${it.name}: spent ${CurrencyFormatter.format(it.spentPaise, currencyCode)} of ${CurrencyFormatter.format(it.limitPaise, currencyCode)} (${it.percentageUsed}%)"
        }.ifBlank { "No budgets configured" }
        val goals = savingsGoalDao.getGoals(uid)
        val goalsLine = goals.joinToString("; ") {
            "${it.name}: ${CurrencyFormatter.format(it.savedPaise, currencyCode)} / ${CurrencyFormatter.format(it.targetPaise, currencyCode)}"
        }.ifBlank { "No savings goals" }

        return buildString {
            appendLine("Month: ${DateUtils.formatMonthYear(ym)}")
            appendLine("Total Balance: ${CurrencyFormatter.format(totalBalance, currencyCode)}")
            appendLine("Today Expense: ${CurrencyFormatter.format(todayExpense, currencyCode)}")
            appendLine("Monthly Income: ${CurrencyFormatter.format(monthIncome, currencyCode)}")
            appendLine("Monthly Expense: ${CurrencyFormatter.format(monthExpense, currencyCode)}")
            appendLine("Top Expense Categories: ${topCats.ifBlank { "None" }}")
            appendLine("Budgets: $budgetLine")
            appendLine("Savings Goals: $goalsLine")
        }
    }

    private suspend fun buildOfflineLocalAnswer(uid: String, query: String, currencyCode: String): String? {
        val lower = query.lowercase()
        val ym = YearMonth.now()
        val (mStart, mEnd) = DateUtils.monthBounds(ym)
        val (tStart, tEnd) = DateUtils.todayBounds()
        val allTxs = transactionDao.getAllActive(uid)
        val monthTxs = allTxs.filter { it.dateMillis in mStart..mEnd }
        val cats = categoryDao.getAll(uid).associateBy { it.id }

        return when {
            lower.contains("budget") || lower.contains("बजट") -> {
                val budgets = budgetDao.getAllActive(uid)
                val statuses = ledgerRepository.computeBudgetStatuses(budgets, allTxs, cats)
                if (statuses.isEmpty()) "Abhi koi monthly budget set nahi hai. Budgets tab se apna pehla budget banayein."
                else statuses.joinToString("\n") {
                    "• ${it.name}: ${CurrencyFormatter.format(it.spentPaise, currencyCode)} / ${CurrencyFormatter.format(it.limitPaise, currencyCode)} (${it.percentageUsed}% used, remaining ${CurrencyFormatter.format(it.remainingPaise, currencyCode)})"
                }
            }
            lower.contains("today") || lower.contains("aaj") || lower.contains("आज") -> {
                val todayExp = allTxs.filter { it.type == TransactionType.EXPENSE && it.dateMillis in tStart..tEnd }
                    .sumOf { it.amountPaise }
                "Aaj ka total recorded kharcha: ${CurrencyFormatter.format(todayExp, currencyCode)}."
            }
            lower.contains("month") || lower.contains("kharch") || lower.contains("spent") || lower.contains("expense") -> {
                val exp = monthTxs.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountPaise }
                val inc = monthTxs.filter { it.type == TransactionType.INCOME }.sumOf { it.amountPaise }
                val top = monthTxs.filter { it.type == TransactionType.EXPENSE }
                    .groupBy { cats[it.categoryId]?.name ?: "Other" }
                    .mapValues { it.value.sumOf { tx -> tx.amountPaise } }
                    .maxByOrNull { it.value }
                val topNote = top?.let { "\nTop category: ${it.key} (${CurrencyFormatter.format(it.value, currencyCode)})." }.orEmpty()
                "${DateUtils.formatMonthYear(ym)} summary:\n• Total Expenses: ${CurrencyFormatter.format(exp, currencyCode)}\n• Total Income: ${CurrencyFormatter.format(inc, currencyCode)}\n• Net Savings: ${CurrencyFormatter.format(inc - exp, currencyCode, includeSign = true)}$topNote"
            }
            lower.contains("balance") -> {
                val total = accountDao.getAccounts(uid).filter { !it.isArchived }.sumOf { it.currentBalancePaise }
                "Total recorded balance across active accounts: ${CurrencyFormatter.format(total, currencyCode)}."
            }
            else -> null
        }
    }
}
