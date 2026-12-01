package com.vishalnursery.cashmemo.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.vishalnursery.cashmemo.R
import com.vishalnursery.cashmemo.domain.sync.SyncConnectionState
import com.vishalnursery.cashmemo.domain.sync.SyncStatus
import com.vishalnursery.cashmemo.ui.theme.CashmemoTheme

private enum class ChipVisualKind {
    CONNECTING,
    SYNCED,
    SYNCING,
    OFFLINE,
    ATTENTION
}

private data class ChipSpec(
    val kind: ChipVisualKind,
    val label: String,
    val icon: ImageVector
)

@Composable
fun SyncStatusChip(
    syncEnabled: Boolean,
    connection: SyncConnectionState,
    status: SyncStatus,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconOnly: Boolean = false
) {
    val visible = syncEnabled && status !is SyncStatus.Off

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        val spec = resolveChipSpec(connection = connection, status = status)
        val containerColor = when (spec.kind) {
            ChipVisualKind.CONNECTING -> MaterialTheme.colorScheme.secondaryContainer
            ChipVisualKind.SYNCED -> MaterialTheme.colorScheme.secondaryContainer
            ChipVisualKind.SYNCING -> MaterialTheme.colorScheme.tertiaryContainer
            ChipVisualKind.OFFLINE -> MaterialTheme.colorScheme.surfaceVariant
            ChipVisualKind.ATTENTION -> MaterialTheme.colorScheme.errorContainer
        }
        val contentColor = when (spec.kind) {
            ChipVisualKind.CONNECTING -> MaterialTheme.colorScheme.onSecondaryContainer
            ChipVisualKind.SYNCED -> MaterialTheme.colorScheme.onSecondaryContainer
            ChipVisualKind.SYNCING -> MaterialTheme.colorScheme.onTertiaryContainer
            ChipVisualKind.OFFLINE -> MaterialTheme.colorScheme.onSurfaceVariant
            ChipVisualKind.ATTENTION -> MaterialTheme.colorScheme.onErrorContainer
        }
        val accessibilityLabel = stringResource(R.string.sync_chip_content_desc, spec.label)

        Box(
            modifier = Modifier
                .defaultMinSize(minHeight = 48.dp)
                .semantics(mergeDescendants = true) { contentDescription = accessibilityLabel },
            contentAlignment = Alignment.Center
        ) {
            Surface(
                onClick = onClick,
                shape = RoundedCornerShape(16.dp),
                color = containerColor,
                contentColor = contentColor,
                border = BorderStroke(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                )
            ) {
                AnimatedContent(
                    targetState = spec,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "syncStatusChip"
                ) { target ->
                    if (iconOnly) {
                        Box(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = target.icon,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .widthIn(max = 156.dp)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = target.icon,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = target.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun resolveChipSpec(
    connection: SyncConnectionState,
    status: SyncStatus
): ChipSpec {
    if (connection == SyncConnectionState.Offline) {
        return ChipSpec(
            kind = ChipVisualKind.OFFLINE,
            label = stringResource(R.string.sync_chip_offline),
            icon = Icons.Default.CloudOff
        )
    }
    return when (status) {
        is SyncStatus.Connecting -> ChipSpec(
            kind = ChipVisualKind.CONNECTING,
            label = stringResource(R.string.sync_chip_connecting),
            icon = Icons.Default.CloudSync
        )
        is SyncStatus.Syncing -> ChipSpec(
            kind = ChipVisualKind.SYNCING,
            label = if (status.pendingCount > 0) {
                stringResource(R.string.sync_chip_syncing_count, status.pendingCount)
            } else {
                stringResource(R.string.sync_chip_syncing)
            },
            icon = Icons.Default.Sync
        )
        is SyncStatus.NeedsAttention -> ChipSpec(
            kind = ChipVisualKind.ATTENTION,
            label = stringResource(R.string.sync_chip_attention),
            icon = Icons.Default.Warning
        )
        is SyncStatus.Synced, SyncStatus.Off -> ChipSpec(
            kind = ChipVisualKind.SYNCED,
            label = stringResource(R.string.sync_chip_synced),
            icon = Icons.Default.CloudDone
        )
    }
}

@Preview(name = "Status Chips - Light", showBackground = true)
@Composable
private fun PreviewSyncStatusChipsLight() {
    CashmemoTheme(darkTheme = false) {
        Row(
            modifier = Modifier.padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SyncStatusChip(true, SyncConnectionState.Online, SyncStatus.Synced(100L), {})
            SyncStatusChip(true, SyncConnectionState.Online, SyncStatus.Syncing(3), {})
            SyncStatusChip(true, SyncConnectionState.Offline, SyncStatus.NeedsAttention("Offline"), {})
            SyncStatusChip(true, SyncConnectionState.Online, SyncStatus.NeedsAttention("Error"), {})
        }
    }
}

@Preview(name = "Status Chips - Dark Narrow", showBackground = true, widthDp = 320)
@Composable
private fun PreviewSyncStatusChipsDarkNarrow() {
    CashmemoTheme(darkTheme = true) {
        Surface(color = MaterialTheme.colorScheme.surface) {
            Row(
                modifier = Modifier.padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SyncStatusChip(true, SyncConnectionState.Online, SyncStatus.Connecting, {})
                SyncStatusChip(true, SyncConnectionState.Online, SyncStatus.NeedsAttention("Err"), {})
            }
        }
    }
}
