package com.paisa.finance.core.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

data class WindowSizeInfo(
    val widthDp: Dp,
    val heightDp: Dp,
    val isNarrowPhone: Boolean,
    val isTabletOrExpanded: Boolean,
    val isLandscape: Boolean,
    val horizontalPadding: Dp
)

/**
 * Provides responsive breakpoints cleanly without extra window-size-class dependencies.
 * Keeps layouts crisp on 320dp compact phones, standard phones, landscape, and tablets/foldables.
 */
@Composable
fun ResponsiveBox(
    modifier: Modifier = Modifier,
    maxContentWidth: Dp = 840.dp,
    contentAlignment: Alignment = Alignment.TopCenter,
    content: @Composable BoxScope.(WindowSizeInfo) -> Unit
) {
    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = contentAlignment
    ) {
        val isNarrow = maxWidth < 360.dp
        val isTablet = maxWidth >= 600.dp
        val isLandscape = maxWidth > maxHeight
        val hPad = when {
            isNarrow -> 12.dp
            isTablet -> 28.dp
            else -> 16.dp
        }
        val info = WindowSizeInfo(
            widthDp = maxWidth,
            heightDp = maxHeight,
            isNarrowPhone = isNarrow,
            isTabletOrExpanded = isTablet,
            isLandscape = isLandscape,
            horizontalPadding = hPad
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = maxContentWidth)
        ) {
            content(info)
        }
    }
}
