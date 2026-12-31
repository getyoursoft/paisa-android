package com.paisa.finance.core.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.paisa.finance.core.ui.theme.PaisaTheme

/**
 * Luminous multi-orb Glassmorphism backdrop rendered efficiently in a single Canvas pass.
 * Provides rich frosted refraction depth behind translucent cards with zero heavy blur overhead.
 */
@Composable
fun PaisaBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = PaisaTheme.colors
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = if (colors.isDark) {
                        listOf(Color(0xFF060B09), colors.backgroundBase, Color(0xFF050A09))
                    } else {
                        listOf(Color(0xFFF3F9F5), colors.backgroundBase, Color(0xFFEEF6F4))
                    }
                )
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val r1 = size.maxDimension * 0.48f
            val c1 = Offset(size.width * 0.10f, size.height * 0.10f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        colors.emeraldAccent.copy(alpha = if (colors.isDark) 0.28f else 0.22f),
                        colors.backgroundGlowPrimary.copy(alpha = if (colors.isDark) 0.34f else 0.18f),
                        Color.Transparent
                    ),
                    center = c1,
                    radius = r1
                ),
                radius = r1,
                center = c1
            )

            val r2 = size.maxDimension * 0.42f
            val c2 = Offset(size.width * 0.94f, size.height * 0.38f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        colors.transfer.copy(alpha = if (colors.isDark) 0.20f else 0.16f),
                        colors.backgroundGlowSecondary.copy(alpha = if (colors.isDark) 0.32f else 0.16f),
                        Color.Transparent
                    ),
                    center = c2,
                    radius = r2
                ),
                radius = r2,
                center = c2
            )

            val r3 = size.maxDimension * 0.36f
            val c3 = Offset(size.width * 0.22f, size.height * 0.88f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        colors.emeraldAccent.copy(alpha = if (colors.isDark) 0.20f else 0.14f),
                        Color.Transparent
                    ),
                    center = c3,
                    radius = r3
                ),
                radius = r3,
                center = c3
            )

            drawOval(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (colors.isDark) 0.045f else 0.35f),
                        Color.Transparent
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(size.width, size.height * 0.35f)
                ),
                topLeft = Offset(-size.width * 0.2f, -size.height * 0.08f),
                size = Size(size.width * 1.15f, size.height * 0.34f)
            )
        }
        content()
    }
}

/**
 * Translucent Glassmorphism card with frosted diagonal sheen, specular inner rim highlight,
 * and smooth spring press response.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    containerColor: Color? = null,
    accentGlow: Color? = null,
    borderWidth: Dp = 1.1.dp,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = PaisaTheme.colors
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current
    val scale by animateFloatAsState(
        targetValue = if (onClick != null && pressed) 0.985f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 480f),
        label = "glassCardScale"
    )

    val fillBrush = remember(colors, containerColor, accentGlow) {
        val base = containerColor ?: colors.glassSurface
        if (accentGlow != null) {
            Brush.linearGradient(
                colors = listOf(
                    accentGlow.copy(alpha = if (colors.isDark) 0.24f else 0.16f),
                    Color.White.copy(alpha = if (colors.isDark) 0.06f else 0.45f),
                    base
                )
            )
        } else {
            Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = if (colors.isDark) 0.13f else 0.78f),
                    base,
                    base.copy(alpha = (base.alpha * 0.88f).coerceAtLeast(0.25f))
                )
            )
        }
    }

    val borderBrush = remember(colors, accentGlow) {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = if (colors.isDark) 0.34f else 0.98f),
                accentGlow?.copy(alpha = 0.42f) ?: colors.glassBorderBottom,
                Color.White.copy(alpha = if (colors.isDark) 0.09f else 0.45f)
            )
        )
    }

    Box(
        modifier = modifier
            .scale(scale)
            .clip(shape)
            .background(brush = fillBrush, shape = shape)
            .drawWithContent {
                drawContent()
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (colors.isDark) 0.14f else 0.50f),
                            Color.Transparent
                        ),
                        startY = 0f,
                        endY = size.height * 0.24f
                    ),
                    topLeft = Offset(1.dp.toPx(), 1.dp.toPx()),
                    size = Size(
                        (size.width - 2.dp.toPx()).coerceAtLeast(0f),
                        (size.height * 0.24f).coerceAtLeast(0f)
                    ),
                    cornerRadius = CornerRadius(22.dp.toPx(), 22.dp.toPx()),
                    style = Stroke(width = 0.75.dp.toPx())
                )
            }
            .border(BorderStroke(borderWidth, borderBrush), shape = shape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onClick()
                        }
                    )
                } else Modifier
            )
            .padding(contentPadding),
        content = content
    )
}
