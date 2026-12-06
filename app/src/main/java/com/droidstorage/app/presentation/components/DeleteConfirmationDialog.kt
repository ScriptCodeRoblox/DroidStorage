package com.droidstorage.app.presentation.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.droidstorage.app.domain.model.DeletionRequest
import com.droidstorage.app.presentation.theme.DroidColors
import com.droidstorage.app.presentation.theme.accentColor
import com.droidstorage.app.util.ByteFormatter

/**
 * Mandatory confirmation gate shown before any file deletion is attempted.
 * Explains exact file count, reclaimable bytes, individual file paths, and potential risks.
 */
@Composable
fun DeleteConfirmationDialog(
    request: DeletionRequest,
    useBinaryUnits: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val riskColor = request.riskLevel.accentColor()
    val previewFiles = request.files.take(MAX_PREVIEW_FILES)
    val overflowCount = (request.files.size - previewFiles.size).coerceAtLeast(0)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DroidColors.SurfaceElevated,
        shape = RoundedCornerShape(20.dp),
        icon = {
            Icon(
                imageVector = Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = riskColor,
                modifier = Modifier.size(32.dp)
            )
        },
        title = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = request.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = DroidColors.TextPrimary
                )
                Spacer(modifier = Modifier.height(6.dp))
                StatusPill(
                    text = "${request.riskLevel.label} · ${ByteFormatter.format(request.totalBytes, useBinaryUnits)}",
                    color = riskColor
                )
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Risk explanation callout
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(riskColor.copy(alpha = 0.1f))
                        .border(1.dp, riskColor.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                        .padding(10.dp)
                ) {
                    Text(
                        text = request.riskNotice,
                        style = MaterialTheme.typography.bodySmall,
                        color = DroidColors.TextPrimary
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "FILES TO DELETE (${request.count})",
                    style = MaterialTheme.typography.labelSmall,
                    color = DroidColors.TextSecondary
                )
                Spacer(modifier = Modifier.height(6.dp))

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 190.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(DroidColors.SurfaceBase)
                        .border(1.dp, DroidColors.BorderSubtle, RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(previewFiles, key = { it.uri }) { file ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = file.name,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontWeight = FontWeight.Medium
                                    ),
                                    color = DroidColors.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = file.relativeFolder,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = DroidColors.TextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = ByteFormatter.format(file.sizeBytes, useBinaryUnits),
                                style = MaterialTheme.typography.labelSmall,
                                color = DroidColors.CyanSoft
                            )
                        }
                        if (file != previewFiles.last()) {
                            HorizontalDivider(color = DroidColors.BorderSubtle.copy(alpha = 0.5f))
                        }
                    }

                    if (overflowCount > 0) {
                        item {
                            Text(
                                text = "+ $overflowCount additional file${if (overflowCount == 1) "" else "s"} selected",
                                style = MaterialTheme.typography.labelSmall,
                                color = DroidColors.TextSecondary,
                                modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "DroidStorage never deletes files automatically. Deleted items cannot be recovered from within this app.",
                    style = MaterialTheme.typography.labelSmall,
                    color = DroidColors.TextMuted
                )
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                border = BorderStroke(1.dp, DroidColors.BorderSubtle)
            ) {
                Text("Cancel", color = DroidColors.TextPrimary)
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = DroidColors.CoralDanger,
                    contentColor = DroidColors.TextPrimary
                )
            ) {
                Text(
                    text = if (request.count == 1) "Delete File" else "Delete ${request.count} Files",
                    fontWeight = FontWeight.Bold
                )
            }
        }
    )
}

private const val MAX_PREVIEW_FILES = 15
