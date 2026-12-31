package com.paisa.finance.core.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.paisa.finance.core.common.CurrencyFormatter
import com.paisa.finance.core.ui.theme.PaisaTheme

data class ChartSlice(
    val label: String,
    val valuePaise: Long,
    val color: Color
)

data class BarDatum(
    val label: String,
    val valuePaise: Long,
    val secondaryPaise: Long = 0L
)

/**
 * Interactive animated Donut Ring chart drawn directly on Compose Canvas.
 */
@Composable
fun FinancialDonutChart(
    slices: List<ChartSlice>,
    currencyCode: String,
    hideBalances: Boolean,
    centerTitle: String = "Total",
    chartSize: Dp = 172.dp,
    modifier: Modifier = Modifier
) {
    val colors = PaisaTheme.colors
    val progress = remember(slices) { Animatable(0f) }
    var selectedIndex by remember(slices) { mutableIntStateOf(-1) }
    val totalPaise = remember(slices) { slices.sumOf { it.valuePaise.coerceAtLeast(0L) } }

    LaunchedEffect(slices) {
        progress.snapTo(0f)
        progress.animateTo(1f, animationSpec = tween(680, easing = FastOutSlowInEasing))
    }

    if (slices.isEmpty() || totalPaise <= 0L) {
        Box(
            modifier = modifier.fillMaxWidth().padding(vertical = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "No spending data yet",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textTertiary
            )
        }
        return
    }

    val activeSlice = slices.getOrNull(selectedIndex)

    Column(modifier = modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(modifier = Modifier.size(chartSize), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.size(chartSize)) {
                val strokeBase = size.minDimension * 0.14f
                val inset = strokeBase
                val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
                var startAngle = -90f
                val totalSweep = 360f * progress.value
                var drawn = 0f

                slices.forEachIndexed { index, slice ->
                    val rawSweep = (slice.valuePaise.toFloat() / totalPaise.toFloat()) * 360f
                    val sweep = rawSweep.coerceAtMost((totalSweep - drawn).coerceAtLeast(0f))
                    if (sweep > 0.5f) {
                        val isSelected = index == selectedIndex
                        drawArc(
                            color = slice.color,
                            startAngle = startAngle,
                            sweepAngle = (sweep - 2.2f).coerceAtLeast(0.5f),
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = arcSize,
                            style = Stroke(
                                width = if (isSelected) strokeBase * 1.28f else strokeBase,
                                cap = StrokeCap.Round
                            )
                        )
                    }
                    startAngle += rawSweep
                    drawn += rawSweep
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = activeSlice?.label ?: centerTitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = CurrencyFormatter.formatCompact(
                        activeSlice?.valuePaise ?: totalPaise,
                        currencyCode
                    ).let { if (hideBalances) "••••" else it },
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = colors.textPrimary
                )
                if (activeSlice != null) {
                    val pct = ((activeSlice.valuePaise * 100L) / totalPaise)
                    Text(
                        text = "$pct%",
                        style = MaterialTheme.typography.labelSmall,
                        color = activeSlice.color
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            slices.take(6).forEachIndexed { index, slice ->
                val pct = ((slice.valuePaise * 100L) / totalPaise)
                val selected = index == selectedIndex
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (selected) colors.glassSurfaceSubtle else Color.Transparent)
                        .clickable { selectedIndex = if (selected) -1 else index }
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(slice.color)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = slice.label,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "$pct%",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textTertiary,
                        modifier = Modifier.padding(end = 8.dp)
                    )
                    Text(
                        text = CurrencyFormatter.format(slice.valuePaise, currencyCode, showDecimals = false, masked = hideBalances),
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.textPrimary
                    )
                }
            }
        }
    }
}

/**
 * Animated single or grouped Income-vs-Expense bar chart drawn on Compose Canvas.
 */
@Composable
fun FinancialBarChart(
    data: List<BarDatum>,
    primaryColor: Color,
    secondaryColor: Color? = null,
    height: Dp = 170.dp,
    modifier: Modifier = Modifier
) {
    val colors = PaisaTheme.colors
    val progress = remember(data) { Animatable(0f) }

    LaunchedEffect(data) {
        progress.snapTo(0f)
        progress.animateTo(1f, animationSpec = tween(640, easing = FastOutSlowInEasing))
    }

    if (data.isEmpty()) {
        Box(
            modifier = modifier.fillMaxWidth().height(height),
            contentAlignment = Alignment.Center
        ) {
            Text("No data for selected period", style = MaterialTheme.typography.bodyMedium, color = colors.textTertiary)
        }
        return
    }

    val maxVal = remember(data) {
        data.maxOf { maxOf(it.valuePaise, it.secondaryPaise) }.coerceAtLeast(1L)
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
        ) {
            val count = data.size
            val slotWidth = size.width / count
            val bottomY = size.height - 6.dp.toPx()
            val maxBarHeight = bottomY - 12.dp.toPx()

            // Subtle baseline & mid gridline
            drawLine(
                color = colors.textTertiary.copy(alpha = 0.22f),
                start = Offset(0f, bottomY),
                end = Offset(size.width, bottomY),
                strokeWidth = 1.dp.toPx()
            )
            drawLine(
                color = colors.textTertiary.copy(alpha = 0.12f),
                start = Offset(0f, bottomY - maxBarHeight * 0.5f),
                end = Offset(size.width, bottomY - maxBarHeight * 0.5f),
                strokeWidth = 1.dp.toPx()
            )

            data.forEachIndexed { idx, datum ->
                val centerX = idx * slotWidth + slotWidth / 2f
                val h1 = (datum.valuePaise.toFloat() / maxVal.toFloat()) * maxBarHeight * progress.value
                if (secondaryColor != null) {
                    val barW = (slotWidth * 0.28f).coerceIn(5.dp.toPx(), 18.dp.toPx())
                    val gap = 3.dp.toPx()
                    val h2 = (datum.secondaryPaise.toFloat() / maxVal.toFloat()) * maxBarHeight * progress.value
                    drawRoundRect(
                        color = primaryColor,
                        topLeft = Offset(centerX - barW - gap / 2f, bottomY - h1),
                        size = Size(barW, h1.coerceAtLeast(2.dp.toPx())),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                    )
                    drawRoundRect(
                        color = secondaryColor,
                        topLeft = Offset(centerX + gap / 2f, bottomY - h2),
                        size = Size(barW, h2.coerceAtLeast(2.dp.toPx())),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                    )
                } else {
                    val barW = (slotWidth * 0.54f).coerceIn(6.dp.toPx(), 28.dp.toPx())
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(primaryColor, primaryColor.copy(alpha = 0.45f)),
                            startY = bottomY - h1,
                            endY = bottomY
                        ),
                        topLeft = Offset(centerX - barW / 2f, bottomY - h1),
                        size = Size(barW, h1.coerceAtLeast(2.dp.toPx())),
                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            val step = if (data.size > 10) (data.size / 6).coerceAtLeast(1) else 1
            data.forEachIndexed { idx, datum ->
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    if (idx % step == 0 || idx == data.lastIndex) {
                        Text(
                            text = datum.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textTertiary,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

/**
 * Animated spending trend line chart with translucent emerald/coral area fill.
 */
@Composable
fun FinancialTrendChart(
    data: List<BarDatum>,
    lineColor: Color,
    height: Dp = 156.dp,
    modifier: Modifier = Modifier
) {
    val colors = PaisaTheme.colors
    val progress = remember(data) { Animatable(0f) }

    LaunchedEffect(data) {
        progress.snapTo(0f)
        progress.animateTo(1f, animationSpec = tween(700, easing = FastOutSlowInEasing))
    }

    if (data.size < 2) {
        Box(modifier = modifier.fillMaxWidth().height(height), contentAlignment = Alignment.Center) {
            Text("Add more records to see trend", style = MaterialTheme.typography.bodyMedium, color = colors.textTertiary)
        }
        return
    }

    val maxVal = remember(data) { data.maxOf { it.valuePaise }.coerceAtLeast(1L) }

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(modifier = Modifier.fillMaxWidth().height(height)) {
            val topPad = 14.dp.toPx()
            val bottomY = size.height - 8.dp.toPx()
            val chartH = bottomY - topPad
            val stepX = size.width / (data.size - 1).coerceAtLeast(1)

            val points = data.mapIndexed { idx, d ->
                val x = idx * stepX
                val y = bottomY - (d.valuePaise.toFloat() / maxVal.toFloat()) * chartH * progress.value
                Offset(x, y)
            }

            val linePath = Path().apply {
                moveTo(points.first().x, points.first().y)
                for (i in 1 until points.size) {
                    val prev = points[i - 1]
                    val curr = points[i]
                    val cx = (prev.x + curr.x) / 2f
                    cubicTo(cx, prev.y, cx, curr.y, curr.x, curr.y)
                }
            }

            val areaPath = Path().apply {
                addPath(linePath)
                lineTo(points.last().x, bottomY)
                lineTo(points.first().x, bottomY)
                close()
            }

            drawPath(
                path = areaPath,
                brush = Brush.verticalGradient(
                    colors = listOf(lineColor.copy(alpha = 0.30f), Color.Transparent),
                    startY = topPad,
                    endY = bottomY
                )
            )
            drawPath(
                path = linePath,
                color = lineColor,
                style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            points.forEach { pt ->
                drawCircle(color = colors.backgroundBase, radius = 4.2.dp.toPx(), center = pt)
                drawCircle(color = lineColor, radius = 2.6.dp.toPx(), center = pt)
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            val step = if (data.size > 8) (data.size / 5).coerceAtLeast(1) else 1
            data.forEachIndexed { idx, d ->
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    if (idx % step == 0 || idx == data.lastIndex) {
                        Text(d.label, style = MaterialTheme.typography.labelSmall, color = colors.textTertiary, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
fun GlassProgressBar(
    progress: Float,
    color: Color,
    height: Dp = 8.dp,
    modifier: Modifier = Modifier
) {
    val colors = PaisaTheme.colors
    val anim = remember { Animatable(0f) }
    val clamped = progress.coerceIn(0f, 1f)

    LaunchedEffect(clamped) {
        anim.animateTo(clamped, animationSpec = tween(520, easing = FastOutSlowInEasing))
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(CircleShape)
            .background(colors.glassSurfaceSubtle)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(anim.value)
                .height(height)
                .clip(CircleShape)
                .background(
                    Brush.horizontalGradient(listOf(color.copy(alpha = 0.78f), color))
                )
        )
    }
}
