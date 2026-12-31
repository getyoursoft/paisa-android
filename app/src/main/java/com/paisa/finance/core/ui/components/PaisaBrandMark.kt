package com.paisa.finance.core.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.paisa.finance.core.ui.theme.EmeraldBright
import com.paisa.finance.core.ui.theme.EmeraldSoft
import com.paisa.finance.core.ui.theme.ForestPrimary
import kotlin.math.cos
import kotlin.math.sin

/**
 * Custom vector emblem for PAISA (geometric hexagonal vault + stylized rupee arc).
 */
@Composable
fun PaisaBrandMark(
    modifier: Modifier = Modifier,
    size: Dp = 64.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f
        val cy = h / 2f
        val r = minOf(w, h) * 0.44f

        val hexPath = Path().apply {
            for (i in 0..5) {
                val angle = Math.toRadians((60 * i - 90).toDouble())
                val x = cx + r * cos(angle).toFloat()
                val y = cy + r * sin(angle).toFloat()
                if (i == 0) moveTo(x, y) else lineTo(x, y)
            }
            close()
        }

        drawPath(
            path = hexPath,
            brush = Brush.linearGradient(
                listOf(ForestPrimary.copy(alpha = 0.72f), EmeraldBright.copy(alpha = 0.25f))
            )
        )
        drawPath(
            path = hexPath,
            brush = Brush.linearGradient(listOf(EmeraldSoft, EmeraldBright)),
            style = Stroke(width = w * 0.045f, join = StrokeJoin.Round)
        )

        val rupee = Path().apply {
            moveTo(cx - r * 0.36f, cy - r * 0.34f)
            lineTo(cx + r * 0.36f, cy - r * 0.34f)
            moveTo(cx - r * 0.36f, cy - r * 0.12f)
            lineTo(cx + r * 0.36f, cy - r * 0.12f)
            moveTo(cx - r * 0.05f, cy - r * 0.34f)
            cubicTo(
                cx + r * 0.32f, cy - r * 0.34f,
                cx + r * 0.32f, cy + r * 0.12f,
                cx - r * 0.10f, cy + r * 0.12f
            )
            lineTo(cx - r * 0.32f, cy + r * 0.12f)
            lineTo(cx + r * 0.26f, cy + r * 0.48f)
        }

        drawPath(
            path = rupee,
            color = Color(0xFFECFFF7),
            style = Stroke(width = w * 0.062f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

/**
 * Animated luminous orb identity for ANSH — Powered by Groq.
 */
@Composable
fun AnshIdentityOrb(
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    isActive: Boolean = false
) {
    val transition = rememberInfiniteTransition(label = "anshOrb")
    val pulse by transition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (isActive) 850 else 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "anshPulse"
    )
    Canvas(modifier = modifier.size(size)) {
        val c = Offset(this.size.width / 2f, this.size.height / 2f)
        val r = this.size.minDimension * 0.46f
        drawCircle(
            brush = Brush.radialGradient(
                listOf(EmeraldBright.copy(alpha = if (isActive) 0.55f else 0.30f), Color.Transparent),
                center = c,
                radius = r * pulse * 1.1f
            ),
            radius = r * pulse * 1.1f,
            center = c
        )
        drawCircle(
            brush = Brush.linearGradient(listOf(Color(0xFF0E6E4B), EmeraldBright, Color(0xFF60E8BD))),
            radius = r * 0.72f,
            center = c
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.35f),
            radius = r * 0.72f,
            center = c,
            style = Stroke(width = 1.4.dp.toPx())
        )
        // Minimal 4-point spark
        val s = r * 0.34f
        val spark = Path().apply {
            moveTo(c.x, c.y - s)
            quadraticTo(c.x, c.y, c.x + s, c.y)
            quadraticTo(c.x, c.y, c.x, c.y + s)
            quadraticTo(c.x, c.y, c.x - s, c.y)
            quadraticTo(c.x, c.y, c.x, c.y - s)
            close()
        }
        drawPath(spark, color = Color.White)
    }
}
