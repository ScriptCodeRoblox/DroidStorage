package com.droidstorage.app.presentation.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.droidstorage.app.domain.model.AppSettings
import com.droidstorage.app.domain.model.CategoryBreakdown
import com.droidstorage.app.domain.model.SafFolderInfo
import com.droidstorage.app.domain.model.ScanSnapshot
import com.droidstorage.app.domain.model.ScanState
import com.droidstorage.app.domain.model.StorageCategory
import com.droidstorage.app.domain.model.StorageOverview
import com.droidstorage.app.domain.model.VolumeInfo
import com.droidstorage.app.permissions.StoragePermissionState
import com.droidstorage.app.presentation.components.CategoryBarChart
import com.droidstorage.app.presentation.components.CategoryIconBadge
import com.droidstorage.app.presentation.components.FuturisticCard
import com.droidstorage.app.presentation.components.MetricBadge
import com.droidstorage.app.presentation.components.PermissionBanner
import com.droidstorage.app.presentation.components.ScanProgressBanner
import com.droidstorage.app.presentation.components.SectionHeader
import com.droidstorage.app.presentation.components.StatusPill
import com.droidstorage.app.presentation.components.StorageRingChart
import com.droidstorage.app.presentation.theme.DroidColors
import com.droidstorage.app.presentation.theme.accentColor
import com.droidstorage.app.util.ByteFormatter
import com.droidstorage.app.util.DateTimeFormatter
import java.util.Locale

@Composable
fun DashboardScreen(
    overview: StorageOverview,
    scanState: ScanState,
    snapshot: ScanSnapshot?,
    permissionState: StoragePermissionState,
    safFolders: List<SafFolderInfo>,
    settings: AppSettings,
    onStartScan: () -> Unit,
    onCancelScan: () -> Unit,
    onRequestPermissions: () -> Unit,
    onAttachSafFolder: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onOpenCategory: (StorageCategory) -> Unit,
    onOpenDuplicates: () -> Unit,
    onOpenSafeCleanup: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isScanning = scanState is ScanState.Scanning
    val useBinary = settings.useBinaryUnits
    val categories = snapshot?.categories ?: StorageCategory.entries.map {
        CategoryBreakdown(it, 0L, 0)
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(DroidColors.ObsidianBg),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Brand & scan control header
        item(key = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "DROIDSTORAGE",
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontWeight = FontWeight.ExtraBold
                            ),
                            color = DroidColors.TextPrimary
                        )
                        StatusPill(
                            text = "OFFLINE",
                            color = DroidColors.NeonMint
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    val lastScanTime = snapshot?.scannedAtMillis ?: settings.lastScanTimestampMillis
                    val scanSubtitle = when {
                        isScanning -> "Live telemetry active..."
                        lastScanTime > 0L -> {
                            val duration = snapshot?.durationMillis?.let {
                                if (it < 1000L) " · ${it}ms" else " · ${String.format(Locale.US, "%.1fs", it / 1000.0)}"
                            }.orEmpty()
                            "Last scan: ${DateTimeFormatter.formatRelative(lastScanTime)}$duration"
                        }
                        else -> "No scan completed yet"
                    }
                    Text(
                        text = scanSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = DroidColors.TextSecondary
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Button(
                    onClick = if (isScanning) onCancelScan else onStartScan,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isScanning) DroidColors.DangerContainer else DroidColors.CyanPrimary,
                        contentColor = if (isScanning) DroidColors.CoralDanger else DroidColors.ObsidianBg
                    ),
                    border = if (isScanning) BorderStroke(1.dp, DroidColors.CoralDanger.copy(alpha = 0.6f)) else null,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        imageVector = if (isScanning) Icons.Rounded.Stop else Icons.Rounded.Refresh,
                        contentDescription = if (isScanning) "Stop scan" else "Scan storage",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isScanning) "Stop" else if (snapshot == null) "Scan" else "Refresh",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }

        // Live scan progress banner
        if (scanState is ScanState.Scanning) {
            item(key = "scan_progress") {
                ScanProgressBanner(
                    progress = scanState.progress,
                    onCancel = onCancelScan
                )
            }
        }

        // Error or cancellation feedback banner
        if (scanState is ScanState.Error) {
            item(key = "scan_error") {
                FuturisticCard(
                    accentColor = DroidColors.CoralDanger,
                    contentPadding = PaddingValues(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = DroidColors.CoralDanger,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = scanState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = DroidColors.TextPrimary
                        )
                    }
                }
            }
        } else if (scanState is ScanState.Cancelled) {
            item(key = "scan_cancelled") {
                FuturisticCard(
                    accentColor = DroidColors.AmberGlow,
                    contentPadding = PaddingValues(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = DroidColors.AmberGlow,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Previous scan was cancelled. Tap Refresh to run a complete scan.",
                            style = MaterialTheme.typography.bodySmall,
                            color = DroidColors.TextSecondary
                        )
                    }
                }
            }
        }

        // Contextual permission & SAF banner
        if (!permissionState.isFullMediaGranted || safFolders.isEmpty()) {
            item(key = "permission_banner") {
                PermissionBanner(
                    permissionState = permissionState,
                    safFolderCount = safFolders.size,
                    onRequestMediaPermissions = onRequestPermissions,
                    onAttachSafFolder = onAttachSafFolder,
                    onOpenAppSettings = onOpenAppSettings
                )
            }
        }

        // Primary Storage Telemetry Ring Card
        item(key = "hero_telemetry") {
            FuturisticCard(
                highlighted = true,
                accentColor = DroidColors.CyanPrimary,
                contentPadding = PaddingValues(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "STORAGE TELEMETRY",
                        style = MaterialTheme.typography.labelMedium,
                        color = DroidColors.CyanPrimary
                    )
                    Text(
                        text = if (snapshot != null) {
                            "${overview.indexedFileCount} files indexed"
                        } else {
                            "System capacity"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = DroidColors.TextSecondary
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    StorageRingChart(
                        overview = overview,
                        categories = categories,
                        useBinaryUnits = useBinary,
                        size = 198.dp
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MetricBadge(
                        label = "Total",
                        value = ByteFormatter.format(overview.totalBytes, useBinary),
                        accentColor = DroidColors.ElectricBlue,
                        modifier = Modifier.weight(1f)
                    )
                    MetricBadge(
                        label = "Used",
                        value = ByteFormatter.format(overview.usedBytes, useBinary),
                        accentColor = DroidColors.CyanPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    MetricBadge(
                        label = "Free",
                        value = ByteFormatter.format(overview.availableBytes, useBinary),
                        accentColor = DroidColors.NeonMint,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (overview.totalBytes > 0L) {
                    Spacer(modifier = Modifier.height(14.dp))
                    CategoryBarChart(
                        overview = overview,
                        categories = categories,
                        useBinaryUnits = useBinary
                    )
                }

                if (snapshot != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = DroidColors.TextMuted,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "Indexed ${ByteFormatter.format(overview.indexedBytes, useBinary)} accessible · ${
                                ByteFormatter.format(overview.unindexedOrSystemBytes, useBinary)
                            } OS, apps & protected storage",
                            style = MaterialTheme.typography.labelSmall,
                            color = DroidColors.TextMuted
                        )
                    }
                }
            }
        }

        // Quick Action Insights (Duplicates & Safe Cleanup)
        if (snapshot != null) {
            item(key = "quick_insights") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val dupCount = snapshot.duplicates.totalDuplicateFiles
                    val dupBytes = snapshot.duplicates.totalWastedBytes
                    FuturisticCard(
                        modifier = Modifier.weight(1f),
                        accentColor = if (dupCount > 0) DroidColors.AmberGlow else DroidColors.NeonMint,
                        contentPadding = PaddingValues(13.dp),
                        onClick = onOpenDuplicates
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = null,
                                tint = if (dupCount > 0) DroidColors.AmberGlow else DroidColors.NeonMint,
                                modifier = Modifier.size(20.dp)
                            )
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = DroidColors.TextMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = ByteFormatter.format(dupBytes, useBinary),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = DroidColors.TextPrimary
                        )
                        Text(
                            text = if (dupCount > 0) {
                                "$dupCount duplicate cop${if (dupCount == 1) "y" else "ies"}"
                            } else {
                                "No duplicates found"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = DroidColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    val recCount = snapshot.recommendations.size
                    val recBytes = snapshot.recommendations.sumOf { it.reclaimableBytes }
                    FuturisticCard(
                        modifier = Modifier.weight(1f),
                        accentColor = DroidColors.CyanPrimary,
                        contentPadding = PaddingValues(13.dp),
                        onClick = onOpenSafeCleanup
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoFixHigh,
                                contentDescription = null,
                                tint = DroidColors.CyanPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = DroidColors.TextMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = if (recCount > 0) "$recCount Insights" else "All Clean",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold
                            ),
                            color = DroidColors.TextPrimary
                        )
                        Text(
                            text = if (recBytes > 0L) {
                                "${ByteFormatter.format(recBytes, useBinary)} reviewable"
                            } else {
                                "Manual safe cleanup"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = DroidColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Warnings from last scan (if any source skipped unreadable items)
        if (snapshot != null && snapshot.warnings.isNotEmpty()) {
            item(key = "warnings") {
                FuturisticCard(
                    accentColor = DroidColors.AmberGlow,
                    contentPadding = PaddingValues(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = DroidColors.AmberGlow,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = "SCAN NOTES",
                                style = MaterialTheme.typography.labelSmall,
                                color = DroidColors.AmberGlow
                            )
                            snapshot.warnings.forEach { warning ->
                                Text(
                                    text = "• $warning",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = DroidColors.TextSecondary
                                )
                            }
                        }
                    }
                }
            }
        }

        // Storage Categories Header
        item(key = "categories_header") {
            SectionHeader(
                title = "Storage Categories",
                subtitle = if (snapshot != null) {
                    "Tap any category to inspect and manage files"
                } else {
                    "Run a scan to categorize accessible shared storage"
                }
            )
        }

        // 2-Column Category Cards
        val rows = categories.chunked(2)
        items(rows.size, key = { "cat_row_$it" }) { rowIndex ->
            val pair = rows[rowIndex]
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                pair.forEach { breakdown ->
                    CategoryTile(
                        breakdown = breakdown,
                        denominatorBytes = overview.indexedBytes.coerceAtLeast(overview.totalBytes),
                        useBinaryUnits = useBinary,
                        hasScanned = snapshot != null,
                        onClick = { onOpenCategory(breakdown.category) },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (pair.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }

        // Mounted Storage Volumes
        if (overview.volumes.isNotEmpty()) {
            item(key = "volumes_header") {
                SectionHeader(
                    title = "Storage Volumes",
                    subtitle = "${overview.volumes.size} detected · ${safFolders.size} SAF folder${if (safFolders.size == 1) "" else "s"} linked"
                )
            }
            items(overview.volumes.size, key = { "vol_${overview.volumes[it].id}" }) { idx ->
                VolumeCard(
                    volume = overview.volumes[idx],
                    useBinaryUnits = useBinary
                )
            }
        }
    }
}

@Composable
private fun CategoryTile(
    breakdown: CategoryBreakdown,
    denominatorBytes: Long,
    useBinaryUnits: Boolean,
    hasScanned: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = breakdown.category.accentColor()
    val share = ByteFormatter.ratio(breakdown.totalBytes, denominatorBytes)

    FuturisticCard(
        modifier = modifier,
        accentColor = if (breakdown.fileCount > 0) accent else null,
        contentPadding = PaddingValues(13.dp),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            CategoryIconBadge(
                category = breakdown.category,
                tint = accent,
                size = 36.dp
            )
            if (hasScanned && breakdown.totalBytes > 0L) {
                Text(
                    text = ByteFormatter.formatPercentage(breakdown.totalBytes, denominatorBytes),
                    style = MaterialTheme.typography.labelSmall,
                    color = accent
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = breakdown.category.displayName,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = DroidColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = if (hasScanned) {
                ByteFormatter.format(breakdown.totalBytes, useBinaryUnits)
            } else {
                "--"
            },
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum"
            ),
            color = if (breakdown.totalBytes > 0L) DroidColors.TextPrimary else DroidColors.TextMuted
        )
        Text(
            text = if (hasScanned) {
                "${breakdown.fileCount} file${if (breakdown.fileCount == 1) "" else "s"}"
            } else {
                "Pending scan"
            },
            style = MaterialTheme.typography.bodySmall,
            color = DroidColors.TextSecondary
        )

        Spacer(modifier = Modifier.height(8.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(DroidColors.TrackFree)
        ) {
            if (share > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(share.coerceIn(0.04f, 1f))
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(accent.copy(alpha = 0.7f), accent)
                            )
                        )
                )
            }
        }
    }
}

@Composable
private fun VolumeCard(
    volume: VolumeInfo,
    useBinaryUnits: Boolean
) {
    val accent = if (volume.isRemovable) DroidColors.NeonMint else DroidColors.ElectricBlue
    val used = volume.usedBytes
    val total = volume.totalBytes

    FuturisticCard(
        accentColor = accent,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (volume.isRemovable) Icons.Rounded.SdStorage else Icons.Rounded.Storage,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = volume.label,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = DroidColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (volume.isPrimary) {
                        StatusPill(text = "PRIMARY", color = DroidColors.CyanPrimary)
                    } else if (volume.isRemovable) {
                        StatusPill(text = "REMOVABLE", color = DroidColors.NeonMint)
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (used != null && total != null && total > 0L) {
                        "${ByteFormatter.format(used, useBinaryUnits)} used of ${
                            ByteFormatter.format(total, useBinaryUnits)
                        } · ${ByteFormatter.format(volume.availableBytes ?: 0L, useBinaryUnits)} free"
                    } else {
                        "State: ${volume.state}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = DroidColors.TextSecondary
                )
            }
        }
    }
}
