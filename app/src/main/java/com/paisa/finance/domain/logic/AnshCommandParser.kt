package com.paisa.finance.domain.logic

import com.paisa.finance.core.common.CurrencyFormatter
import com.paisa.finance.domain.model.AnshActionProposal
import com.paisa.finance.domain.model.TransactionType
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.util.Locale

/**
 * Validated parser for ANSH natural-language commands (English + Hindi + Hinglish)
 * and structured JSON action proposals returned by Groq.
 *
 * SECURITY: Never executes arbitrary SQL or unrestricted commands.
 * Proposals are always surfaced to the user for explicit confirmation before repository execution.
 */
object AnshCommandParser {

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    private val amountPattern = Regex(
        """(?:₹|rs\.?|inr|rupaye|rupees?|रुपये|रुपए)?\s*(\d{1,9}(?:,\d{2,3})*(?:\.\d{1,2})?)\s*(?:₹|rs\.?|inr|rupaye|rupees?|रुपये|रुपए)?""",
        RegexOption.IGNORE_CASE
    )

    private val expenseHints = listOf(
        "spent", "spend", "expense", "kharch", "kharcha", "paid", "bought", "buy",
        "added", "add", "diya", "diye", "hua", "hue", "खर्च", "दिए", "भुगतान"
    )
    private val incomeHints = listOf(
        "earned", "income", "received", "salary", "credit", "credited", "mila", "mile",
        "kamaya", "vetan", "आय", "वेतन", "मिला"
    )
    private val reminderHints = listOf(
        "remind", "reminder", "bill", "due", "yaad", "याद", "बिल"
    )
    private val budgetHints = listOf(
        "budget", "limit", "बजट"
    )

    private val categoryKeywords: Map<String, List<String>> = mapOf(
        "Food" to listOf("food", "khana", "dinner", "lunch", "breakfast", "cafe", "tea", "chai", "coffee", "snack", "pizza", "burger", "swiggy", "zomato", "restaurant", "खाना"),
        "Groceries" to listOf("grocery", "groceries", "sabzi", "vegetable", "milk", "doodh", "kirana", "ration", "blinkit", "zepto", "bigbasket", "किराना", "सब्जी"),
        "Transportation" to listOf("auto", "cab", "uber", "ola", "rapido", "metro", "bus", "train", "rickshaw", "taxi", "fare", "transport", "यातायात"),
        "Fuel" to listOf("petrol", "diesel", "fuel", "cng", "ev charge", "पेट्रोल"),
        "Shopping" to listOf("shopping", "clothes", "amazon", "flipkart", "myntra", "shoes", "shirt", "kapde", "खरीदारी"),
        "Education" to listOf("book", "course", "tuition", "fees", "college", "school", "study", "exam", "शिक्षा"),
        "Entertainment" to listOf("movie", "netflix", "hotstar", "spotify", "prime", "game", "cinema", "concert", "मनोरंजन"),
        "Healthcare" to listOf("medicine", "doctor", "hospital", "pharmacy", "health", "checkup", "dawai", "दवाई", "डॉक्टर"),
        "Bills" to listOf("electricity", "bijli", "water", "gas", "wifi", "broadband", "bill", "utility", "बिजली", "बिल"),
        "Rent" to listOf("rent", "kiraya", "landlord", "किराया"),
        "Travel" to listOf("flight", "hotel", "trip", "vacation", "ticket", "travel", "यात्रा"),
        "Recharge" to listOf("recharge", "jio", "airtel", "vi", "mobile", "prepaid", "postpaid", "रिचार्ज"),
        "Personal care" to listOf("salon", "haircut", "gym", "skincare", "grooming", "spa"),
        "Family" to listOf("family", "parents", "mummy", "papa", "home", "ghar", "परिवार"),
        "Salary" to listOf("salary", "vetan", "paycheck", "वेतन"),
        "Freelancing" to listOf("freelance", "client", "project", "gig"),
        "Business" to listOf("business", "sales", "profit", "vyapar"),
        "Pocket money" to listOf("pocket money", "allowance", "kharch paani"),
        "Gift" to listOf("gift", "shagun", "bonus", "तोहफा"),
        "Interest" to listOf("interest", "dividend", "byaj", "fd")
    )

    fun parseUserInputToProposal(
        rawInput: String,
        nowMillis: Long = System.currentTimeMillis()
    ): AnshActionProposal? {
        val text = rawInput.trim()
        if (text.isEmpty()) return null
        val lower = text.lowercase(Locale.ENGLISH)

        // Do not mistake pure analytical questions for mutations
        val isQuestion = lower.contains("?") ||
            lower.contains("kitna") ||
            lower.contains("kitne") ||
            lower.contains("how much") ||
            lower.contains("batao") ||
            lower.contains("explain") ||
            lower.contains("summary") ||
            lower.contains("situation") ||
            lower.startsWith("show ") ||
            lower.startsWith("what ")
        if (isQuestion) return null

        val match = amountPattern.findAll(text).firstOrNull {
            val rawNum = it.groupValues[1].replace(",", "")
            (rawNum.toDoubleOrNull() ?: 0.0) > 0.0
        }

        val amountPaise = match?.groupValues?.get(1)?.let { CurrencyFormatter.parseToPaise(it) }

        if (reminderHints.any { lower.contains(it) }) {
            return AnshActionProposal(
                actionType = "CREATE_REMINDER",
                title = "Create Bill Reminder",
                summary = text.take(80),
                amountPaise = amountPaise,
                description = text.take(80),
                dueDateMillis = nowMillis + 24L * 60L * 60L * 1000L
            )
        }

        if (amountPaise == null || amountPaise <= 0L) return null

        if (budgetHints.any { lower.contains(it) } && (lower.contains("set") || lower.contains("create") || lower.contains("banao"))) {
            val cat = detectCategory(lower, isIncome = false)
            return AnshActionProposal(
                actionType = "CREATE_BUDGET",
                title = if (cat != null) "Set $cat Budget" else "Set Monthly Budget",
                summary = "Limit: ${CurrencyFormatter.format(amountPaise)}",
                amountPaise = amountPaise,
                categoryName = cat,
                description = if (cat != null) "$cat Budget" else "Monthly Budget"
            )
        }

        val isIncome = incomeHints.any { lower.contains(it) } && !expenseHints.any { lower.contains(it) }
        val isExpense = expenseHints.any { lower.contains(it) }
        val detectedCategory = detectCategory(lower, isIncome)

        if (!isIncome && !isExpense && detectedCategory == null) return null

        val txType = if (isIncome) TransactionType.INCOME else TransactionType.EXPENSE
        val finalCat = detectedCategory ?: "Other"
        val cleanDesc = text
            .replace(Regex("^(add|record|log|spent|paid)\\s+", RegexOption.IGNORE_CASE), "")
            .take(64)
            .replaceFirstChar { it.uppercaseChar() }

        return AnshActionProposal(
            actionType = "ADD_TRANSACTION",
            title = if (txType == TransactionType.INCOME) "Add Income Entry" else "Add Expense Entry",
            summary = "${CurrencyFormatter.format(amountPaise)} • $finalCat",
            amountPaise = amountPaise,
            transactionType = txType,
            categoryName = finalCat,
            description = cleanDesc.ifBlank { finalCat },
            dateMillis = nowMillis
        )
    }

    /**
     * Parses a fenced ```paisa_action { ... } ``` JSON block emitted by Groq into a validated proposal.
     */
    fun extractProposalFromAiResponse(aiText: String, nowMillis: Long = System.currentTimeMillis()): AnshActionProposal? {
        val blockRegex = Regex("```paisa_action\\s*(\\{[\\s\\S]*?\\})\\s*```", RegexOption.IGNORE_CASE)
        val rawJson = blockRegex.find(aiText)?.groupValues?.get(1) ?: return null
        return runCatching {
            val obj = json.parseToJsonElement(rawJson).jsonObject
            val actionType = obj["actionType"]?.jsonPrimitive?.content?.uppercase() ?: return null
            if (actionType !in setOf("ADD_TRANSACTION", "CREATE_BUDGET", "CREATE_REMINDER", "NAVIGATE")) {
                return null
            }
            val amountPaise = obj["amountPaise"]?.jsonPrimitive?.content?.toLongOrNull()
                ?.takeIf { it > 0L && it <= 100_000_000_000L }
            val txType = obj["transactionType"]?.jsonPrimitive?.content?.uppercase()?.let {
                runCatching { TransactionType.valueOf(it) }.getOrNull()
            }
            val category = obj["categoryName"]?.jsonPrimitive?.content?.take(40)
            val desc = obj["description"]?.jsonPrimitive?.content?.take(100)
            val route = obj["targetRoute"]?.jsonPrimitive?.content?.take(40)
            if (actionType == "ADD_TRANSACTION" && (amountPaise == null || txType == null)) return null
            if (actionType == "CREATE_BUDGET" && amountPaise == null) return null

            AnshActionProposal(
                actionType = actionType,
                title = obj["title"]?.jsonPrimitive?.content?.take(60) ?: actionType.replace("_", " "),
                summary = obj["summary"]?.jsonPrimitive?.content?.take(120)
                    ?: (amountPaise?.let { CurrencyFormatter.format(it) } ?: desc.orEmpty()),
                amountPaise = amountPaise,
                transactionType = txType,
                categoryName = category,
                description = desc,
                dateMillis = nowMillis,
                dueDateMillis = nowMillis + 24L * 60L * 60L * 1000L,
                targetRoute = route
            )
        }.getOrNull()
    }

    fun stripActionBlock(aiText: String): String =
        aiText.replace(Regex("```paisa_action[\\s\\S]*?```", RegexOption.IGNORE_CASE), "").trim()

    private fun detectCategory(lower: String, isIncome: Boolean): String? {
        val candidates = if (isIncome) {
            listOf("Salary", "Freelancing", "Business", "Pocket money", "Gift", "Interest")
        } else {
            listOf(
                "Food", "Groceries", "Transportation", "Fuel", "Shopping", "Education",
                "Entertainment", "Healthcare", "Bills", "Rent", "Travel", "Recharge",
                "Personal care", "Family"
            )
        }
        return candidates.firstOrNull { cat ->
            categoryKeywords[cat]?.any { kw -> lower.contains(kw) } == true
        }
    }
}
