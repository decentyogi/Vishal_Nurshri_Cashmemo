package com.vishalnursery.cashmemo.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.vishalnursery.cashmemo.ui.theme.NurseryColors

/**
 * Small non-blocking inline chip shown inside forms when in-progress input
 * was automatically restored from a device-local draft after process death.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DraftRestoredChip(
    visible: Boolean,
    onDiscard: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!visible) return
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = NurseryColors.GoldAccent.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, NurseryColors.GoldAccent.copy(alpha = 0.45f)),
        modifier = modifier.fillMaxWidth()
    ) {
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.align(Alignment.CenterVertically)
            ) {
                Icon(
                    imageVector = Icons.Default.Restore,
                    contentDescription = null,
                    tint = NurseryColors.GoldAccent,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Draft Restored",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = NurseryColors.InkDark
                )
            }
            TextButton(
                onClick = onDiscard,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                modifier = Modifier
                    .heightIn(min = 34.dp)
                    .align(Alignment.CenterVertically)
            ) {
                Text(
                    text = "Discard",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = NurseryColors.DueRed
                )
            }
        }
    }
}

/**
 * Shared confirmation dialog when dismissing a dirty form/dialog by back press,
 * outside tap, or Cancel button.
 */
@Composable
fun DiscardChangesConfirmDialog(
    visible: Boolean,
    onKeepEditing: () -> Unit,
    onDiscard: () -> Unit
) {
    if (!visible) return
    AlertDialog(
        onDismissRequest = onKeepEditing,
        title = {
            Text(
                text = "Discard Changes?",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Text("You have unsaved changes. Discard them?")
        },
        confirmButton = {
            TextButton(onClick = onDiscard) {
                Text(
                    text = "Discard",
                    color = NurseryColors.DueRed,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onKeepEditing) {
                Text(
                    text = "Keep Editing",
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    )
}
