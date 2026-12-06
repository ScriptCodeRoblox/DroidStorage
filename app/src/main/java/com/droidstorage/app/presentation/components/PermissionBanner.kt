package com.droidstorage.app.presentation.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.droidstorage.app.permissions.StoragePermissionState
import com.droidstorage.app.presentation.theme.DroidColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PermissionBanner(
    permissionState: StoragePermissionState,
    safFolderCount: Int,
    onRequestMediaPermissions: () -> Unit,
    onAttachSafFolder: () -> Unit,
    onOpenAppSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (permissionState.isFullMediaGranted && safFolderCount > 0) return

    val accent = if (permissionState.hasAnyMediaAccess) {
        DroidColors.ElectricBlue
    } else {
        DroidColors.AmberGlow
    }

    val headline = when {
        permissionState.isFullMediaGranted -> "Add Document & Download Folders"
        permissionState.isSelectedPhotosOnly -> "Limited Photo Selection Active"
        permissionState.hasAnyMediaAccess -> "Partial Media Access Granted"
        else -> "Storage Permission Needed for Full Scan"
    }

    val body = when {
        permissionState.isFullMediaGranted ->
            "MediaStore covers photos, videos, and audio. To inspect Documents, Archives, APKs, or SD cards under Android Scoped Storage, grant specific folders via SAF."
        else ->
            "${permissionState.statusSummary} All analysis runs 100% locally with zero network access."
    }

    FuturisticCard(
        modifier = modifier.fillMaxWidth(),
        accentColor = accent,
        highlighted = !permissionState.hasAnyMediaAccess,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Icon(
                imageVector = Icons.Rounded.Security,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = headline,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = DroidColors.TextPrimary
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodySmall,
                    color = DroidColors.TextSecondary
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (!permissionState.isFullMediaGranted) {
                Button(
                    onClick = onRequestMediaPermissions,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = DroidColors.CyanPrimary,
                        contentColor = DroidColors.ObsidianBg
                    ),
                    modifier = Modifier.height(36.dp)
                ) {
                    Text(
                        text = if (permissionState.hasAnyMediaAccess) "Expand Media Access" else "Grant Media Access",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            OutlinedButton(
                onClick = onAttachSafFolder,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                border = BorderStroke(1.dp, DroidColors.ElectricBlue.copy(alpha = 0.65f)),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = DroidColors.ElectricBlueSoft
                ),
                modifier = Modifier.height(36.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CreateNewFolder,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Add Folder (SAF)", style = MaterialTheme.typography.labelMedium)
            }

            if (permissionState.userDeniedPreviously && !permissionState.isFullMediaGranted) {
                OutlinedButton(
                    onClick = onOpenAppSettings,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    border = BorderStroke(1.dp, DroidColors.BorderSubtle),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = DroidColors.TextSecondary
                    ),
                    modifier = Modifier.height(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("App Settings", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}
