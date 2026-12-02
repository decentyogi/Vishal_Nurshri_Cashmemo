package com.vishalnursery.cashmemo.ui.components

import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.vishalnursery.cashmemo.R
import com.vishalnursery.cashmemo.domain.sync.SyncConnectionState
import com.vishalnursery.cashmemo.domain.sync.SyncStatus
import com.vishalnursery.cashmemo.ui.theme.CashmemoTheme
import com.vishalnursery.cashmemo.ui.theme.LocalAppFontScale
import com.vishalnursery.cashmemo.ui.theme.rememberAnimationsEnabled
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val MIN_SYNCING_VISIBLE_MS = 800L
private const val PULSE_ANIMATION_MS = 900L
private const val PULSE_COALESCE_MS = 1000L

private enum class ChipVisualKind {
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
    iconOnly: Boolean = false,
    remotePulseAtMs: Long = 0L
) {
    val visible = syncEnabled && status !is SyncStatus.Off
    val animationsEnabled = rememberAnimationsEnabled()

    AnimatedVisibility(
        visible = visible,
        enter = if (animationsEnabled) fadeIn(tween(200)) else EnterTransition.None,
        exit = if (animationsEnabled) fadeOut(tween(180)) else ExitTransition.None,
        modifier = modifier
    ) {
        val rawIsSyncing = connection != SyncConnectionState.Offline &&
            (status is SyncStatus.Connecting || status is SyncStatus.Syncing)
        val rawCanReceivePulse = connection != SyncConnectionState.Offline &&
            status is SyncStatus.Synced

        var heldSyncing by remember { mutableStateOf(rawIsSyncing) }
        var syncStartedElapsedMs by remember { mutableLongStateOf(0L) }

        LaunchedEffect(rawIsSyncing) {
            if (rawIsSyncing) {
                if (!heldSyncing) {
                    syncStartedElapsedMs = SystemClock.elapsedRealtime()
                }
                heldSyncing = true
            } else if (heldSyncing) {
                val elapsed = SystemClock.elapsedRealtime() - syncStartedElapsedMs
                val remaining = (MIN_SYNCING_VISIBLE_MS - elapsed).coerceAtLeast(0L)
                if (remaining > 0L) {
                    delay(remaining)
                }
                heldSyncing = false
            }
        }

        var isPulseRunning by remember { mutableStateOf(false) }
        var lastConsumedPulseToken by remember { mutableLongStateOf(0L) }
        var lastPulseStartedElapsedMs by remember { mutableLongStateOf(0L) }
        val pulseRotation = remember { Animatable(0f) }
        val pulseScale = remember { Animatable(1f) }

        LaunchedEffect(remotePulseAtMs, rawCanReceivePulse, heldSyncing, animationsEnabled) {
            if (remotePulseAtMs == 0L || remotePulseAtMs == lastConsumedPulseToken) return@LaunchedEffect
            if (!rawCanReceivePulse || heldSyncing) {
                lastConsumedPulseToken = remotePulseAtMs
                return@LaunchedEffect
            }
            val now = SystemClock.elapsedRealtime()
            if (now - lastPulseStartedElapsedMs < PULSE_COALESCE_MS) {
                lastConsumedPulseToken = remotePulseAtMs
                return@LaunchedEffect
            }
            lastConsumedPulseToken = remotePulseAtMs
            lastPulseStartedElapsedMs = now
            isPulseRunning = true
            try {
                if (animationsEnabled) {
                    pulseRotation.snapTo(0f)
                    pulseScale.snapTo(1f)
                    val rotJob = launch {
                        pulseRotation.animateTo(
                            targetValue = 360f,
                            animationSpec = tween(
                                durationMillis = PULSE_ANIMATION_MS.toInt(),
                                easing = FastOutSlowInEasing
                            )
                        )
                    }
                    val scaleJob = launch {
                        pulseScale.animateTo(
                            targetValue = 1.07f,
                            animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing)
                        )
                        pulseScale.animateTo(
                            targetValue = 1.0f,
                            animationSpec = tween(
                                durationMillis = (PULSE_ANIMATION_MS - 200L).toInt(),
                                easing = FastOutSlowInEasing
                            )
                        )
                    }
                    rotJob.join()
                    scaleJob.join()
                } else {
                    delay(MIN_SYNCING_VISIBLE_MS)
                }
            } finally {
                pulseRotation.snapTo(0f)
                pulseScale.snapTo(1f)
                isPulseRunning = false
            }
        }

        val showActiveSync = heldSyncing || isPulseRunning
        val spec = resolveChipSpec(
            connection = connection,
            status = status,
            showActiveSync = showActiveSync
        )

        val targetContainerColor = when (spec.kind) {
            ChipVisualKind.SYNCED -> MaterialTheme.colorScheme.secondaryContainer
            ChipVisualKind.SYNCING -> MaterialTheme.colorScheme.tertiaryContainer
            ChipVisualKind.OFFLINE -> MaterialTheme.colorScheme.surfaceVariant
            ChipVisualKind.ATTENTION -> MaterialTheme.colorScheme.errorContainer
        }
        val targetContentColor = when (spec.kind) {
            ChipVisualKind.SYNCED -> MaterialTheme.colorScheme.onSecondaryContainer
            ChipVisualKind.SYNCING -> MaterialTheme.colorScheme.onTertiaryContainer
            ChipVisualKind.OFFLINE -> MaterialTheme.colorScheme.onSurfaceVariant
            ChipVisualKind.ATTENTION -> MaterialTheme.colorScheme.onErrorContainer
        }

        val colorDurationMs = if (animationsEnabled) {
            if (spec.kind == ChipVisualKind.SYNCED) 320 else 180
        } else {
            0
        }
        val containerColor by animateColorAsState(
            targetValue = targetContainerColor,
            animationSpec = tween(durationMillis = colorDurationMs),
            label = "syncChipContainerColor"
        )
        val contentColor by animateColorAsState(
            targetValue = targetContentColor,
            animationSpec = tween(durationMillis = colorDurationMs),
            label = "syncChipContentColor"
        )

        val continuousRotation = if (heldSyncing && animationsEnabled) {
            val infinite = rememberInfiniteTransition(label = "syncChipContinuousRotate")
            val angle by infinite.animateFloat(
                initialValue = 0f,
                targetValue = 360f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 1000, easing = LinearEasing),
                    repeatMode = RepeatMode.Restart
                ),
                label = "syncIconAngle"
            )
            angle
        } else {
            0f
        }

        val effectiveRotation = when {
            !animationsEnabled -> 0f
            heldSyncing -> continuousRotation
            isPulseRunning -> pulseRotation.value
            else -> 0f
        }
        val effectiveChipScale = if (animationsEnabled && isPulseRunning) {
            pulseScale.value
        } else {
            1f
        }

        val fontScale = maxOf(LocalAppFontScale.current, LocalDensity.current.fontScale).coerceAtLeast(1f)
        val stableMinWidth = (104f * fontScale.coerceAtMost(1.3f)).dp

        Box(
            modifier = Modifier
                .defaultMinSize(minHeight = 48.dp)
                .semantics(mergeDescendants = true) {
                    role = Role.Button
                    contentDescription = spec.label
                },
            contentAlignment = Alignment.Center
        ) {
            Surface(
                onClick = onClick,
                modifier = Modifier.graphicsLayer {
                    scaleX = effectiveChipScale
                    scaleY = effectiveChipScale
                },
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
                    transitionSpec = {
                        if (animationsEnabled) {
                            fadeIn(tween(180)) togetherWith fadeOut(tween(150))
                        } else {
                            EnterTransition.None togetherWith ExitTransition.None
                        }
                    },
                    label = "syncStatusChipContent"
                ) { target ->
                    val rotateTarget = target.kind == ChipVisualKind.SYNCING
                    if (iconOnly) {
                        Box(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = target.icon,
                                contentDescription = null,
                                modifier = Modifier
                                    .size(18.dp)
                                    .graphicsLayer {
                                        rotationZ = if (rotateTarget) effectiveRotation else 0f
                                    }
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .widthIn(min = stableMinWidth, max = 164.dp)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = target.icon,
                                contentDescription = null,
                                modifier = Modifier
                                    .size(15.dp)
                                    .graphicsLayer {
                                        rotationZ = if (rotateTarget) effectiveRotation else 0f
                                    }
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
    status: SyncStatus,
    showActiveSync: Boolean
): ChipSpec {
    if (connection == SyncConnectionState.Offline) {
        return ChipSpec(
            kind = ChipVisualKind.OFFLINE,
            label = stringResource(R.string.sync_chip_offline),
            icon = Icons.Default.CloudOff
        )
    }
    if (showActiveSync) {
        return ChipSpec(
            kind = ChipVisualKind.SYNCING,
            label = stringResource(R.string.sync_chip_syncing),
            icon = Icons.Default.Sync
        )
    }
    return when (status) {
        is SyncStatus.Connecting, is SyncStatus.Syncing -> ChipSpec(
            kind = ChipVisualKind.SYNCING,
            label = stringResource(R.string.sync_chip_syncing),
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

@Preview(name = "Sync Chip - Scale 1.0 @ 320dp", showBackground = true, widthDp = 320, fontScale = 1.0f)
@Preview(name = "Sync Chip - Scale 1.5 @ 320dp", showBackground = true, widthDp = 320, fontScale = 1.5f)
@Preview(name = "Sync Chip - Scale 2.0 @ 320dp", showBackground = true, widthDp = 320, fontScale = 2.0f)
@Composable
private fun PreviewSyncStatusChipMatrix() {
    CashmemoTheme(darkTheme = false) {
        Row(
            modifier = Modifier.padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SyncStatusChip(true, SyncConnectionState.Online, SyncStatus.Synced(100L), {})
            SyncStatusChip(true, SyncConnectionState.Online, SyncStatus.Syncing(3), {})
            SyncStatusChip(true, SyncConnectionState.Offline, SyncStatus.NeedsAttention("Offline"), {})
            SyncStatusChip(true, SyncConnectionState.Online, SyncStatus.Synced(100L), {}, iconOnly = true)
        }
    }
}

@Preview(name = "Sync Chip - Connecting & Attention Narrow", showBackground = true, widthDp = 320)
@Composable
private fun PreviewSyncStatusChipDarkNarrow() {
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
