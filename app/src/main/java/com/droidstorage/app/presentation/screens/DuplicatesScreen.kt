package com.droidstorage.app.presentation.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.droidstorage.app.domain.model.AppSettings
import com.droidstorage.app.domain.model.DuplicateGroup
import com.droidstorage.app.domain.model.ScanSnapshot
import com.droidstorage.app.domain.model.ScanState
import com.droidstorage.app.domain.model.ScannedFile
import com.droidstorage.app.domain.model.SmartSelectStrategy
import com.droidstorage.app.domain.model.StorageCategory
import com.droidstorage.app.presentation.DuplicatesUiState
import com.droidstorage.app.presentation.components.CategoryIconBadge
import com.droidstorage.app.presentation.components.EmptyStateCard
import com.droidstorage.app.presentation.components.FileRowItem
import com.droidstorage.app.presentation.components.FuturisticCard
import com.droidstorage.app.presentation.components.MetricBadge
import com.droidstorage.app.presentation.components.ScanProgressBanner
import com.droidstorage.app.presentation.components.StatusPill
import com.droidstorage.app.presentation.theme.DroidColors
import com.droidstorage.app.presentation.theme.accentColor
import com.droidstorage.app.util.ByteFormatter
import com.droidstorage.app.util.PathUtils

@Composable
fun DuplicatesScreen(
    scanState: ScanState,
    snapshot: ScanSnapshot?,
    uiState: DuplicatesUiState,
    settings: AppSettings,
    onStartScan: () -> Unit,
    onCancelScan: () -> Unit,
    onSearchChange: (String) -> Unit,
    onCategoryChange: (StorageCategory?) -> Unit,
    onToggleGroupExpanded: (String) -> Unit,
    onToggleFileSelected: (String) -> Unit,
    onSmartSelect: (SmartSelectStrategy) -> Unit,
    onClearSelection: () -> Unit,
    onOpenFile: (ScannedFile) -> Unit,
    onRequestDeleteSelected: () -> Unit,
    modifier: Modifier = Modifier
) {
    val useBinary = settings.useBinaryUnits
    val summary = snapshot?.duplicates
    val allGroups = summary?.groups.orEmpty()

    val filteredGroups = remember(allGroups, uiState.searchQuery, uiState.selectedCategory) {
        val query = uiState.searchQuery.trim().lowercase()
        allGroups.filter { group ->
            val catOk = uiState.selectedCategory == null || group.primaryCategory == uiState.selectedCategory
            val queryOk = query.isEmpty() ||
                group.sha256.lowercase().contains(query) ||
                group.files.any {
                    it.name.lowercase().contains(query) ||
                        it.displayPath.lowercase().contains(query)
                }
            catOk && queryOk
        }
    }

    val selectedBytes = remember(allGroups, uiState.selectedUris) {
        if (uiState.selectedUris.isEmpty()) 0L
        else allGroups.flatMap { it.files }
            .distinctBy { it.uri }
            .filter { it.uri in uiState.selectedUris }
            .sumOf { it.sizeBytes }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(DroidColors.ObsidianBg)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "DUPLICATES",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = DroidColors.TextPrimary
                )
                StatusPill(text = "SHA-256", color = DroidColors.CyanPrimary)
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Exact byte-for-byte matches verified via local cryptographic hashing",
                style = MaterialTheme.typography.bodySmall,
                color = DroidColors.TextSecondary
            )
        }

        // Sticky delete bar when duplicates are selected
        AnimatedVisibility(visible = uiState.selectedUris.isNotEmpty()) {
            val allSelectedWarning = allGroups.any { group ->
                group.files.isNotEmpty() && group.files.all { it.uri in uiState.selectedUris }
            }
            Surface(
                color = if (allSelectedWarning) DroidColors.DangerContainer else DroidColors.CyanContainer,
                border = BorderStroke(
                    1.dp,
                    if (allSelectedWarning) DroidColors.CoralDanger else DroidColors.CyanPrimary.copy(alpha = 0.6f)
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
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
                            text = "${uiState.selectedUris.size} file${if (uiState.selectedUris.size == 1) "" else "s"} marked · ${
                                ByteFormatter.format(selectedBytes, useBinary)
                            }",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = DroidColors.TextPrimary
                        )
                        Text(
                            text = if (allSelectedWarning) {
                                "Warning: all copies selected in at least one group!"
                            } else {
                                "At least 1 copy preserved per group"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (allSelectedWarning) DroidColors.CoralDanger else DroidColors.NeonMint
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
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

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (scanState is ScanState.Scanning) {
                item(key = "dup_progress") {
                    ScanProgressBanner(progress = scanState.progress, onCancel = onCancelScan)
                }
            }

            if (summary != null) {
                item(key = "dup_summary") {
                    FuturisticCard(
                        highlighted = allGroups.isNotEmpty(),
                        accentColor = if (allGroups.isNotEmpty()) DroidColors.AmberGlow else DroidColors.NeonMint,
                        contentPadding = PaddingValues(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MetricBadge(
                                label = "Groups",
                                value = "${allGroups.size}",
                                accentColor = DroidColors.ElectricBlue,
                                modifier = Modifier.weight(1f)
                            )
                            MetricBadge(
                                label = "Redundant",
                                value = "${summary.totalDuplicateFiles}",
                                accentColor = DroidColors.AmberGlow,
                                modifier = Modifier.weight(1f)
                            )
                            MetricBadge(
                                label = "Reclaimable",
                                value = ByteFormatter.format(summary.totalWastedBytes, useBinary),
                                accentColor = DroidColors.CyanPrimary,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Evaluated ${summary.candidatesEvaluated} size-matched candidates · ${summary.filesHashedPartial} partial & ${summary.filesHashedFull} full SHA-256 digests · min size ${
                                ByteFormatter.format(settings.minDuplicateSizeBytes, useBinary)
                            }",
                            style = MaterialTheme.typography.labelSmall,
                            color = DroidColors.TextMuted
                        )
                    }
                }
            }

            if (allGroups.isNotEmpty()) {
                item(key = "dup_controls") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = uiState.searchQuery,
                            onValueChange = onSearchChange,
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = {
                                Text(
                                    "Filter by name, path, or SHA-256 digest...",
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
                                if (uiState.searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { onSearchChange("") }) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Clear",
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

                        // Smart Select helper row (selection only — never auto-deletes)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = DroidColors.CyanPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Quick Select:",
                                style = MaterialTheme.typography.labelSmall,
                                color = DroidColors.TextSecondary
                            )
                            SmartSelectStrategy.entries.forEach { strategy ->
                                OutlinedButton(
                                    onClick = { onSmartSelect(strategy) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                                    border = BorderStroke(1.dp, DroidColors.CyanPrimary.copy(alpha = 0.4f)),
                                    modifier = Modifier.height(30.dp)
                                ) {
                                    Text(
                                        text = strategy.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = DroidColors.CyanSoft
                                    )
                                }
                            }
                        }

                        // Category filter pills
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = uiState.selectedCategory == null,
                                onClick = { onCategoryChange(null) },
                                label = { Text("All (${allGroups.size})", style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = DroidColors.ElectricBlueContainer,
                                    selectedLabelColor = DroidColors.ElectricBlueSoft,
                                    containerColor = DroidColors.SurfaceCard,
                                    labelColor = DroidColors.TextSecondary
                                )
                            )
                            StorageCategory.entries.forEach { cat ->
                                val count = allGroups.count { it.primaryCategory == cat }
                                if (count > 0) {
                                    val selected = uiState.selectedCategory == cat
                                    val accent = cat.accentColor()
                                    FilterChip(
                                        selected = selected,
                                        onClick = { onCategoryChange(if (selected) null else cat) },
                                        label = {
                                            Text("${cat.shortName} ($count)", style = MaterialTheme.typography.labelSmall)
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = accent.copy(alpha = 0.18f),
                                            selectedLabelColor = accent,
                                            containerColor = DroidColors.SurfaceCard,
                                            labelColor = DroidColors.TextSecondary
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (snapshot == null) {
                item(key = "dup_unscanned") {
                    EmptyStateCard(
                        icon = Icons.Rounded.ContentCopy,
                        title = "Find Exact Duplicate Files",
                        description = "DroidStorage groups candidates by exact size, skips unique files with zero disk reads, and verifies matches using streaming SHA-256.",
                        primaryActionLabel = "Start Scan",
                        onPrimaryAction = onStartScan
                    )
                }
            } else if (allGroups.isEmpty()) {
                item(key = "dup_none") {
                    EmptyStateCard(
                        icon = Icons.Rounded.CheckCircleOutline,
                        title = "Zero Duplicates Detected",
                        description = "No identical files above ${
                            ByteFormatter.format(settings.minDuplicateSizeBytes, useBinary)
                        } were found across your accessible storage. You can adjust the minimum size threshold in Settings.",
                        accentColor = DroidColors.NeonMint
                    )
                }
            } else if (filteredGroups.isEmpty()) {
                item(key = "dup_filter_empty") {
                    EmptyStateCard(
                        icon = Icons.Rounded.Search,
                        title = "No Groups Match Filter",
                        description = "Clear the search query or category filter to view all ${allGroups.size} verified duplicate groups.",
                        primaryActionLabel = "Reset Filters",
                        onPrimaryAction = {
                            onSearchChange("")
                            onCategoryChange(null)
                        }
                    )
                }
            } else {
                items(filteredGroups, key = { it.sha256 }) { group ->
                    val isExpanded = group.sha256 in uiState.expandedGroupHashes ||
                        filteredGroups.size <= 3
                    DuplicateGroupCard(
                        group = group,
                        isExpanded = isExpanded,
                        selectedUris = uiState.selectedUris,
                        useBinaryUnits = useBinary,
                        onToggleExpand = { onToggleGroupExpanded(group.sha256) },
                        onToggleFile = onToggleFileSelected,
                        onOpenFile = onOpenFile
                    )
                }
            }
        }
    }
}

@Composable
private fun DuplicateGroupCard(
    group: DuplicateGroup,
    isExpanded: Boolean,
    selectedUris: Set<String>,
    useBinaryUnits: Boolean,
    onToggleExpand: () -> Unit,
    onToggleFile: (String) -> Unit,
    onOpenFile: (ScannedFile) -> Unit
) {
    val accent = group.primaryCategory.accentColor()
    val sampleName = group.files.firstOrNull()?.name ?: "Duplicate Group"
    val selectedInGroup = group.files.count { it.uri in selectedUris }
    val allSelected = selectedInGroup == group.files.size && group.files.isNotEmpty()

    FuturisticCard(
        accentColor = if (allSelected) DroidColors.CoralDanger else accent,
        highlighted = selectedInGroup > 0,
        contentPadding = PaddingValues(13.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggleExpand),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CategoryIconBadge(
                category = group.primaryCategory,
                tint = accent,
                size = 40.dp
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = sampleName,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = DroidColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(3.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StatusPill(
                        text = "${group.files.size} copies",
                        color = DroidColors.AmberGlow
                    )
                    Text(
                        text = "${ByteFormatter.format(group.fileSizeBytes, useBinaryUnits)} each",
                        style = MaterialTheme.typography.labelSmall,
                        color = DroidColors.TextSecondary
                    )
                }
                Spacer(modifier = Modifier.height(3.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Fingerprint,
                        contentDescription = null,
                        tint = DroidColors.CyanDim,
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "SHA-256: ${PathUtils.shortHash(group.sha256, 16)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = DroidColors.TextMuted
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "-${ByteFormatter.format(group.reclaimableBytes, useBinaryUnits)}",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = DroidColors.CyanPrimary
                )
                if (selectedInGroup > 0) {
                    Text(
                        text = "$selectedInGroup marked",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (allSelected) DroidColors.CoralDanger else DroidColors.AmberGlow
                    )
                }
                Icon(
                    imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (isExpanded) "Collapse group" else "Expand group",
                    tint = DroidColors.TextSecondary
                )
            }
        }

        AnimatedVisibility(visible = isExpanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                HorizontalDivider(color = DroidColors.BorderSubtle)
                Spacer(modifier = Modifier.height(2.dp))
                group.files.forEach { file ->
                    val isSelected = file.uri in selectedUris
                    FileRowItem(
                        file = file,
                        isSelected = isSelected,
                        useBinaryUnits = useBinaryUnits,
                        onToggleSelect = { onToggleFile(file.uri) },
                        onOpen = { onOpenFile(file) },
                        badgeOverride = if (isSelected) "DELETE" else "KEEP"
                    )
                }
                if (allSelected) {
                    Text(
                        text = "Caution: Every copy in this group is checked. Uncheck one if you want to keep the file.",
                        style = MaterialTheme.typography.labelSmall,
                        color = DroidColors.CoralDanger,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
            }
        }
    }
}
