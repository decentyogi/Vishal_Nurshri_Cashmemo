package com.vishalnursery.cashmemo.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.vishalnursery.cashmemo.R
import com.vishalnursery.cashmemo.domain.sync.BillSyncBadge
import com.vishalnursery.cashmemo.domain.sync.ConflictBillInfo
import com.vishalnursery.cashmemo.domain.sync.ConflictingBillOwner
import com.vishalnursery.cashmemo.domain.sync.NumberSeries
import com.vishalnursery.cashmemo.domain.sync.NumberState
import com.vishalnursery.cashmemo.ui.theme.CashmemoTheme
import com.vishalnursery.cashmemo.ui.viewmodel.OfflineSharePrompt
import com.vishalnursery.cashmemo.ui.viewmodel.RemoteEditorBanner
import com.vishalnursery.cashmemo.ui.viewmodel.SaveRetryPrompt
import com.vishalnursery.cashmemo.ui.viewmodel.TakenNumberPrompt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MemoNumberSyncStatusRow(
    liveNextNumber: Long,
    isNewMemo: Boolean,
    isFollowingLive: Boolean,
    isOffline: Boolean,
    isUnconfirmedBill: Boolean,
    takenHint: ConflictingBillOwner?,
    onSnapToLiveNumber: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (isNewMemo) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (isFollowingLive) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    contentColor = if (isFollowingLive) {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.clickable(enabled = !isFollowingLive, onClick = onSnapToLiveNumber)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Sync,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = stringResource(R.string.sync_next_free_live, liveNextNumber),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (isOffline || isUnconfirmedBill) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.CloudOff,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = stringResource(R.string.sync_not_confirmed_offline),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        AnimatedVisibility(visible = takenHint != null) {
            takenHint?.let { hint ->
                val ownerLabel = hint.customerName.ifBlank {
                    stringResource(R.string.sync_unknown_customer)
                }
                Text(
                    text = stringResource(
                        R.string.sync_typed_number_taken_hint,
                        hint.memoNumber,
                        ownerLabel
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun RemoteMemoChangedBanner(
    banner: RemoteEditorBanner?,
    onLoadRemote: () -> Unit,
    onKeepMine: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = banner != null,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        banner?.let { active ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (active.isDeleted) {
                            stringResource(R.string.sync_remote_banner_deleted)
                        } else {
                            stringResource(R.string.sync_remote_banner_changed)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = onKeepMine,
                            modifier = Modifier.heightIn(min = 40.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.sync_remote_banner_keep),
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        if (!active.isDeleted) {
                            Spacer(Modifier.width(8.dp))
                            Button(
                                onClick = onLoadRemote,
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.heightIn(min = 40.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.sync_remote_banner_load),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TakenNumberDialog(
    prompt: TakenNumberPrompt,
    onUseSuggestion: () -> Unit,
    onPickAnother: () -> Unit
) {
    val ownerText = buildString {
        append(prompt.ownerName.ifBlank { stringResource(R.string.sync_unknown_customer) })
        if (prompt.ownerDate.isNotBlank()) {
            append(" • ")
            append(prompt.ownerDate)
        }
    }
    AlertDialog(
        onDismissRequest = onPickAnother,
        title = {
            Text(
                text = stringResource(R.string.sync_taken_dialog_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Text(
                text = stringResource(
                    R.string.sync_taken_dialog_body,
                    prompt.requestedNumber,
                    ownerText
                ),
                style = MaterialTheme.typography.bodyMedium
            )
        },
        confirmButton = {
            Button(onClick = onUseSuggestion) {
                Text(stringResource(R.string.sync_taken_use_suggestion, prompt.suggestedNumber))
            }
        },
        dismissButton = {
            TextButton(onClick = onPickAnother) {
                Text(stringResource(R.string.sync_taken_pick_another))
            }
        }
    )
}

@Composable
fun OfflineShareConfirmDialog(
    prompt: OfflineSharePrompt,
    onShareAnyway: () -> Unit,
    onWait: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onWait,
        title = {
            Text(
                text = stringResource(R.string.sync_offline_share_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Text(
                text = stringResource(R.string.sync_offline_share_body),
                style = MaterialTheme.typography.bodyMedium
            )
        },
        confirmButton = {
            Button(onClick = onShareAnyway) {
                Text(stringResource(R.string.sync_offline_share_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onWait) {
                Text(stringResource(R.string.sync_offline_share_wait))
            }
        }
    )
}

@Composable
fun SaveRetryDialog(
    prompt: SaveRetryPrompt,
    onRetry: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.sync_save_failed_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Text(
                text = prompt.message,
                style = MaterialTheme.typography.bodyMedium
            )
        },
        confirmButton = {
            Button(onClick = onRetry) {
                Text(stringResource(R.string.sync_retry))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.sync_cancel))
            }
        }
    )
}

@Composable
fun HistorySyncBadge(
    badge: BillSyncBadge,
    onDuplicateClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val label = when (badge) {
        BillSyncBadge.PENDING -> stringResource(R.string.sync_badge_pending)
        BillSyncBadge.SYNCED -> stringResource(R.string.sync_badge_synced)
        BillSyncBadge.DUPLICATE -> stringResource(R.string.sync_badge_duplicate)
    }
    val icon = when (badge) {
        BillSyncBadge.PENDING -> Icons.Default.Schedule
        BillSyncBadge.SYNCED -> Icons.Default.Check
        BillSyncBadge.DUPLICATE -> Icons.Default.Warning
    }
    val containerColor = when (badge) {
        BillSyncBadge.PENDING -> MaterialTheme.colorScheme.surfaceVariant
        BillSyncBadge.SYNCED -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
        BillSyncBadge.DUPLICATE -> MaterialTheme.colorScheme.errorContainer
    }
    val contentColor = when (badge) {
        BillSyncBadge.PENDING -> MaterialTheme.colorScheme.onSurfaceVariant
        BillSyncBadge.SYNCED -> MaterialTheme.colorScheme.onSecondaryContainer
        BillSyncBadge.DUPLICATE -> MaterialTheme.colorScheme.onErrorContainer
    }

    val clickableModifier = if (badge == BillSyncBadge.DUPLICATE) {
        modifier.clickable(onClick = onDuplicateClick)
    } else {
        modifier
    }

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = containerColor,
        contentColor = contentColor,
        modifier = clickableModifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (badge == BillSyncBadge.DUPLICATE) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DuplicateNumberBottomSheet(
    conflict: ConflictBillInfo,
    onChangeNumber: (Long) -> Unit,
    onKeepAsIs: () -> Unit,
    onDismiss: () -> Unit
) {
    var showNumberPicker by remember { mutableStateOf(false) }

    if (showNumberPicker) {
        PickNewNumberDialog(
            suggestedNumber = conflict.suggestedNumber,
            onConfirm = { chosen ->
                showNumberPicker = false
                onChangeNumber(chosen)
            },
            onDismiss = { showNumberPicker = false }
        )
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        DuplicateNumberSheetContent(
            conflict = conflict,
            onOpenNumberPicker = { showNumberPicker = true },
            onKeepAsIs = onKeepAsIs
        )
    }
}

@Composable
fun DuplicateNumberSheetContent(
    conflict: ConflictBillInfo,
    onOpenNumberPicker: () -> Unit,
    onKeepAsIs: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error
            )
            Text(
                text = stringResource(R.string.sync_duplicate_sheet_title, conflict.memoNumber),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f),
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = stringResource(R.string.sync_duplicate_owner_label),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold
                )
                if (conflict.otherCustomerName.isNotBlank() || conflict.otherDate.isNotBlank()) {
                    Text(
                        text = stringResource(
                            R.string.sync_duplicate_other_bill,
                            conflict.otherCustomerName.ifBlank { stringResource(R.string.sync_unknown_customer) },
                            conflict.otherDate
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                val deviceLabel = if (conflict.claimedBy.isNotBlank()) {
                    stringResource(R.string.sync_duplicate_owner_device, conflict.claimedBy.take(14))
                } else {
                    stringResource(R.string.sync_duplicate_owner_unknown)
                }
                Text(
                    text = deviceLabel,
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onKeepAsIs,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
            ) {
                Text(
                    text = stringResource(R.string.sync_duplicate_keep_as_is),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Button(
                onClick = onOpenNumberPicker,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier
                    .weight(1.3f)
                    .heightIn(min = 48.dp)
            ) {
                Text(
                    text = stringResource(R.string.sync_duplicate_change_number),
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun PickNewNumberDialog(
    suggestedNumber: Long,
    onConfirm: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    var input by remember(suggestedNumber) { mutableStateOf(suggestedNumber.toString()) }
    val parsed = input.filter { it.isDigit() }.toLongOrNull()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.sync_number_picker_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            OutlinedTextField(
                value = input,
                onValueChange = { raw -> input = raw.filter { it.isDigit() } },
                label = { Text(stringResource(R.string.sync_number_picker_label, suggestedNumber)) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = { parsed?.let(onConfirm) },
                enabled = parsed != null && parsed > 0L
            ) {
                Text(stringResource(R.string.sync_number_picker_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.sync_cancel))
            }
        }
    )
}

@Preview(name = "Editor Sync Row & Banner Light", showBackground = true, widthDp = 360)
@Composable
private fun PreviewEditorSyncLight() {
    CashmemoTheme(darkTheme = false) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            RemoteMemoChangedBanner(
                banner = RemoteEditorBanner("b1", isDeleted = false),
                onLoadRemote = {},
                onKeepMine = {}
            )
            MemoNumberSyncStatusRow(
                liveNextNumber = 1018L,
                isNewMemo = true,
                isFollowingLive = true,
                isOffline = true,
                isUnconfirmedBill = false,
                takenHint = ConflictingBillOwner(
                    billId = "b2",
                    memoNumber = "1020",
                    series = NumberSeries.CASH,
                    customerName = "Very Long Customer Name For Ellipsis Verification",
                    date = "29/11/2026"
                ),
                onSnapToLiveNumber = {}
            )
        }
    }
}

@Preview(name = "History Badges & Duplicate Sheet Dark Small", showBackground = true, widthDp = 320)
@Composable
private fun PreviewDuplicateSheetDarkSmall() {
    CashmemoTheme(darkTheme = true) {
        Surface(color = MaterialTheme.colorScheme.surface) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    HistorySyncBadge(BillSyncBadge.SYNCED, {})
                    HistorySyncBadge(BillSyncBadge.PENDING, {})
                    HistorySyncBadge(BillSyncBadge.DUPLICATE, {})
                }
                DuplicateNumberSheetContent(
                    conflict = ConflictBillInfo(
                        billId = "b_dup",
                        memoNumber = "1020",
                        series = NumberSeries.CASH,
                        customerName = "Current Bill Customer",
                        date = "29/11/2026",
                        grandTotal = 2500.0,
                        numberState = NumberState.CONFLICT,
                        claimedBy = "dev_abc123456",
                        suggestedNumber = 1021L,
                        otherCustomerName = "Very Long Previous Buyer Full Name Example",
                        otherDate = "28/11/2026"
                    ),
                    onOpenNumberPicker = {},
                    onKeepAsIs = {}
                )
            }
        }
    }
}
