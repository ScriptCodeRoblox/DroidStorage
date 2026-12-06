package com.droidstorage.app.presentation.screens

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.droidstorage.app.BuildConfig
import com.droidstorage.app.domain.model.AppSettings
import com.droidstorage.app.domain.model.HashVerificationMode
import com.droidstorage.app.domain.model.SafFolderInfo
import com.droidstorage.app.permissions.StoragePermissionHelper
import com.droidstorage.app.permissions.StoragePermissionState
import com.droidstorage.app.presentation.components.FuturisticCard
import com.droidstorage.app.presentation.components.SectionHeader
import com.droidstorage.app.presentation.components.StatusPill
import com.droidstorage.app.presentation.theme.DroidColors

private val LARGE_THRESHOLD_OPTIONS = listOf(
    5_000_000L to "5 MB",
    10_000_000L to "10 MB",
    25_000_000L to "25 MB",
    50_000_000L to "50 MB",
    100_000_000L to "100 MB",
    250_000_000L to "250 MB"
)

private val MIN_DUPLICATE_OPTIONS = listOf(
    1L to "All (>0 B)",
    10_000L to "10 KB",
    64_000L to "64 KB",
    1_000_000L to "1 MB",
    10_000_000L to "10 MB"
)

@Composable
fun SettingsScreen(
    settings: AppSettings,
    permissionState: StoragePermissionState,
    safFolders: List<SafFolderInfo>,
    onUpdateLargeThreshold: (Long) -> Unit,
    onUpdateMinDuplicateSize: (Long) -> Unit,
    onUpdateShowHidden: (Boolean) -> Unit,
    onUpdateBinaryUnits: (Boolean) -> Unit,
    onUpdateHashMode: (HashVerificationMode) -> Unit,
    onRequestMediaPermissions: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onAttachSafFolder: () -> Unit,
    onRevokeSafFolder: (SafFolderInfo) -> Unit,
    modifier: Modifier = Modifier
) {
    val permissionRows = remember(permissionState) {
        StoragePermissionHelper.buildExplanations(permissionState)
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(DroidColors.ObsidianBg),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "settings_header") {
            Column {
                Text(
                    text = "SETTINGS",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                    color = DroidColors.TextPrimary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Scan thresholds, duplicate verification, permissions & privacy",
                    style = MaterialTheme.typography.bodySmall,
                    color = DroidColors.TextSecondary
                )
            }
        }

        // Scan & Analyzer configuration
        item(key = "scan_prefs_header") {
            SectionHeader(title = "Scan & Analyzer")
        }

        item(key = "scan_prefs_card") {
            FuturisticCard(
                accentColor = DroidColors.CyanPrimary,
                contentPadding = PaddingValues(14.dp)
            ) {
                Text(
                    text = "Default Large File Threshold",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = DroidColors.TextPrimary
                )
                Text(
                    text = "Files at or above this size appear automatically in the Analyzer.",
                    style = MaterialTheme.typography.bodySmall,
                    color = DroidColors.TextSecondary
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LARGE_THRESHOLD_OPTIONS.forEach { (bytes, label) ->
                        val selected = settings.largeFileThresholdBytes == bytes
                        FilterChip(
                            selected = selected,
                            onClick = { onUpdateLargeThreshold(bytes) },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = DroidColors.CyanContainer,
                                selectedLabelColor = DroidColors.CyanPrimary,
                                containerColor = DroidColors.SurfaceBase,
                                labelColor = DroidColors.TextSecondary
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = DroidColors.BorderSubtle)
                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "Minimum Duplicate File Size",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = DroidColors.TextPrimary
                )
                Text(
                    text = "Skip tiny files during duplicate detection to speed up scans. Applies on next scan.",
                    style = MaterialTheme.typography.bodySmall,
                    color = DroidColors.TextSecondary
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MIN_DUPLICATE_OPTIONS.forEach { (bytes, label) ->
                        val selected = settings.minDuplicateSizeBytes == bytes
                        FilterChip(
                            selected = selected,
                            onClick = { onUpdateMinDuplicateSize(bytes) },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = DroidColors.ElectricBlueContainer,
                                selectedLabelColor = DroidColors.ElectricBlueSoft,
                                containerColor = DroidColors.SurfaceBase,
                                labelColor = DroidColors.TextSecondary
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = DroidColors.BorderSubtle)
                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "Duplicate Hashing Strategy",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = DroidColors.TextPrimary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    HashVerificationMode.entries.forEach { mode ->
                        val selected = settings.hashVerificationMode == mode
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (selected) DroidColors.CyanContainer.copy(alpha = 0.4f) else DroidColors.SurfaceBase
                                )
                                .border(
                                    1.dp,
                                    if (selected) DroidColors.CyanPrimary.copy(alpha = 0.55f) else DroidColors.BorderSubtle,
                                    RoundedCornerShape(10.dp)
                                )
                                .clickable { onUpdateHashMode(mode) }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = selected,
                                onClick = { onUpdateHashMode(mode) },
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = DroidColors.CyanPrimary,
                                    unselectedColor = DroidColors.TextMuted
                                )
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = DroidColors.TextPrimary
                                )
                                Text(
                                    text = mode.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = DroidColors.TextSecondary
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = DroidColors.BorderSubtle)
                Spacer(modifier = Modifier.height(8.dp))

                ToggleSettingRow(
                    title = "Show Hidden Files (Dotfiles)",
                    subtitle = "Include files and folders starting with '.' during browsing and scanning.",
                    checked = settings.showHiddenFiles,
                    onCheckedChange = onUpdateShowHidden
                )

                HorizontalDivider(color = DroidColors.BorderSubtle.copy(alpha = 0.6f))

                ToggleSettingRow(
                    title = "Binary Storage Units (IEC)",
                    subtitle = "Display KiB / MiB / GiB (base-1024) instead of KB / MB / GB (base-1000).",
                    checked = settings.useBinaryUnits,
                    onCheckedChange = onUpdateBinaryUnits
                )
            }
        }

        // Permissions & SAF management
        item(key = "perms_header") {
            SectionHeader(
                title = "Permissions & Folder Grants",
                subtitle = "Android ${Build.VERSION.RELEASE} (API ${permissionState.sdkInt})"
            )
        }

        item(key = "perms_card") {
            FuturisticCard(
                accentColor = if (permissionState.isFullMediaGranted) DroidColors.NeonMint else DroidColors.AmberGlow,
                contentPadding = PaddingValues(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Security,
                            contentDescription = null,
                            tint = if (permissionState.isFullMediaGranted) DroidColors.NeonMint else DroidColors.AmberGlow,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = permissionState.statusLabel,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = DroidColors.TextPrimary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                permissionRows.forEachIndexed { index, row ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = row.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = DroidColors.TextPrimary
                            )
                            Text(
                                text = row.reason,
                                style = MaterialTheme.typography.bodySmall,
                                color = DroidColors.TextSecondary
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        StatusPill(
                            text = if (row.isGranted) "GRANTED" else "DENIED",
                            color = if (row.isGranted) DroidColors.NeonMint else DroidColors.TextMuted
                        )
                    }
                    if (index != permissionRows.lastIndex) {
                        HorizontalDivider(color = DroidColors.BorderSubtle.copy(alpha = 0.5f))
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!permissionState.isFullMediaGranted) {
                        Button(
                            onClick = onRequestMediaPermissions,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = DroidColors.CyanPrimary,
                                contentColor = DroidColors.ObsidianBg
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text("Request Access", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    OutlinedButton(
                        onClick = onOpenAppSettings,
                        border = BorderStroke(1.dp, DroidColors.BorderSubtle),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                            tint = DroidColors.TextSecondary
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Android Settings", color = DroidColors.TextPrimary, style = MaterialTheme.typography.labelMedium)
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = DroidColors.BorderSubtle)
                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Granted SAF Folders (${safFolders.size})",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = DroidColors.TextPrimary
                    )
                    OutlinedButton(
                        onClick = onAttachSafFolder,
                        border = BorderStroke(1.dp, DroidColors.ElectricBlue.copy(alpha = 0.6f)),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                        modifier = Modifier.height(30.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CreateNewFolder,
                            contentDescription = null,
                            tint = DroidColors.ElectricBlueSoft,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add", style = MaterialTheme.typography.labelSmall, color = DroidColors.ElectricBlueSoft)
                    }
                }

                if (safFolders.isEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "No SAF folders attached. Add Downloads, Documents, or SD card folders anytime.",
                        style = MaterialTheme.typography.bodySmall,
                        color = DroidColors.TextMuted
                    )
                } else {
                    Spacer(modifier = Modifier.height(6.dp))
                    safFolders.forEach { folder ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = folder.displayName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = DroidColors.TextPrimary
                                )
                                Text(
                                    text = if (folder.canWrite) "Read & Write access" else "Read-only access",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = DroidColors.TextMuted
                                )
                            }
                            IconButton(onClick = { onRevokeSafFolder(folder) }) {
                                Icon(
                                    imageVector = Icons.Rounded.LinkOff,
                                    contentDescription = "Revoke ${folder.displayName}",
                                    tint = DroidColors.CoralDanger.copy(alpha = 0.85f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Privacy & Security
        item(key = "privacy_header") {
            SectionHeader(title = "Privacy & Safety")
        }

        item(key = "privacy_card") {
            FuturisticCard(
                accentColor = DroidColors.NeonMint,
                contentPadding = PaddingValues(14.dp)
            ) {
                PrivacyBullet("No INTERNET permission — DroidStorage cannot upload files, transmit telemetry, or make network calls.")
                PrivacyBullet("All file indexing, size categorization, and SHA-256 hashing run exclusively on your device.")
                PrivacyBullet("Zero automatic deletions. Every removal shows affected paths, byte counts, and risk warnings first.")
                PrivacyBullet("Strict Scoped Storage compliance — no root access, no hidden APIs, no MANAGE_EXTERNAL_STORAGE bypasses.")
                PrivacyBullet("Cloud backups disabled (allowBackup=false) so local preference snapshots stay on this device.")
            }
        }

        // About
        item(key = "about_header") {
            SectionHeader(title = "About DroidStorage")
        }

        item(key = "about_card") {
            FuturisticCard(contentPadding = PaddingValues(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Code,
                        contentDescription = null,
                        tint = DroidColors.CyanPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "DroidStorage v${BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = DroidColors.TextPrimary
                        )
                        Text(
                            text = "Open-source MIT-licensed Android utility",
                            style = MaterialTheme.typography.bodySmall,
                            color = DroidColors.TextSecondary
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Built natively with Kotlin, Jetpack Compose, Material 3, Kotlin Coroutines, MediaStore, and the Android Storage Access Framework. Targets Android 10 (API 29) through Android 16 (API 36).",
                    style = MaterialTheme.typography.bodySmall,
                    color = DroidColors.TextSecondary
                )
            }
        }
    }
}

@Composable
private fun ToggleSettingRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = DroidColors.TextPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = DroidColors.TextSecondary
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = DroidColors.ObsidianBg,
                checkedTrackColor = DroidColors.CyanPrimary,
                uncheckedThumbColor = DroidColors.TextSecondary,
                uncheckedTrackColor = DroidColors.SurfaceBase
            )
        )
    }
}

@Composable
private fun PrivacyBullet(text: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = Icons.Rounded.VerifiedUser,
            contentDescription = null,
            tint = DroidColors.NeonMint,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(15.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = DroidColors.TextSecondary
        )
    }
}
