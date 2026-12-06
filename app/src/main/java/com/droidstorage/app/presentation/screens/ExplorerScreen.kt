package com.droidstorage.app.presentation.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.droidstorage.app.domain.model.AppSettings
import com.droidstorage.app.domain.model.ExplorerEntry
import com.droidstorage.app.domain.model.ExplorerLocation
import com.droidstorage.app.domain.model.SafFolderInfo
import com.droidstorage.app.domain.model.ScanSnapshot
import com.droidstorage.app.domain.model.ScannedFile
import com.droidstorage.app.domain.model.SortDirection
import com.droidstorage.app.domain.model.SortOption
import com.droidstorage.app.domain.model.StorageCategory
import com.droidstorage.app.presentation.ExplorerUiState
import com.droidstorage.app.presentation.components.CategoryIconBadge
import com.droidstorage.app.presentation.components.EmptyStateCard
import com.droidstorage.app.presentation.components.FuturisticCard
import com.droidstorage.app.presentation.components.SectionHeader
import com.droidstorage.app.presentation.components.StatusPill
import com.droidstorage.app.presentation.theme.DroidColors
import com.droidstorage.app.presentation.theme.accentColor
import com.droidstorage.app.util.ByteFormatter
import com.droidstorage.app.util.DateTimeFormatter

@Composable
fun ExplorerScreen(
    uiState: ExplorerUiState,
    safFolders: List<SafFolderInfo>,
    snapshot: ScanSnapshot?,
    settings: AppSettings,
    onAttachSafFolder: () -> Unit,
    onRevokeSafFolder: (SafFolderInfo) -> Unit,
    onOpenSafRoot: (SafFolderInfo) -> Unit,
    onOpenMediaCategory: (StorageCategory) -> Unit,
    onOpenEntry: (ExplorerEntry) -> Unit,
    onNavigateBreadcrumb: (Int) -> Unit,
    onNavigateUp: () -> Boolean,
    onReload: () -> Unit,
    onSearchChange: (String) -> Unit,
    onSortChange: (SortOption) -> Unit,
    onToggleSelect: (String) -> Unit,
    onClearSelection: () -> Unit,
    onInspectEntry: (ExplorerEntry) -> Unit,
    onDismissInspect: () -> Unit,
    onComputeSha256: () -> Unit,
    onOpenFile: (ScannedFile) -> Unit,
    onRequestDeleteSingle: (ScannedFile) -> Unit,
    onRequestDeleteSelected: () -> Unit,
    modifier: Modifier = Modifier
) {
    val useBinary = settings.useBinaryUnits
    val inSubLocation = uiState.location != ExplorerLocation.Roots
    var sortMenuOpen by remember { mutableStateOf(false) }

    BackHandler(enabled = inSubLocation) {
        onNavigateUp()
    }

    val displayedEntries = remember(
        uiState.entries,
        uiState.searchQuery,
        uiState.sortOption,
        uiState.sortDirection,
        uiState.categoryFilter
    ) {
        val query = uiState.searchQuery.trim().lowercase()
        val filtered = uiState.entries.filter { entry ->
            val catOk = uiState.categoryFilter == null || entry.isDirectory || entry.category == uiState.categoryFilter
            val queryOk = query.isEmpty() ||
                entry.name.lowercase().contains(query) ||
                entry.formatLabel.lowercase().contains(query) ||
                entry.displayPath.lowercase().contains(query)
            catOk && queryOk
        }

        val itemComparator: Comparator<ExplorerEntry> = when (uiState.sortOption) {
            SortOption.NAME -> compareBy { it.name.lowercase() }
            SortOption.SIZE -> compareBy<ExplorerEntry> { it.sizeBytes }.thenBy { it.name.lowercase() }
            SortOption.DATE_MODIFIED -> compareBy<ExplorerEntry> { it.lastModifiedMillis }.thenBy { it.name.lowercase() }
            SortOption.TYPE -> compareBy<ExplorerEntry> { it.formatLabel.lowercase() }.thenBy { it.name.lowercase() }
        }
        val ordered = if (uiState.sortDirection == SortDirection.DESCENDING) {
            itemComparator.reversed()
        } else {
            itemComparator
        }
        // Keep folders grouped ahead of files for intuitive directory navigation
        filtered.sortedWith(
            compareByDescending<ExplorerEntry> { it.isDirectory }.then(ordered)
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(DroidColors.ObsidianBg)
    ) {
        // Header bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 12.dp, top = 14.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                if (inSubLocation) {
                    IconButton(
                        onClick = { onNavigateUp() },
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Navigate up",
                            tint = DroidColors.CyanPrimary
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Column {
                    val title = when (val loc = uiState.location) {
                        ExplorerLocation.Roots -> "EXPLORER"
                        is ExplorerLocation.SafDirectory ->
                            loc.breadcrumbs.lastOrNull()?.label ?: loc.rootInfo.displayName
                        is ExplorerLocation.MediaCategoryView -> loc.category.displayName
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = DroidColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = when (uiState.location) {
                            ExplorerLocation.Roots -> "Browse SAF folders & MediaStore collections"
                            is ExplorerLocation.SafDirectory -> "Storage Access Framework directory"
                            is ExplorerLocation.MediaCategoryView -> "Indexed MediaStore & SAF items"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = DroidColors.TextSecondary
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                if (uiState.location is ExplorerLocation.SafDirectory) {
                    IconButton(onClick = onReload) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Reload directory",
                            tint = DroidColors.TextSecondary
                        )
                    }
                }
                OutlinedButton(
                    onClick = onAttachSafFolder,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    border = BorderStroke(1.dp, DroidColors.CyanPrimary.copy(alpha = 0.55f)),
                    modifier = Modifier.height(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CreateNewFolder,
                        contentDescription = null,
                        tint = DroidColors.CyanPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Add Folder",
                        style = MaterialTheme.typography.labelSmall,
                        color = DroidColors.CyanPrimary
                    )
                }
            }
        }

        // Breadcrumb bar inside SAF directory
        if (uiState.location is ExplorerLocation.SafDirectory) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                uiState.location.breadcrumbs.forEachIndexed { index, node ->
                    val isLast = index == uiState.location.breadcrumbs.lastIndex
                    Text(
                        text = node.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isLast) DroidColors.CyanPrimary else DroidColors.TextSecondary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(enabled = !isLast) { onNavigateBreadcrumb(index) }
                            .padding(horizontal = 6.dp, vertical = 3.dp)
                    )
                    if (!isLast) {
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = DroidColors.TextMuted,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }

        // Batch delete bar
        AnimatedVisibility(visible = uiState.selectedUris.isNotEmpty()) {
            val selectedBytes = uiState.entries
                .filter { it.uri in uiState.selectedUris && !it.isDirectory }
                .sumOf { it.sizeBytes }
            Surface(
                color = DroidColors.CyanContainer,
                border = BorderStroke(1.dp, DroidColors.CyanPrimary.copy(alpha = 0.55f)),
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
                            text = "${uiState.selectedUris.size} file${if (uiState.selectedUris.size == 1) "" else "s"} selected",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = DroidColors.TextPrimary
                        )
                        Text(
                            text = ByteFormatter.format(selectedBytes, useBinary),
                            style = MaterialTheme.typography.labelSmall,
                            color = DroidColors.CyanSoft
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

        if (uiState.location is ExplorerLocation.Roots) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "saf_header") {
                    SectionHeader(
                        title = "Granted Folders (SAF)",
                        subtitle = "Persistent folder access via Android Storage Access Framework"
                    )
                }

                if (safFolders.isEmpty()) {
                    item(key = "saf_empty") {
                        EmptyStateCard(
                            icon = Icons.Rounded.FolderOpen,
                            title = "No Folders Attached Yet",
                            description = "Pick any shared folder (such as Documents, Downloads, or an SD card folder) to browse subdirectories, view metadata, find duplicates, and manage files without requesting broad storage access.",
                            accentColor = DroidColors.ElectricBlue,
                            primaryActionLabel = "Grant Folder Access",
                            onPrimaryAction = onAttachSafFolder
                        )
                    }
                } else {
                    items(safFolders, key = { it.treeUri }) { folder ->
                        FuturisticCard(
                            accentColor = DroidColors.CyanPrimary,
                            contentPadding = PaddingValues(13.dp),
                            onClick = { onOpenSafRoot(folder) }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(RoundedCornerShape(11.dp))
                                        .background(DroidColors.CyanPrimary.copy(alpha = 0.14f))
                                        .border(
                                            1.dp,
                                            DroidColors.CyanPrimary.copy(alpha = 0.35f),
                                            RoundedCornerShape(11.dp)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Folder,
                                        contentDescription = null,
                                        tint = DroidColors.CyanPrimary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = folder.displayName,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = DroidColors.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        StatusPill(
                                            text = if (folder.canWrite) "READ / WRITE" else "READ ONLY",
                                            color = if (folder.canWrite) DroidColors.NeonMint else DroidColors.AmberGlow
                                        )
                                    }
                                }
                                IconButton(onClick = { onRevokeSafFolder(folder) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.LinkOff,
                                        contentDescription = "Revoke folder access",
                                        tint = DroidColors.TextMuted,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = null,
                                    tint = DroidColors.TextSecondary
                                )
                            }
                        }
                    }
                }

                item(key = "collections_header") {
                    Spacer(modifier = Modifier.height(4.dp))
                    SectionHeader(
                        title = "Indexed Collections",
                        subtitle = "Browse discovered files grouped by type"
                    )
                }

                items(StorageCategory.entries, key = { "vc_${it.name}" }) { category ->
                    val breakdown = snapshot?.categories?.firstOrNull { it.category == category }
                    val accent = category.accentColor()
                    FuturisticCard(
                        accentColor = if ((breakdown?.fileCount ?: 0) > 0) accent else null,
                        contentPadding = PaddingValues(12.dp),
                        onClick = { onOpenMediaCategory(category) }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CategoryIconBadge(
                                category = category,
                                tint = accent,
                                size = 38.dp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = category.displayName,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = DroidColors.TextPrimary
                                )
                                Text(
                                    text = if (breakdown != null) {
                                        "${breakdown.fileCount} item${if (breakdown.fileCount == 1) "" else "s"} · ${
                                            ByteFormatter.format(breakdown.totalBytes, useBinary)
                                        }"
                                    } else {
                                        "Run scan on Dashboard to populate"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = DroidColors.TextSecondary
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = DroidColors.TextMuted
                            )
                        }
                    }
                }

                item(key = "scoped_notice") {
                    FuturisticCard(
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.Top) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = DroidColors.TextMuted,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Android Scoped Storage protects /data, Android/data, Android/obb, and root partitions. DroidStorage strictly honors these boundaries without root or hidden APIs.",
                                style = MaterialTheme.typography.labelSmall,
                                color = DroidColors.TextMuted
                            )
                        }
                    }
                }
            }
        } else {
            // Directory or Virtual Category Listing
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = uiState.searchQuery,
                    onValueChange = onSearchChange,
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = {
                        Text(
                            "Filter items in this view...",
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

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val dirCount = displayedEntries.count { it.isDirectory }
                    val fileCount = displayedEntries.size - dirCount
                    Text(
                        text = buildString {
                            if (dirCount > 0) append("$dirCount folder${if (dirCount == 1) "" else "s"} · ")
                            append("$fileCount file${if (fileCount == 1) "" else "s"}")
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = DroidColors.TextSecondary
                    )

                    Box {
                        OutlinedButton(
                            onClick = { sortMenuOpen = true },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            border = BorderStroke(1.dp, DroidColors.BorderSubtle),
                            modifier = Modifier.height(30.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FilterList,
                                contentDescription = null,
                                tint = DroidColors.CyanPrimary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = uiState.sortOption.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = DroidColors.TextPrimary
                            )
                            Icon(
                                imageVector = if (uiState.sortDirection == SortDirection.DESCENDING) {
                                    Icons.Rounded.ArrowDownward
                                } else {
                                    Icons.Rounded.ArrowUpward
                                },
                                contentDescription = null,
                                tint = DroidColors.CyanSoft,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                        DropdownMenu(
                            expanded = sortMenuOpen,
                            onDismissRequest = { sortMenuOpen = false },
                            containerColor = DroidColors.SurfaceElevated
                        ) {
                            SortOption.entries.forEach { option ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = option.label,
                                            color = if (option == uiState.sortOption) {
                                                DroidColors.CyanPrimary
                                            } else {
                                                DroidColors.TextPrimary
                                            }
                                        )
                                    },
                                    onClick = {
                                        onSortChange(option)
                                        sortMenuOpen = false
                                    }
                                )
                            }
                        }
                    }
                }
            }

            when {
                uiState.isLoading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = DroidColors.CyanPrimary)
                    }
                }
                uiState.errorMessage != null -> {
                    Box(modifier = Modifier.padding(16.dp)) {
                        EmptyStateCard(
                            icon = Icons.Rounded.ErrorOutline,
                            title = "Could Not Read Directory",
                            description = uiState.errorMessage,
                            accentColor = DroidColors.CoralDanger,
                            primaryActionLabel = "Retry",
                            onPrimaryAction = onReload
                        )
                    }
                }
                displayedEntries.isEmpty() -> {
                    Box(modifier = Modifier.padding(16.dp)) {
                        EmptyStateCard(
                            icon = Icons.Rounded.FolderOpen,
                            title = "No Items Here",
                            description = if (uiState.searchQuery.isNotEmpty()) {
                                "No files or folders matched \"${uiState.searchQuery}\"."
                            } else {
                                "This directory has no visible files."
                            },
                            primaryActionLabel = if (uiState.searchQuery.isNotEmpty()) "Clear Filter" else null,
                            onPrimaryAction = { onSearchChange("") }
                        )
                    }
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(displayedEntries, key = { it.uri }) { entry ->
                            ExplorerEntryRow(
                                entry = entry,
                                isSelected = entry.uri in uiState.selectedUris,
                                useBinaryUnits = useBinary,
                                onClick = { onOpenEntry(entry) },
                                onToggleSelect = { onToggleSelect(entry.uri) },
                                onInspect = { onInspectEntry(entry) }
                            )
                        }
                    }
                }
            }
        }
    }

    // Metadata Inspector Dialog with on-demand SHA-256 verification
    val inspected = uiState.inspectedEntry
    if (inspected != null) {
        FileMetadataDialog(
            entry = inspected,
            sha256 = uiState.inspectedSha256,
            isHashing = uiState.isHashingInspected,
            useBinaryUnits = useBinary,
            onComputeSha256 = onComputeSha256,
            onOpen = {
                onDismissInspect()
                onOpenFile(inspected.toScannedFile())
            },
            onDelete = {
                onDismissInspect()
                onRequestDeleteSingle(inspected.toScannedFile())
            },
            onDismiss = onDismissInspect
        )
    }
}

@Composable
private fun ExplorerEntryRow(
    entry: ExplorerEntry,
    isSelected: Boolean,
    useBinaryUnits: Boolean,
    onClick: () -> Unit,
    onToggleSelect: () -> Unit,
    onInspect: () -> Unit
) {
    val shape = RoundedCornerShape(12.dp)
    val accent = if (entry.isDirectory) DroidColors.ElectricBlue else entry.category.accentColor()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                if (isSelected) DroidColors.CyanContainer.copy(alpha = 0.45f) else DroidColors.SurfaceCard
            )
            .border(
                1.dp,
                if (isSelected) DroidColors.CyanPrimary.copy(alpha = 0.6f) else DroidColors.BorderSubtle.copy(alpha = 0.7f),
                shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (!entry.isDirectory) {
            Checkbox(
                checked = isSelected,
                onCheckedChange = { onToggleSelect() },
                colors = CheckboxDefaults.colors(
                    checkedColor = DroidColors.CyanPrimary,
                    checkmarkColor = DroidColors.ObsidianBg,
                    uncheckedColor = DroidColors.TextMuted
                ),
                modifier = Modifier.size(28.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
        }

        if (entry.isDirectory) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(DroidColors.ElectricBlue.copy(alpha = 0.16f))
                    .border(1.dp, DroidColors.ElectricBlue.copy(alpha = 0.35f), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Folder,
                    contentDescription = "Folder",
                    tint = DroidColors.ElectricBlueSoft,
                    modifier = Modifier.size(20.dp)
                )
            }
        } else {
            CategoryIconBadge(
                category = entry.category,
                tint = accent,
                size = 38.dp
            )
        }

        Spacer(modifier = Modifier.width(10.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry.name,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = DroidColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = if (entry.isDirectory) {
                    "Folder · ${DateTimeFormatter.formatRelative(entry.lastModifiedMillis)}"
                } else {
                    "${ByteFormatter.format(entry.sizeBytes, useBinaryUnits)} · ${entry.formatLabel} · ${
                        DateTimeFormatter.formatRelative(entry.lastModifiedMillis)
                    }"
                },
                style = MaterialTheme.typography.bodySmall,
                color = DroidColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (entry.isDirectory) {
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = "Open folder",
                tint = DroidColors.TextMuted
            )
        } else {
            IconButton(
                onClick = onInspect,
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = "File metadata",
                    tint = DroidColors.TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun FileMetadataDialog(
    entry: ExplorerEntry,
    sha256: String?,
    isHashing: Boolean,
    useBinaryUnits: Boolean,
    onComputeSha256: () -> Unit,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DroidColors.SurfaceElevated,
        shape = RoundedCornerShape(20.dp),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CategoryIconBadge(
                    category = entry.category,
                    tint = entry.category.accentColor(),
                    size = 36.dp
                )
                Text(
                    text = entry.name,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = DroidColors.TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                MetadataRow("Size", "${ByteFormatter.format(entry.sizeBytes, useBinaryUnits)} (${ByteFormatter.formatExactBytes(entry.sizeBytes)})")
                MetadataRow("Category", entry.category.displayName)
                MetadataRow("Format / MIME", "${entry.formatLabel} · ${entry.mimeType}")
                MetadataRow("Modified", DateTimeFormatter.formatFullDateTime(entry.lastModifiedMillis))
                MetadataRow("Source", entry.source.label)
                MetadataRow("Location", entry.displayPath)

                HorizontalDivider(color = DroidColors.BorderSubtle)

                if (sha256 != null) {
                    Text(
                        text = "SHA-256 CHECKSUM",
                        style = MaterialTheme.typography.labelSmall,
                        color = DroidColors.CyanPrimary
                    )
                    Text(
                        text = sha256,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        color = DroidColors.TextPrimary
                    )
                } else {
                    OutlinedButton(
                        onClick = onComputeSha256,
                        enabled = !isHashing,
                        modifier = Modifier.fillMaxWidth(),
                        border = BorderStroke(1.dp, DroidColors.CyanPrimary.copy(alpha = 0.5f))
                    ) {
                        if (isHashing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(15.dp),
                                strokeWidth = 2.dp,
                                color = DroidColors.CyanPrimary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Computing SHA-256...", color = DroidColors.CyanSoft)
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Fingerprint,
                                contentDescription = null,
                                tint = DroidColors.CyanPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Compute SHA-256 Checksum", color = DroidColors.CyanSoft)
                        }
                    }
                }
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        tint = DroidColors.CoralDanger,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Delete", color = DroidColors.CoralDanger)
                }
                TextButton(onClick = onDismiss) {
                    Text("Close", color = DroidColors.TextSecondary)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onOpen,
                colors = ButtonDefaults.buttonColors(
                    containerColor = DroidColors.CyanPrimary,
                    contentColor = DroidColors.ObsidianBg
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.OpenInNew,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("Open")
            }
        }
    )
}

@Composable
private fun MetadataRow(label: String, value: String) {
    Column {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = DroidColors.TextMuted
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = DroidColors.TextPrimary
        )
    }
}
