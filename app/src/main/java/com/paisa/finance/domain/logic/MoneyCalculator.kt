package com.paisa.finance.domain.logic

import com.paisa.finance.domain.model.DebtDirection
import com.paisa.finance.domain.model.TransactionType

/**
 * Pure Kotlin integer-paise financial calculation engine.
 * Guarantees zero floating-point storage or rounding drift.
 */
object MoneyCalculator {

    data class TxBalanceInput(
        val type: TransactionType,
        val amountPaise: Long,
        val accountId: String,
        val transferToAccountId: String? = null,
        val isDeleted: Boolean = false
    )

    fun calculateAccountBalance(
        accountId: String,
        openingBalancePaise: Long,
        transactions: List<TxBalanceInput>
    ): Long {
        var balance = openingBalancePaise
        for (tx in transactions) {
            if (tx.isDeleted) continue
            require(tx.amountPaise >= 0L) { "Transaction amount must be non-negative paise" }
            when (tx.type) {
                TransactionType.INCOME -> {
                    if (tx.accountId == accountId) {
                        balance = Math.addExact(balance, tx.amountPaise)
                    }
                }
                TransactionType.EXPENSE -> {
                    if (tx.accountId == accountId) {
                        balance = Math.subtractExact(balance, tx.amountPaise)
                    }
                }
                TransactionType.TRANSFER -> {
                    if (tx.accountId == accountId && tx.transferToAccountId != accountId) {
                        balance = Math.subtractExact(balance, tx.amountPaise)
                    } else if (tx.transferToAccountId == accountId && tx.accountId != accountId) {
                        balance = Math.addExact(balance, tx.amountPaise)
                    }
                }
            }
        }
        return balance
    }

    /**
     * Computes total income, strictly excluding TRANSFER transactions.
     */
    fun totalIncome(transactions: List<TxBalanceInput>): Long =
        transactions
            .asSequence()
            .filter { !it.isDeleted && it.type == TransactionType.INCOME }
            .fold(0L) { acc, tx -> Math.addExact(acc, tx.amountPaise) }

    /**
     * Computes total expenses, strictly excluding TRANSFER transactions.
     */
    fun totalExpense(transactions: List<TxBalanceInput>): Long =
        transactions
            .asSequence()
            .filter { !it.isDeleted && it.type == TransactionType.EXPENSE }
            .fold(0L) { acc, tx -> Math.addExact(acc, tx.amountPaise) }

    /**
     * Validates a transfer between two accounts.
     */
    fun validateTransfer(
        fromAccountId: String,
        toAccountId: String,
        amountPaise: Long
    ): String? = when {
        amountPaise <= 0L -> "Transfer amount must be greater than zero."
        fromAccountId.isBlank() || toAccountId.isBlank() -> "Select both source and destination accounts."
        fromAccountId == toAccountId -> "Cannot transfer between the same account."
        else -> null
    }

    /**
     * Computes integer percentage used (0..Int.MAX_VALUE), rounded down cleanly.
     */
    fun percentage(partPaise: Long, wholePaise: Long): Int {
        if (wholePaise <= 0L || partPaise <= 0L) return 0
        return ((partPaise * 100L) / wholePaise).coerceAtMost(999L).toInt()
    }

    /**
     * Computes outstanding Udhaar balance and settlement state.
     */
    fun debtRemaining(totalPaise: Long, paymentsPaise: List<Long>): Long {
        val repaid = paymentsPaise.fold(0L) { acc, p -> acc + p.coerceAtLeast(0L) }
        return (totalPaise - repaid).coerceAtLeast(0L)
    }

    fun netUdhaarPosition(debts: List<Triple<DebtDirection, Long, Long>>): Long {
        // Triple(direction, totalPaise, repaidPaise) -> positive means others owe user more
        return debts.fold(0L) { acc, (dir, total, repaid) ->
            val rem = (total - repaid).coerceAtLeast(0L)
            if (dir == DebtDirection.LENT) acc + rem else acc - rem
        }
    }

    /**
     * Computes savings goal progress from contribution deltas.
     */
    fun savingsSavedPaise(contributionsPaise: List<Long>): Long =
        contributionsPaise.fold(0L) { acc, c -> (acc + c).coerceAtLeast(0L) }
}
