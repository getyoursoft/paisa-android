package com.paisa.finance.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.paisa.finance.core.common.CurrencyFormatter
import com.paisa.finance.core.ui.theme.PaisaTheme

/**
 * Custom fast numeric keypad enforcing at most 2 decimal places (paise precision).
 */
@Composable
fun NumericKeypad(
    amountText: String,
    onAmountTextChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    showQuickChips: Boolean = true
) {
    val colors = PaisaTheme.colors
    val haptic = LocalHapticFeedback.current

    fun appendKey(key: String) {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        if (key == ".") {
            if (!amountText.contains(".")) {
                onAmountTextChange(if (amountText.isEmpty()) "0." else "$amountText.")
            }
            return
        }
        val parts = amountText.split(".")
        if (parts.size == 2 && parts[1].length >= 2) return
        if (amountText == "0") {
            onAmountTextChange(key)
            return
        }
        if (parts[0].length >= 10 && parts.size == 1) return
        onAmountTextChange(amountText + key)
    }

    fun backspace() {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        if (amountText.isNotEmpty()) {
            onAmountTextChange(amountText.dropLast(1))
        }
    }

    fun addQuick(rupees: Long) {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        val currentPaise = CurrencyFormatter.parseToPaise(amountText) ?: 0L
        val next = currentPaise + rupees * 100L
        onAmountTextChange(CurrencyFormatter.paiseToEditableString(next))
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (showQuickChips) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(50L, 100L, 200L, 500L, 1000L, 2000L).forEach { value ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.glassSurfaceSubtle)
                            .border(1.dp, colors.glassBorderTop.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                            .clickable { addQuick(value) }
                            .padding(horizontal = 14.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = "+₹$value",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.emeraldAccent
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
        }

        val rows = listOf(
            listOf("1", "2", "3"),
            listOf("4", "5", "6"),
            listOf("7", "8", "9"),
            listOf(".", "0", "DEL")
        )
        rows.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                row.forEach { key ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.glassSurface)
                            .border(1.dp, colors.glassBorderTop.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                            .clickable {
                                if (key == "DEL") backspace() else appendKey(key)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        if (key == "DEL") {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Backspace,
                                contentDescription = "Delete",
                                tint = colors.textPrimary
                            )
                        } else {
                            Text(
                                text = key,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.textPrimary
                            )
                        }
                    }
                }
            }
        }
    }
}
