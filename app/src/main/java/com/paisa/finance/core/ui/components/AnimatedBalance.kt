package com.paisa.finance.core.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import com.paisa.finance.core.common.CurrencyFormatter
import com.paisa.finance.core.ui.theme.PaisaTheme
import kotlin.math.roundToLong

/**
 * Smoothly animates displayed balance changes using integer paise math.
 * Respects hide-balance privacy mode.
 */
@Composable
fun AnimatedBalance(
    amountPaise: Long,
    currencyCode: String = "INR",
    masked: Boolean = false,
    showDecimals: Boolean = true,
    includeSign: Boolean = false,
    style: TextStyle = MaterialTheme.typography.displayMedium,
    color: Color? = null,
    modifier: Modifier = Modifier
) {
    val colors = PaisaTheme.colors
    val animatedProgress = remember { Animatable(0f) }
    val previousPaise = remember { mutableLongHolder(amountPaise) }

    LaunchedEffect(amountPaise) {
        animatedProgress.snapTo(0f)
        animatedProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing)
        )
        previousPaise.value = amountPaise
    }

    val start = previousPaise.value
    val delta = amountPaise - start
    // Integer interpolation via double strictly for display animation frames, never stored or summed
    val displayPaise = if (animatedProgress.value >= 0.999f) {
        amountPaise
    } else {
        start + (delta * animatedProgress.value).roundToLong()
    }

    Text(
        text = CurrencyFormatter.format(
            amountPaise = displayPaise,
            currencyCode = currencyCode,
            showDecimals = showDecimals,
            includeSign = includeSign,
            masked = masked
        ),
        style = style,
        color = color ?: colors.textPrimary,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

private class LongHolder(var value: Long)
private fun mutableLongHolder(initial: Long) = LongHolder(initial)
