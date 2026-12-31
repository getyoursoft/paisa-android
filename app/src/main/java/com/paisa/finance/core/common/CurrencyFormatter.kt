package com.paisa.finance.core.common

import kotlin.math.abs

/**
 * Formats integer paise (1/100th unit) into display strings without floating-point arithmetic.
 * Defaults to Indian numbering system (Lakhs/Crores, e.g. ₹1,23,456.78) for INR.
 */
object CurrencyFormatter {

    data class CurrencySpec(
        val code: String,
        val symbol: String,
        val name: String,
        val indianGrouping: Boolean = false
    )

    val supportedCurrencies: List<CurrencySpec> = listOf(
        CurrencySpec("INR", "₹", "Indian Rupee", indianGrouping = true),
        CurrencySpec("USD", "$", "US Dollar"),
        CurrencySpec("EUR", "€", "Euro"),
        CurrencySpec("GBP", "£", "British Pound"),
        CurrencySpec("AED", "AED ", "UAE Dirham"),
        CurrencySpec("SGD", "S$", "Singapore Dollar")
    )

    fun specFor(code: String): CurrencySpec =
        supportedCurrencies.firstOrNull { it.code.equals(code, ignoreCase = true) }
            ?: supportedCurrencies.first()

    fun format(
        amountPaise: Long,
        currencyCode: String = "INR",
        showDecimals: Boolean = true,
        includeSign: Boolean = false,
        masked: Boolean = false
    ): String {
        if (masked) {
            val spec = specFor(currencyCode)
            return "${spec.symbol}••••••"
        }
        val spec = specFor(currencyCode)
        val isNegative = amountPaise < 0L
        val absValue = if (amountPaise == Long.MIN_VALUE) Long.MAX_VALUE else abs(amountPaise)
        val whole = absValue / 100L
        val fraction = absValue % 100L

        val groupedWhole = if (spec.indianGrouping) {
            formatIndianGrouping(whole)
        } else {
            formatStandardGrouping(whole)
        }

        val sign = when {
            isNegative -> "-"
            includeSign && amountPaise > 0L -> "+"
            else -> ""
        }

        return if (showDecimals && (fraction != 0L || showDecimals)) {
            val fracStr = fraction.toString().padStart(2, '0')
            "$sign${spec.symbol}$groupedWhole.$fracStr"
        } else {
            "$sign${spec.symbol}$groupedWhole"
        }
    }

    fun formatCompact(amountPaise: Long, currencyCode: String = "INR"): String {
        val spec = specFor(currencyCode)
        val isNegative = amountPaise < 0L
        val absPaise = abs(amountPaise)
        val sign = if (isNegative) "-" else ""
        val rupees = absPaise / 100L
        return if (spec.indianGrouping) {
            when {
                rupees >= 10_000_000L -> "$sign${spec.symbol}${formatScaled(absPaise, 1_000_000_000L)}Cr"
                rupees >= 100_000L -> "$sign${spec.symbol}${formatScaled(absPaise, 10_000_000L)}L"
                rupees >= 1_000L -> "$sign${spec.symbol}${formatScaled(absPaise, 100_000L)}k"
                else -> "$sign${spec.symbol}$rupees"
            }
        } else {
            when {
                rupees >= 1_000_000L -> "$sign${spec.symbol}${formatScaled(absPaise, 100_000_000L)}M"
                rupees >= 1_000L -> "$sign${spec.symbol}${formatScaled(absPaise, 100_000L)}k"
                else -> "$sign${spec.symbol}$rupees"
            }
        }
    }

    private fun formatScaled(absPaise: Long, divisor: Long): String {
        val integer = absPaise / divisor
        val tenth = ((absPaise % divisor) * 10L) / divisor
        return if (tenth == 0L) "$integer" else "$integer.$tenth"
    }

    fun formatIndianGrouping(number: Long): String {
        val raw = number.toString()
        if (raw.length <= 3) return raw
        val lastThree = raw.takeLast(3)
        val remaining = raw.dropLast(3)
        val groupedRemaining = remaining.reversed().chunked(2).joinToString(",").reversed()
        return "$groupedRemaining,$lastThree"
    }

    fun formatStandardGrouping(number: Long): String {
        val raw = number.toString()
        if (raw.length <= 3) return raw
        return raw.reversed().chunked(3).joinToString(",").reversed()
    }

    /**
     * Strictly parses a user-entered decimal string (e.g. "1250.50") into integer paise (125050L)
     * without using floating-point math. Returns null if invalid or overflowing.
     */
    fun parseToPaise(input: String): Long? {
        val cleaned = input.trim()
            .replace(",", "")
            .replace("₹", "")
            .replace("$", "")
            .replace("€", "")
            .replace("£", "")
            .trim()
        if (cleaned.isEmpty()) return null
        val regex = Regex("^(\\d{1,12})(?:\\.(\\d{0,2}))?$")
        val match = regex.matchEntire(cleaned) ?: return null
        val wholeStr = match.groupValues[1]
        val fracStr = match.groupValues[2].padEnd(2, '0')
        return try {
            val whole = wholeStr.toLong()
            val frac = fracStr.toLong()
            Math.addExact(Math.multiplyExact(whole, 100L), frac)
        } catch (_: ArithmeticException) {
            null
        }
    }

    fun paiseToEditableString(amountPaise: Long): String {
        val absValue = abs(amountPaise)
        val whole = absValue / 100L
        val frac = absValue % 100L
        return if (frac == 0L) {
            whole.toString()
        } else {
            "$whole.${frac.toString().padStart(2, '0')}"
        }
    }
}
