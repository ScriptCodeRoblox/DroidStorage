package com.droidstorage.app.presentation.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.droidstorage.app.domain.model.AppSettings
import com.droidstorage.app.domain.model.CleanupRecommendation
import com.droidstorage.app.domain.model.ScanSnapshot
import com.droidstorage.app.domain.model.ScanState
import com.droidstorage.app.domain.model.ScannedFile
import com.droidstorage.app.domain.model.SortDirection
import com.droidstorage.app.domain.model.SortOption
import com.droidstorage.app.domain.model.StorageCategory
import com.droidstorage.app.presentation.AnalyzerFilterState
import com.droidstorage.app.presentation.AnalyzerSubTab
import com.droidstorage.app.presentation.components.EmptyStateCard
import com.droidstorage.app.presentation.components.FileRowItem
import com.droidstorage.app.presentation.components.FuturisticCard
import com.droidstorage.app.presentation.components.ScanProgressBanner
import com.droidstorage.app.presentation.components.StatusPill
import com.droidstorage.app.presentation.theme.DroidColors
import com.droidstorage.app.presentation.theme.accentColor
import com.droidstorage.app.util.ByteFormatter

private val SIZE_PRESETS = listOf(
    0L to "All Sizes",
    1_000_000L to "1 MB+",
    10_000_000L to "10 MB+",
    25_000_000L to "25 MB+",
    50_000_000L to "50 MB+",
    100_000_000L to "100 MB+",
    500_000_000L to "500 MB+"
)

@Composable
fun AnalyzerScreen(
    scanState: ScanState,
    snapshot: ScanSnapshot?,
    filterState: AnalyzerFilterState,
    analyzedFiles: List<ScannedFile>,
    settings: AppSettings,
    onStartScan: () -> Unit,
    onCancelScan: () -> Unit,
    onSelectSubTab: (AnalyzerSubTab) -> Unit,
    onSearchChange: (String) -> Unit,
    onCategoryChange: (StorageCategory?) -> Unit,
    onMinSizeChange: (Long?) -> Unit,
    onSortChange: (SortOption) -> Unit,
    onToggleSelectFile: (String) -> Unit,
    onSelectAll: () -> Unit,
    onClearSelection: () -> Unit,
    onOpenFile: (ScannedFile) -> Unit,
    onRequestDeleteSingle: (ScannedFile) -> Unit,
    onRequestDeleteSelected: () -> Unit,
    onToggleRecommendation: (String) -> Unit,
    onRequestDeleteRecommendation: (CleanupRecommendation) -> Unit,
    modifier: Modifier = Modifier
) {
    val useBinary = settings.useBinaryUnits
    val effectiveMinBytes = filterState.minSizeOverrideBytes ?: settings.largeFileThresholdBytes
    var sortMenuExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(DroidColors.ObsidianBg)
    ) {
        // Header + segmented mode toggle
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Text(
                text = "ANALYZER",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                color = DroidColors.TextPrimary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Inspect large files and review conservative cleanup insights",
                style = MaterialTheme.typography.bodySmall,
                color = DroidColors.TextSecondary
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Futuristic segmented switcher
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(DroidColors.SurfaceCard)
                    .border(1.dp, DroidColors.BorderSubtle, RoundedCornerShape(12.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                AnalyzerSubTab.entries.forEach { tab ->
                    val active = filterState.subTab == tab
                    val badgeCount = if (tab == AnalyzerSubTab.SAFE_CLEANUP) {
                        snapshot?.recommendations?.size ?: 0
                    } else {
                        analyzedFiles.size
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(9.dp))
                            .background(
                                if (active) DroidColors.CyanContainer else DroidColors.SurfaceCard
                            )
                            .border(
                                width = if (active) 1.dp else 0.dp,
                                color = if (active) DroidColors.CyanPrimary.copy(alpha = 0.6f) else DroidColors.SurfaceCard,
                                shape = RoundedCornerShape(9.dp)
                            )
                            .clickable { onSelectSubTab(tab) }
                            .padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (active) DroidColors.CyanPrimary else DroidColors.TextSecondary
                            )
                            if (snapshot != null) {
                                Text(
                                    text = "$badgeCount",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (active) DroidColors.CyanSoft else DroidColors.TextMuted
                                )
                            }
                        }
                    }
                }
            }
        }

        // Batch selection floating bar
        AnimatedVisibility(
            visible = filterState.subTab == AnalyzerSubTab.LARGE_FILES &&
                filterState.selectedUris.isNotEmpty()
        ) {
            val selectedFiles = analyzedFiles.filter { it.uri in filterState.selectedUris }
            val selectedBytes = selectedFiles.sumOf { it.sizeBytes }
            Surface(
                color = DroidColors.CyanContainer,
                border = BorderStroke(1.dp, DroidColors.CyanPrimary.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${filterState.selectedUris.size} selected",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = DroidColors.TextPrimary
                        )
                        Text(
                            text = ByteFormatter.format(selectedBytes, useBinary),
                            style = MaterialTheme.typography.labelSmall,
                            color = DroidColors.CyanSoft
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextButton(onClick = onClearSelection) {
                            Text("Clear", color = DroidColors.TextSecondary)
                        }
                        Button(
                            onClick = onRequestDeleteSelected,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = DroidColors.CoralDanger,
                                contentColor = DroidColors.TextPrimary
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Delete", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }

        if (filterState.subTab == AnalyzerSubTab.LARGE_FILES) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (scanState is ScanState.Scanning) {
                    item(key = "analyzer_progress") {
                        ScanProgressBanner(progress = scanState.progress, onCancel = onCancelScan)
                    }
                }

                // Search & Filters
                item(key = "analyzer_controls") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = filterState.searchQuery,
                            onValueChange = onSearchChange,
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = {
                                Text(
                                    "Search by file name, path, or format...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = DroidColors.TextMuted
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = DroidColors.TextSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            trailingIcon = {
                                if (filterState.searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { onSearchChange("") }) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Clear search",
                                            tint = DroidColors.TextSecondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = DroidColors.SurfaceCard,
                                unfocusedContainerColor = DroidColors.SurfaceCard,
                                focusedBorderColor = DroidColors.CyanPrimary,
                                unfocusedBorderColor = DroidColors.BorderSubtle,
                                focusedTextColor = DroidColors.TextPrimary,
                                unfocusedTextColor = DroidColors.TextPrimary
                            )
                        )

                        // Minimum size chips
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            SIZE_PRESETS.forEach { (bytes, label) ->
                                val selected = effectiveMinBytes == bytes
                                FilterChip(
                                    selected = selected,
                                    onClick = { onMinSizeChange(bytes) },
                                    label = {
                                        Text(label, style = MaterialTheme.typography.labelSmall)
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = DroidColors.CyanContainer,
                                        selectedLabelColor = DroidColors.CyanPrimary,
                                        containerColor = DroidColors.SurfaceCard,
                                        labelColor = DroidColors.TextSecondary
                                    ),
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = selected,
                                        borderColor = DroidColors.BorderSubtle,
                                        selectedBorderColor = DroidColors.CyanPrimary.copy(alpha = 0.65f)
                                    )
                                )
                            }
                        }

                        // Category filter chips
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val allSelected = filterState.selectedCategory == null
                            FilterChip(
                                selected = allSelected,
                                onClick = { onCategoryChange(null) },
                                label = { Text("All Types", style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = DroidColors.ElectricBlueContainer,
                                    selectedLabelColor = DroidColors.ElectricBlueSoft,
                                    containerColor = DroidColors.SurfaceCard,
                                    labelColor = DroidColors.TextSecondary
                                )
                            )
                            StorageCategory.entries.forEach { cat ->
                                val selected = filterState.selectedCategory == cat
                                val accent = cat.accentColor()
                                FilterChip(
                                    selected = selected,
                                    onClick = { onCategoryChange(if (selected) null else cat) },
                                    label = { Text(cat.shortName, style = MaterialTheme.typography.labelSmall) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = accent.copy(alpha = 0.18f),
                                        selectedLabelColor = accent,
                                        containerColor = DroidColors.SurfaceCard,
                                        labelColor = DroidColors.TextSecondary
                                    ),
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = selected,
                                        borderColor = DroidColors.BorderSubtle,
                                        selectedBorderColor = accent.copy(alpha = 0.6f)
                                    )
                                )
                            }
                        }

                        // Summary + sort controls
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            val matchedTotal = analyzedFiles.sumOf { it.sizeBytes }
                            Text(
                                text = "${analyzedFiles.size} file${if (analyzedFiles.size == 1) "" else "s"} · ${
                                    ByteFormatter.format(matchedTotal, useBinary)
                                }",
                                style = MaterialTheme.typography.labelMedium,
                                color = DroidColors.TextSecondary
                            )

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (analyzedFiles.isNotEmpty()) {
                                    TextButton(
                                        onClick = {
                                            if (filterState.selectedUris.size == analyzedFiles.size) {
                                                onClearSelection()
                                            } else {
                                                onSelectAll()
                                            }
                                        },
                                        contentPadding = PaddingValues(horizontal = 8.dp)
                                    ) {
                                        Text(
                                            text = if (filterState.selectedUris.size == analyzedFiles.size) "Deselect" else "Select All",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = DroidColors.CyanSoft
                                        )
                                    }
                                }

                                Box {
                                    OutlinedButton(
                                        onClick = { sortMenuExpanded = true },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                        border = BorderStroke(1.dp, DroidColors.BorderSubtle),
                                        modifier = Modifier.height(32.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.FilterList,
                                            contentDescription = null,
                                            tint = DroidColors.CyanPrimary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = filterState.sortOption.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = DroidColors.TextPrimary
                                        )
                                        Spacer(modifier = Modifier.width(2.dp))
                                        Icon(
                                            imageVector = if (filterState.sortDirection == SortDirection.DESCENDING) {
                                                Icons.Rounded.ArrowDownward
                                            } else {
                                                Icons.Rounded.ArrowUpward
                                            },
                                            contentDescription = filterState.sortDirection.label,
                                            tint = DroidColors.CyanSoft,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }

                                    DropdownMenu(
                                        expanded = sortMenuExpanded,
                                        onDismissRequest = { sortMenuExpanded = false },
                                        containerColor = DroidColors.SurfaceElevated
                                    ) {
                                        SortOption.entries.forEach { option ->
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        text = option.label,
                                                        color = if (option == filterState.sortOption) {
                                                            DroidColors.CyanPrimary
                                                        } else {
                                                            DroidColors.TextPrimary
                                                        }
                                                    )
                                                },
                                                onClick = {
                                                    onSortChange(option)
                                                    sortMenuExpanded = false
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (snapshot == null) {
                    item(key = "analyzer_not_scanned") {
                        EmptyStateCard(
                            icon = Icons.Rounded.Storage,
                            title = "Ready to Analyze Storage",
                            description = "Start a scan to locate large videos, archives, documents, and downloads occupying shared storage.",
                            primaryActionLabel = "Scan Now",
                            onPrimaryAction = onStartScan
                        )
                    }
                } else if (analyzedFiles.isEmpty()) {
                    item(key = "analyzer_empty") {
                        EmptyStateCard(
                            icon = Icons.Rounded.CheckCircleOutline,
                            title = "No Matching Files",
                            description = if (effectiveMinBytes > 0L) {
                                "No accessible files match the current filter above ${
                                    ByteFormatter.format(effectiveMinBytes, useBinary)
                                }. Lower the threshold or clear filters to see more."
                            } else {
                                "No accessible files matched your query. Try clearing search or granting additional folders via SAF."
                            },
                            accentColor = DroidColors.NeonMint,
                            primaryActionLabel = if (effectiveMinBytes > 0L || filterState.selectedCategory != null || filterState.searchQuery.isNotEmpty()) {
                                "Show All Files"
                            } else {
                                null
                            },
                            onPrimaryAction = {
                                onMinSizeChange(0L)
                                onCategoryChange(null)
                                onSearchChange("")
                            }
                        )
                    }
                } else {
                    items(analyzedFiles, key = { it.uri }) { file ->
                        FileRowItem(
                            file = file,
                            isSelected = file.uri in filterState.selectedUris,
                            useBinaryUnits = useBinary,
                            onToggleSelect = { onToggleSelectFile(file.uri) },
                            onOpen = { onOpenFile(file) },
                            onDelete = { onRequestDeleteSingle(file) }
                        )
                    }
                }
            }
        } else {
            // Safe Cleanup Sub-Tab
            val recommendations = snapshot?.recommendations.orEmpty()
            val totalReclaimable = recommendations.sumOf { it.reclaimableBytes }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (scanState is ScanState.Scanning) {
                    item(key = "cleanup_progress") {
                        ScanProgressBanner(progress = scanState.progress, onCancel = onCancelScan)
                    }
                }

                item(key = "cleanup_safety_card") {
                    FuturisticCard(
                        accentColor = DroidColors.NeonMint,
                        highlighted = true,
                        contentPadding = PaddingValues(14.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = DroidColors.NeonMint,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Manual Safe Cleanup Only",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = DroidColors.TextPrimary
                                )
                                Text(
                                    text = if (snapshot != null && recommendations.isNotEmpty()) {
                                        "Found ${recommendations.size} reviewable categor${if (recommendations.size == 1) "y" else "ies"} totaling up to ${
                                            ByteFormatter.format(totalReclaimable, useBinary)
                                        }. Every deletion requires your explicit confirmation."
                                    } else {
                                        "DroidStorage never deletes files automatically and explains risks clearly before any destructive action."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = DroidColors.TextSecondary
                                )
                            }
                        }
                    }
                }

                if (snapshot == null) {
                    item(key = "cleanup_unscanned") {
                        EmptyStateCard(
                            icon = Icons.Rounded.AutoFixHigh,
                            title = "Scan to Discover Cleanup Opportunities",
                            description = "Safe Cleanup identifies verified duplicates, leftover APK installers, temporary downloads, empty files, logs, and oversized archives.",
                            primaryActionLabel = "Start Scan",
                            onPrimaryAction = onStartScan
                        )
                    }
                } else if (recommendations.isEmpty()) {
                    item(key = "cleanup_empty") {
                        EmptyStateCard(
                            icon = Icons.Rounded.CheckCircleOutline,
                            title = "Storage Looks Clean",
                            description = "No duplicate copies, temporary files, empty files, leftover APKs, or oversized clutter were found in your accessible storage.",
                            accentColor = DroidColors.NeonMint
                        )
                    }
                } else {
                    items(recommendations, key = { it.id }) { recommendation ->
                        CleanupRecommendationCard(
                            recommendation = recommendation,
                            expanded = filterState.expandedRecommendationId == recommendation.id,
                            useBinaryUnits = useBinary,
                            onToggleExpand = { onToggleRecommendation(recommendation.id) },
                            onOpenFile = onOpenFile,
                            onDeleteSingle = onRequestDeleteSingle,
                            onDeleteAll = { onRequestDeleteRecommendation(recommendation) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CleanupRecommendationCard(
    recommendation: CleanupRecommendation,
    expanded: Boolean,
    useBinaryUnits: Boolean,
    onToggleExpand: () -> Unit,
    onOpenFile: (ScannedFile) -> Unit,
    onDeleteSingle: (ScannedFile) -> Unit,
    onDeleteAll: () -> Unit
) {
    val riskColor = recommendation.riskLevel.accentColor()

    FuturisticCard(
        accentColor = riskColor,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggleExpand),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatusPill(text = recommendation.riskLevel.label, color = riskColor)
                    Text(
                        text = "${recommendation.fileCount} file${if (recommendation.fileCount == 1) "" else "s"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = DroidColors.TextSecondary
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = recommendation.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = DroidColors.TextPrimary
                )
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = ByteFormatter.format(recommendation.reclaimableBytes, useBinaryUnits),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = DroidColors.CyanPrimary
                )
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Collapse" else "Expand",
                    tint = DroidColors.TextSecondary
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = recommendation.description,
            style = MaterialTheme.typography.bodySmall,
            color = DroidColors.TextSecondary
        )

        Spacer(modifier = Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(riskColor.copy(alpha = 0.09f))
                .border(1.dp, riskColor.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
                .padding(horizontal = 10.dp, vertical = 7.dp)
        ) {
            Text(
                text = "Risk note: ${recommendation.riskNotice}",
                style = MaterialTheme.typography.labelSmall,
                color = DroidColors.TextPrimary
            )
        }

        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = onToggleExpand,
                modifier = Modifier.weight(1f),
                border = BorderStroke(1.dp, DroidColors.BorderSubtle),
                contentPadding = PaddingValues(vertical = 6.dp)
            ) {
                Text(
                    text = if (expanded) "Hide Files" else "Inspect Files (${recommendation.fileCount})",
                    style = MaterialTheme.typography.labelMedium,
                    color = DroidColors.TextPrimary
                )
            }
            Button(
                onClick = onDeleteAll,
                colors = ButtonDefaults.buttonColors(
                    containerColor = DroidColors.DangerContainer,
                    contentColor = DroidColors.CoralDanger
                ),
                border = BorderStroke(1.dp, DroidColors.CoralDanger.copy(alpha = 0.55f)),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("Review Delete", style = MaterialTheme.typography.labelMedium)
            }
        }

        AnimatedVisibility(visible = expanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                HorizontalDivider(color = DroidColors.BorderSubtle)
                Spacer(modifier = Modifier.height(2.dp))
                val preview = recommendation.files.take(25)
                preview.forEach { file ->
                    FileRowItem(
                        file = file,
                        isSelected = false,
                        useBinaryUnits = useBinaryUnits,
                        onToggleSelect = { onOpenFile(file) },
                        onOpen = { onOpenFile(file) },
                        onDelete = { onDeleteSingle(file) },
                        showCheckbox = false
                    )
                }
                if (recommendation.files.size > preview.size) {
                    Text(
                        text = "Showing first ${preview.size} of ${recommendation.files.size} items (ordered largest first).",
                        style = MaterialTheme.typography.labelSmall,
                        color = DroidColors.TextMuted,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
        }
    }
}
