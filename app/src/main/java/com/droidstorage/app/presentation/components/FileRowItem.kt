package com.droidstorage.app.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.droidstorage.app.domain.model.ScannedFile
import com.droidstorage.app.presentation.theme.DroidColors
import com.droidstorage.app.presentation.theme.accentColor
import com.droidstorage.app.util.ByteFormatter
import com.droidstorage.app.util.DateTimeFormatter

@Composable
fun FileRowItem(
    file: ScannedFile,
    isSelected: Boolean,
    useBinaryUnits: Boolean,
    onToggleSelect: () -> Unit,
    onOpen: () -> Unit,
    onDelete: (() -> Unit)? = null,
    showCheckbox: Boolean = true,
    showPath: Boolean = true,
    badgeOverride: String? = null,
    modifier: Modifier = Modifier
) {
    val accent = file.category.accentColor()
    val shape = RoundedCornerShape(13.dp)
    val bgColor = if (isSelected) {
        DroidColors.CyanContainer.copy(alpha = 0.45f)
    } else {
        DroidColors.SurfaceCard
    }
    val borderColor = if (isSelected) {
        DroidColors.CyanPrimary.copy(alpha = 0.6f)
    } else {
        DroidColors.BorderSubtle.copy(alpha = 0.7f)
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(bgColor)
            .border(1.dp, borderColor, shape)
            .clickable(onClick = if (showCheckbox) onToggleSelect else onOpen)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showCheckbox) {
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

        CategoryIconBadge(
            category = file.category,
            tint = accent,
            size = 38.dp
        )

        Spacer(modifier = Modifier.width(10.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = file.name,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = DroidColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                StatusPill(
                    text = badgeOverride ?: file.formatLabel,
                    color = accent
                )
            }

            if (showPath) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = file.relativeFolder,
                    style = MaterialTheme.typography.bodySmall,
                    color = DroidColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(2.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = ByteFormatter.format(file.sizeBytes, binary = useBinaryUnits),
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = DroidColors.CyanSoft,
                        fontFeatureSettings = "tnum"
                    )
                )
                Text(
                    text = "·",
                    style = MaterialTheme.typography.labelSmall,
                    color = DroidColors.TextMuted
                )
                Text(
                    text = DateTimeFormatter.formatRelative(file.lastModifiedMillis),
                    style = MaterialTheme.typography.bodySmall,
                    color = DroidColors.TextMuted,
                    maxLines = 1
                )
            }
        }

        IconButton(
            onClick = onOpen,
            modifier = Modifier.size(34.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.OpenInNew,
                contentDescription = "Open ${file.name}",
                tint = DroidColors.TextSecondary,
                modifier = Modifier.size(18.dp)
            )
        }

        if (onDelete != null) {
            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete ${file.name}",
                    tint = DroidColors.CoralDanger.copy(alpha = 0.85f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
