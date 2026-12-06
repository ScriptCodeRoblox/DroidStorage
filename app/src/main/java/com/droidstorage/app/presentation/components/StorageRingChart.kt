package com.droidstorage.app.presentation.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.droidstorage.app.domain.model.CategoryBreakdown
import com.droidstorage.app.domain.model.StorageOverview
import com.droidstorage.app.presentation.theme.DroidColors
import com.droidstorage.app.presentation.theme.accentColor
import com.droidstorage.app.util.ByteFormatter

/**
 * Animated radial segmented gauge visualizing physical storage occupancy.
 * Distinct arcs display indexed categories plus an honest "System / Unindexed" segment.
 */
@Composable
fun StorageRingChart(
    overview: StorageOverview,
    categories: List<CategoryBreakdown>,
    useBinaryUnits: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 196.dp
) {
    var targetReveal by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(overview.usedBytes, overview.indexedBytes, categories) {
        targetReveal = 1f
    }
    val reveal by animateFloatAsState(
        targetValue = targetReveal,
        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
        label = "storageRingReveal"
    )

    val usedPctLabel = ByteFormatter.formatPercentage(overview.usedBytes, overview.totalBytes)
    val usedFormatted = ByteFormatter.format(overview.usedBytes, binary = useBinaryUnits)
    val totalFormatted = ByteFormatter.format(overview.totalBytes, binary = useBinaryUnits)

    val segments = remember(overview, categories) {
        buildList {
            if (overview.totalBytes <= 0L) return@buildList
            val total = overview.totalBytes.toFloat()
            val nonEmpty = categories.filter { it.totalBytes > 0L }
                .sortedByDescending { it.totalBytes }
            for (cat in nonEmpty) {
                add(RingSegment(cat.totalBytes / total, cat.category.accentColor()))
            }
            val unindexed = overview.unindexedOrSystemBytes
            if (unindexed > 0L) {
                add(RingSegment(unindexed / total, DroidColors.CategorySystem))
            }
        }
    }

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val strokePx = 15.dp.toPx()
            val glowStrokePx = 22.dp.toPx()
            val inset = glowStrokePx / 2f + 2.dp.toPx()
            val arcSize = Size(this.size.width - inset * 2f, this.size.height - inset * 2f)
            val topLeft = Offset(inset, inset)

            // Faint inner telemetry ring
            val innerInset = inset + strokePx * 0.92f
            drawArc(
                color = DroidColors.CyanPrimary.copy(alpha = 0.14f),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(innerInset, innerInset),
                size = Size(this.size.width - innerInset * 2f, this.size.height - innerInset * 2f),
                style = Stroke(width = 1.dp.toPx())
            )

            // 270-degree cockpit-style gauge track
            val startOffset = 135f
            val maxSweep = 270f
            drawArc(
                color = DroidColors.TrackFree,
                startAngle = startOffset,
                sweepAngle = maxSweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )

            if (segments.isEmpty() && overview.usedRatio > 0f) {
                val sweep = (overview.usedRatio * maxSweep * reveal).coerceIn(0f, maxSweep)
                drawArc(
                    color = DroidColors.CyanPrimary.copy(alpha = 0.16f),
                    startAngle = startOffset,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = glowStrokePx, cap = StrokeCap.Round)
                )
                drawArc(
                    color = DroidColors.CyanPrimary,
                    startAngle = startOffset,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            } else {
                var currentAngle = startOffset
                val gapDegrees = if (segments.size > 1) 1.8f else 0f
                for (segment in segments) {
                    val rawSweep = (segment.fraction * maxSweep * reveal)
                    if (rawSweep <= 0.4f) continue
                    val drawSweep = (rawSweep - gapDegrees).coerceAtLeast(1.2f)
                        .coerceAtMost(startOffset + maxSweep - currentAngle)
                    if (drawSweep <= 0f) break

                    // Subtle outer halo for active category segments
                    if (segment.color != DroidColors.CategorySystem) {
                        drawArc(
                            color = segment.color.copy(alpha = 0.18f),
                            startAngle = currentAngle,
                            sweepAngle = drawSweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = glowStrokePx, cap = StrokeCap.Butt)
                        )
                    }
                    drawArc(
                        color = segment.color,
                        startAngle = currentAngle,
                        sweepAngle = drawSweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Butt)
                    )
                    currentAngle += rawSweep
                }
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "USED",
                style = MaterialTheme.typography.labelSmall,
                color = DroidColors.CyanPrimary
            )
            Text(
                text = if (overview.totalBytes > 0L) usedPctLabel else "--",
                style = MaterialTheme.typography.displaySmall.copy(
                    fontWeight = FontWeight.Bold
                ),
                color = DroidColors.TextPrimary
            )
            Text(
                text = if (overview.totalBytes > 0L) "$usedFormatted / $totalFormatted" else "Reading...",
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFeatureSettings = "tnum"
                ),
                color = DroidColors.TextSecondary
            )
        }
    }
}

private data class RingSegment(
    val fraction: Float,
    val color: Color
)
