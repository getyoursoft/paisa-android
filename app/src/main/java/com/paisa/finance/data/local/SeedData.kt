package com.paisa.finance.data.local

import com.paisa.finance.data.local.entity.AccountEntity
import com.paisa.finance.data.local.entity.CategoryEntity
import com.paisa.finance.domain.model.AccountType
import com.paisa.finance.domain.model.CategoryKind
import com.paisa.finance.domain.model.SyncState

/**
 * Default Indian personal finance categories and initial account helpers.
 * ZERO fake/sample transactions are ever seeded.
 */
object SeedData {

    fun defaultCategoriesForUser(ownerUid: String): List<CategoryEntity> {
        val now = System.currentTimeMillis()
        val expenseSpecs = listOf(
            Triple("food", "Food", 0xFFEF6B6BL),
            Triple("groceries", "Groceries", 0xFF22C58BL),
            Triple("transport", "Transportation", 0xFF56B4E9L),
            Triple("fuel", "Fuel", 0xFFFB923CL),
            Triple("shopping", "Shopping", 0xFFA78BFAL),
            Triple("education", "Education", 0xFF60A5FAL),
            Triple("entertainment", "Entertainment", 0xFFF472B6L),
            Triple("healthcare", "Healthcare", 0xFF2DD4BFL),
            Triple("bills", "Bills", 0xFFF5B841L),
            Triple("rent", "Rent", 0xFF94A3B8L),
            Triple("travel", "Travel", 0xFF38BDF8L),
            Triple("recharge", "Recharge", 0xFF818CF8L),
            Triple("personal", "Personal care", 0xFFE879F9L),
            Triple("family", "Family", 0xFF34D399L),
            Triple("other", "Other", 0xFF64748BL)
        )
        val incomeSpecs = listOf(
            Triple("salary", "Salary", 0xFF22C58BL),
            Triple("freelance", "Freelancing", 0xFF34D399L),
            Triple("business", "Business", 0xFF56B4E9L),
            Triple("pocket", "Pocket money", 0xFFF5B841L),
            Triple("gift", "Gift", 0xFFF472B6L),
            Triple("interest", "Interest", 0xFFA78BFAL),
            Triple("other", "Other", 0xFF64748BL)
        )

        val expenses = expenseSpecs.mapIndexed { idx, (icon, name, color) ->
            CategoryEntity(
                id = "${ownerUid}_cat_exp_$icon",
                ownerUid = ownerUid,
                name = name,
                kind = CategoryKind.EXPENSE,
                iconKey = icon,
                colorHex = color,
                isDefault = true,
                sortOrder = idx,
                updatedAt = now,
                syncState = SyncState.PENDING
            )
        }
        val incomes = incomeSpecs.mapIndexed { idx, (icon, name, color) ->
            CategoryEntity(
                id = "${ownerUid}_cat_inc_$icon",
                ownerUid = ownerUid,
                name = name,
                kind = CategoryKind.INCOME,
                iconKey = icon,
                colorHex = color,
                isDefault = true,
                sortOrder = idx,
                updatedAt = now,
                syncState = SyncState.PENDING
            )
        }
        return expenses + incomes
    }

    fun transferCategoryId(ownerUid: String): String = "${ownerUid}_cat_exp_other"

    fun createInitialAccount(
        ownerUid: String,
        name: String,
        type: AccountType,
        openingBalancePaise: Long
    ): AccountEntity {
        val now = System.currentTimeMillis()
        val (icon, color) = when (type) {
            AccountType.CASH -> "cash" to 0xFF22C58BL
            AccountType.BANK -> "bank" to 0xFF56B4E9L
            AccountType.UPI -> "upi" to 0xFFA78BFAL
            AccountType.SAVINGS -> "savings" to 0xFFF5B841L
            AccountType.CUSTOM -> "wallet" to 0xFF34D399L
        }
        return AccountEntity(
            id = "${ownerUid}_acc_${java.util.UUID.randomUUID().toString().take(8)}",
            ownerUid = ownerUid,
            name = name.trim().ifBlank { type.name },
            type = type,
            openingBalancePaise = openingBalancePaise,
            currentBalancePaise = openingBalancePaise,
            colorHex = color,
            iconKey = icon,
            createdAt = now,
            updatedAt = now,
            syncState = SyncState.PENDING
        )
    }
}
