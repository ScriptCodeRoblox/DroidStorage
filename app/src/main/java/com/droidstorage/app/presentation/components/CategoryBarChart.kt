package com.droidstorage.app.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.droidstorage.app.domain.model.CategoryBreakdown
import com.droidstorage.app.domain.model.StorageOverview
import com.droidstorage.app.presentation.theme.DroidColors
import com.droidstorage.app.presentation.theme.accentColor
import com.droidstorage.app.util.ByteFormatter

/**
 * Horizontal stacked usage bar contrasting indexed categories, system/unindexed bytes,
 * and free capacity.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CategoryBarChart(
    overview: StorageOverview,
    categories: List<CategoryBreakdown>,
    useBinaryUnits: Boolean,
    modifier: Modifier = Modifier
) {
    if (overview.totalBytes <= 0L) return

    val items = buildList {
        categories.filter { it.totalBytes > 0L }
            .sortedByDescending { it.totalBytes }
            .forEach {
                add(
                    BarLegendEntry(
                        label = it.category.shortName,
                        bytes = it.totalBytes,
                        color = it.category.accentColor()
                    )
                )
            }
        if (overview.unindexedOrSystemBytes > 0L) {
            add(
                BarLegendEntry(
                    label = "System / Apps / Other",
                    bytes = overview.unindexedOrSystemBytes,
                    color = DroidColors.CategorySystem
                )
            )
        }
        if (overview.availableBytes > 0L) {
            add(
                BarLegendEntry(
                    label = "Free",
                    bytes = overview.availableBytes,
                    color = DroidColors.TrackFree
                )
            )
        }
    }

    val total = overview.totalBytes.toFloat().coerceAtLeast(1f)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(DroidColors.TrackFree),
            horizontalArrangement = Arrangement.spacedBy(1.5.dp)
        ) {
            items.forEach { entry ->
                val weight = (entry.bytes / total).coerceAtLeast(0.008f)
                if (entry.bytes > 0L) {
                    Box(
                        modifier = Modifier
                            .weight(weight)
                            .fillMaxHeight()
                            .background(entry.color)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items.forEach { entry ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(
                                if (entry.color == DroidColors.TrackFree) {
                                    DroidColors.BorderSubtle
                                } else {
                                    entry.color
                                }
                            )
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "${entry.label} · ${ByteFormatter.format(entry.bytes, useBinaryUnits)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = DroidColors.TextSecondary
                    )
                }
            }
        }
    }
}

private data class BarLegendEntry(
    val label: String,
    val bytes: Long,
    val color: Color
)
