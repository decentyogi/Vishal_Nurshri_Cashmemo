package com.vishalnursery.cashmemo.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.vishalnursery.cashmemo.R
import com.vishalnursery.cashmemo.domain.sync.CollectionCounts
import com.vishalnursery.cashmemo.domain.sync.ConflictBillInfo
import com.vishalnursery.cashmemo.domain.sync.FirstTimeDryRun
import com.vishalnursery.cashmemo.domain.sync.FirstTimeMode
import com.vishalnursery.cashmemo.domain.sync.FirstTimeSummary
import com.vishalnursery.cashmemo.domain.sync.NumberSeries
import com.vishalnursery.cashmemo.domain.sync.NumberState
import com.vishalnursery.cashmemo.domain.sync.SyncAuthState
import com.vishalnursery.cashmemo.domain.sync.SyncConnectionState
import com.vishalnursery.cashmemo.domain.sync.SyncStatus
import com.vishalnursery.cashmemo.ui.theme.CashmemoTheme
import com.vishalnursery.cashmemo.ui.viewmodel.CentralSyncUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CentralSyncSettingsSection(
    syncState: CentralSyncUiState,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onToggleSyncEnabled: (Boolean) -> Unit,
    onSignIn: (email: String, password: String) -> Unit,
    onSignOut: () -> Unit,
    onSyncNow: () -> Unit,
    onOpenFirstTimeSetup: () -> Unit,
    onOpenConflicts: () -> Unit,
    modifier: Modifier = Modifier
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    // Never retain the password after sign-in completes
    LaunchedEffect(syncState.authState) {
        if (syncState.authState is SyncAuthState.SignedIn && password.isNotEmpty()) {
            password = ""
            passwordVisible = false
        }
    }

    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        label = "centralSyncChevron"
    )
    val summaryText = resolveSectionSummary(syncState)

    Card(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 64.dp)
                    .clickable(onClick = onToggleExpanded)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.CloudSync,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = stringResource(R.string.sync_section_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = summaryText,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (syncState.conflicts.isNotEmpty()) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Icon(
                    imageVector = Icons.Default.ExpandMore,
                    contentDescription = if (expanded) "Collapse" else "Expand",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(24.dp)
                        .rotate(chevronRotation)
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp)
                        .padding(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Master switch
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 56.dp)
                                .clickable { onToggleSyncEnabled(!syncState.syncEnabled) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.sync_share_switch_title),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = stringResource(R.string.sync_share_switch_subtitle),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = syncState.syncEnabled,
                                onCheckedChange = onToggleSyncEnabled
                            )
                        }
                    }

                    AnimatedVisibility(visible = syncState.syncEnabled) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            when (val auth = syncState.authState) {
                                is SyncAuthState.SignedOut,
                                is SyncAuthState.Error -> {
                                    OutlinedTextField(
                                        value = email,
                                        onValueChange = { email = it },
                                        label = { Text(stringResource(R.string.sync_email_label)) },
                                        singleLine = true,
                                        enabled = !syncState.isSigningIn,
                                        shape = RoundedCornerShape(12.dp),
                                        keyboardOptions = KeyboardOptions(
                                            keyboardType = KeyboardType.Email,
                                            imeAction = ImeAction.Next
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    OutlinedTextField(
                                        value = password,
                                        onValueChange = { password = it },
                                        label = { Text(stringResource(R.string.sync_password_label)) },
                                        singleLine = true,
                                        enabled = !syncState.isSigningIn,
                                        shape = RoundedCornerShape(12.dp),
                                        visualTransformation = if (passwordVisible) {
                                            VisualTransformation.None
                                        } else {
                                            PasswordVisualTransformation()
                                        },
                                        keyboardOptions = KeyboardOptions(
                                            keyboardType = KeyboardType.Password,
                                            imeAction = ImeAction.Done
                                        ),
                                        keyboardActions = KeyboardActions(
                                            onDone = {
                                                if (!syncState.isSigningIn && email.isNotBlank() && password.isNotEmpty()) {
                                                    onSignIn(email, password)
                                                }
                                            }
                                        ),
                                        trailingIcon = {
                                            val desc = if (passwordVisible) {
                                                stringResource(R.string.sync_hide_password)
                                            } else {
                                                stringResource(R.string.sync_show_password)
                                            }
                                            IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                                Icon(
                                                    imageVector = if (passwordVisible) {
                                                        Icons.Default.VisibilityOff
                                                    } else {
                                                        Icons.Default.Visibility
                                                    },
                                                    contentDescription = desc
                                                )
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    val inlineError = syncState.signInError
                                        ?: (auth as? SyncAuthState.Error)?.message
                                    AnimatedVisibility(visible = !inlineError.isNullOrBlank()) {
                                        Text(
                                            text = inlineError.orEmpty(),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }

                                    Button(
                                        onClick = { onSignIn(email, password) },
                                        enabled = !syncState.isSigningIn && email.isNotBlank() && password.isNotEmpty(),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                    ) {
                                        if (syncState.isSigningIn) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(18.dp),
                                                strokeWidth = 2.dp,
                                                color = MaterialTheme.colorScheme.onPrimary
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = stringResource(R.string.sync_signing_in),
                                                fontWeight = FontWeight.Bold
                                            )
                                        } else {
                                            Text(
                                                text = stringResource(R.string.sync_sign_in),
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }

                                is SyncAuthState.SignedIn -> {
                                    val isOffline = syncState.connection == SyncConnectionState.Offline
                                    val isAttention = !isOffline && syncState.status is SyncStatus.NeedsAttention
                                    val statusContainer = when {
                                        isAttention -> MaterialTheme.colorScheme.errorContainer
                                        isOffline -> MaterialTheme.colorScheme.surfaceVariant
                                        syncState.status is SyncStatus.Syncing -> MaterialTheme.colorScheme.tertiaryContainer
                                        else -> MaterialTheme.colorScheme.secondaryContainer
                                    }
                                    val statusOnColor = when {
                                        isAttention -> MaterialTheme.colorScheme.onErrorContainer
                                        isOffline -> MaterialTheme.colorScheme.onSurfaceVariant
                                        syncState.status is SyncStatus.Syncing -> MaterialTheme.colorScheme.onTertiaryContainer
                                        else -> MaterialTheme.colorScheme.onSecondaryContainer
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = statusContainer,
                                        contentColor = statusOnColor,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = stringResource(R.string.sync_signed_in_as, auth.email),
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = resolvePlainStatusLine(syncState),
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Text(
                                                    text = stringResource(
                                                        R.string.sync_last_synced_label,
                                                        formatSyncTimestamp(syncState.lastSyncAt)
                                                    ),
                                                    style = MaterialTheme.typography.labelSmall
                                                )
                                                Text(
                                                    text = stringResource(
                                                        R.string.sync_pending_count_label,
                                                        syncState.pendingCount
                                                    ),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = if (syncState.pendingCount > 0) FontWeight.Bold else FontWeight.Normal
                                                )
                                            }
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = onSyncNow,
                                            enabled = !syncState.isManualSyncing,
                                            shape = RoundedCornerShape(12.dp),
                                            contentPadding = PaddingValues(horizontal = 12.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                        ) {
                                            if (syncState.isManualSyncing) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(16.dp),
                                                    strokeWidth = 2.dp,
                                                    color = MaterialTheme.colorScheme.onPrimary
                                                )
                                                Spacer(Modifier.width(6.dp))
                                                Text(
                                                    text = stringResource(R.string.sync_syncing_now),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = Icons.Default.Sync,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(Modifier.width(6.dp))
                                                Text(
                                                    text = stringResource(R.string.sync_now),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }

                                        OutlinedButton(
                                            onClick = onSignOut,
                                            enabled = !syncState.isManualSyncing,
                                            shape = RoundedCornerShape(12.dp),
                                            contentPadding = PaddingValues(horizontal = 12.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                        ) {
                                            Text(
                                                text = stringResource(R.string.sync_sign_out),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    TextButton(
                                        onClick = onOpenFirstTimeSetup,
                                        modifier = Modifier.align(Alignment.End)
                                    ) {
                                        Text(stringResource(R.string.sync_setup_phone_action))
                                    }

                                    AnimatedVisibility(visible = syncState.conflicts.isNotEmpty()) {
                                        Surface(
                                            onClick = onOpenConflicts,
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.errorContainer,
                                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                            border = BorderStroke(
                                                width = 1.dp,
                                                color = MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
                                            ),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .defaultMinSize(minHeight = 52.dp)
                                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Warning,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = stringResource(
                                                            R.string.sync_conflicts_row_title,
                                                            syncState.conflicts.size
                                                        ),
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                    Text(
                                                        text = stringResource(R.string.sync_conflicts_row_subtitle),
                                                        style = MaterialTheme.typography.labelSmall
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FirstTimeSyncSetupBottomSheet(
    syncState: CentralSyncUiState,
    onRetryDryRun: () -> Unit,
    onConfirmSetup: (FirstTimeMode) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        FirstTimeSyncSetupContent(
            syncState = syncState,
            onRetryDryRun = onRetryDryRun,
            onConfirmSetup = onConfirmSetup,
            onDismiss = onDismiss
        )
    }
}

@Composable
fun FirstTimeSyncSetupContent(
    syncState: CentralSyncUiState,
    onRetryDryRun: () -> Unit,
    onConfirmSetup: (FirstTimeMode) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedMode by remember { mutableStateOf(FirstTimeMode.JOIN) }
    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(scrollState)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = stringResource(R.string.sync_setup_title),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = stringResource(R.string.sync_setup_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        val summary = syncState.firstTimeSummary
        AnimatedContent(
            targetState = summary != null,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "setupSuccessTransition"
        ) { hasSummary ->
            if (hasSummary && summary != null) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                modifier = Modifier.size(28.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = summary.message.ifBlank { stringResource(R.string.sync_status_synced) },
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                if (summary.safetySnapshotPath.isNotBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = stringResource(R.string.sync_setup_safety_note),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                        }
                    }

                    Button(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Text(stringResource(R.string.sync_setup_done), fontWeight = FontWeight.Bold)
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // Counts comparison table
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            when {
                                syncState.isLoadingDryRun -> {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 12.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            strokeWidth = 2.dp
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Text(
                                            text = stringResource(R.string.sync_setup_loading),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                syncState.dryRunError != null -> {
                                    Text(
                                        text = syncState.dryRunError,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                    OutlinedButton(
                                        onClick = onRetryDryRun,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Text(stringResource(R.string.sync_setup_retry_check))
                                    }
                                }
                                syncState.dryRun != null -> {
                                    CountsComparisonTable(
                                        local = syncState.dryRun.localCounts,
                                        remote = syncState.dryRun.remoteCounts
                                    )
                                }
                            }
                        }
                    }

                    // Two big mode choice cards
                    SetupChoiceCard(
                        title = stringResource(R.string.sync_setup_choice_upload_title),
                        description = stringResource(R.string.sync_setup_choice_upload_desc),
                        icon = Icons.Default.CloudUpload,
                        selected = selectedMode == FirstTimeMode.UPLOAD_THIS_DEVICE,
                        enabled = !syncState.isRunningFirstTime,
                        onClick = { selectedMode = FirstTimeMode.UPLOAD_THIS_DEVICE }
                    )

                    SetupChoiceCard(
                        title = stringResource(R.string.sync_setup_choice_join_title),
                        description = stringResource(R.string.sync_setup_choice_join_desc),
                        icon = Icons.Default.CloudDownload,
                        selected = selectedMode == FirstTimeMode.JOIN,
                        enabled = !syncState.isRunningFirstTime,
                        onClick = { selectedMode = FirstTimeMode.JOIN }
                    )

                    // Safety backup note
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Backup,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.sync_setup_safety_note),
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }

                    AnimatedVisibility(visible = !syncState.firstTimeError.isNullOrBlank()) {
                        Text(
                            text = syncState.firstTimeError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            enabled = !syncState.isRunningFirstTime,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                        ) {
                            Text(stringResource(R.string.sync_setup_later))
                        }

                        Button(
                            onClick = { onConfirmSetup(selectedMode) },
                            enabled = !syncState.isRunningFirstTime && !syncState.isLoadingDryRun,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1.6f)
                                .heightIn(min = 48.dp)
                        ) {
                            if (syncState.isRunningFirstTime) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.sync_setup_running),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            } else {
                                Text(
                                    text = stringResource(R.string.sync_setup_confirm),
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun CountsComparisonTable(
    local: CollectionCounts,
    remote: CollectionCounts
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = stringResource(R.string.sync_setup_table_type),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1.6f)
            )
            Text(
                text = stringResource(R.string.sync_setup_table_local),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(0.7f)
            )
            Text(
                text = stringResource(R.string.sync_setup_table_cloud),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(0.7f)
            )
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        CountRow(stringResource(R.string.sync_setup_type_bills), local.bills, remote.bills)
        CountRow(stringResource(R.string.sync_setup_type_customers), local.customers, remote.customers)
        CountRow(stringResource(R.string.sync_setup_type_rates), local.plantRates, remote.plantRates)
        CountRow(stringResource(R.string.sync_setup_type_payments), local.payments, remote.payments)
        CountRow(stringResource(R.string.sync_setup_type_notes), local.notes, remote.notes)
        CountRow(stringResource(R.string.sync_setup_type_todos), local.todos, remote.todos)
    }
}

@Composable
private fun CountRow(label: String, localCount: Int, remoteCount: Int) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1.6f)
        )
        Text(
            text = localCount.toString(),
            style = MaterialTheme.typography.bodySmall,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(0.7f)
        )
        Text(
            text = remoteCount.toString(),
            style = MaterialTheme.typography.bodySmall,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(0.7f)
        )
    }
}

@Composable
private fun SetupChoiceCard(
    title: String,
    description: String,
    icon: ImageVector,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val containerColor = if (selected) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surface
    }
    val borderColor = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }

    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(12.dp),
        color = containerColor,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentDescription = title }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 64.dp)
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            RadioButton(selected = selected, onClick = null)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConflictsListBottomSheet(
    conflicts: List<ConflictBillInfo>,
    onSelectConflict: (ConflictBillInfo) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(R.string.sync_conflicts_sheet_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.error
            )

            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(conflicts, key = { it.billId }) { conflict ->
                    Surface(
                        onClick = { onSelectConflict(conflict) },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 56.dp)
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "#${conflict.memoNumber} • ${conflict.customerName.ifBlank { stringResource(R.string.sync_unknown_customer) }}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val ownerLine = if (conflict.otherCustomerName.isNotBlank() || conflict.otherDate.isNotBlank()) {
                                    stringResource(
                                        R.string.sync_duplicate_other_bill,
                                        conflict.otherCustomerName.ifBlank { stringResource(R.string.sync_unknown_customer) },
                                        conflict.otherDate
                                    )
                                } else {
                                    conflict.date
                                }
                                Text(
                                    text = ownerLine,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = stringResource(R.string.sync_duplicate_change_number),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun resolveSectionSummary(state: CentralSyncUiState): String {
    if (!state.syncEnabled) return stringResource(R.string.sync_section_summary_off)
    if (state.authState !is SyncAuthState.SignedIn) {
        return stringResource(R.string.sync_section_summary_signed_out)
    }
    return resolvePlainStatusLine(state)
}

@Composable
private fun resolvePlainStatusLine(state: CentralSyncUiState): String {
    if (!state.syncEnabled) return stringResource(R.string.sync_status_off)
    if (state.connection == SyncConnectionState.Offline) {
        return stringResource(R.string.sync_status_offline)
    }
    return when (val s = state.status) {
        is SyncStatus.Off -> stringResource(R.string.sync_status_off)
        is SyncStatus.Connecting -> stringResource(R.string.sync_status_connecting)
        is SyncStatus.Synced -> stringResource(R.string.sync_status_synced)
        is SyncStatus.Syncing -> stringResource(R.string.sync_status_syncing, s.pendingCount)
        is SyncStatus.NeedsAttention -> stringResource(R.string.sync_status_needs_attention, s.reason)
    }
}

@Composable
private fun formatSyncTimestamp(epochMs: Long): String {
    if (epochMs <= 0L) return stringResource(R.string.sync_last_synced_never)
    val diff = System.currentTimeMillis() - epochMs
    if (diff in 0L until 60_000L) return stringResource(R.string.sync_last_synced_just_now)
    val formatter = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }
    return formatter.format(Date(epochMs))
}

@Preview(name = "Central Sync - Signed Out Light", showBackground = true)
@Composable
private fun PreviewCentralSyncSignedOutLight() {
    CashmemoTheme(darkTheme = false) {
        CentralSyncSettingsSection(
            syncState = CentralSyncUiState(
                syncEnabled = true,
                authState = SyncAuthState.Error("Incorrect email or password.")
            ),
            expanded = true,
            onToggleExpanded = {},
            onToggleSyncEnabled = {},
            onSignIn = { _, _ -> },
            onSignOut = {},
            onSyncNow = {},
            onOpenFirstTimeSetup = {},
            onOpenConflicts = {},
            modifier = Modifier.padding(12.dp)
        )
    }
}

@Preview(name = "Central Sync - Signed In Dark Long Email", showBackground = true, widthDp = 340)
@Composable
private fun PreviewCentralSyncSignedInDarkSmall() {
    CashmemoTheme(darkTheme = true) {
        Surface(color = MaterialTheme.colorScheme.background) {
            CentralSyncSettingsSection(
                syncState = CentralSyncUiState(
                    syncEnabled = true,
                    authState = SyncAuthState.SignedIn("very.long.shop.owner.account@exampledomain.com"),
                    connection = SyncConnectionState.Online,
                    status = SyncStatus.Synced(System.currentTimeMillis() - 120_000L),
                    pendingCount = 2,
                    lastSyncAt = System.currentTimeMillis() - 120_000L,
                    conflicts = listOf(
                        ConflictBillInfo(
                            billId = "b1",
                            memoNumber = "1020",
                            series = NumberSeries.CASH,
                            customerName = "Long Customer Name",
                            date = "29/11/2026",
                            grandTotal = 1200.0,
                            numberState = NumberState.CONFLICT,
                            claimedBy = "dev_other",
                            suggestedNumber = 1021L
                        )
                    )
                ),
                expanded = true,
                onToggleExpanded = {},
                onToggleSyncEnabled = {},
                onSignIn = { _, _ -> },
                onSignOut = {},
                onSyncNow = {},
                onOpenFirstTimeSetup = {},
                onOpenConflicts = {},
                modifier = Modifier.padding(12.dp)
            )
        }
    }
}

@Preview(name = "First-Time Setup Content Light", showBackground = true, widthDp = 360)
@Composable
private fun PreviewFirstTimeSetupLight() {
    CashmemoTheme(darkTheme = false) {
        FirstTimeSyncSetupContent(
            syncState = CentralSyncUiState(
                syncEnabled = true,
                dryRun = FirstTimeDryRun(
                    localCounts = CollectionCounts(bills = 42, customers = 18, plantRates = 120, payments = 9, notes = 4, todos = 3),
                    remoteCounts = CollectionCounts(bills = 105, customers = 30, plantRates = 120, payments = 22, notes = 6, todos = 5)
                )
            ),
            onRetryDryRun = {},
            onConfirmSetup = {},
            onDismiss = {}
        )
    }
}

@Preview(name = "First-Time Setup Success Dark", showBackground = true, widthDp = 340)
@Composable
private fun PreviewFirstTimeSetupSuccessDark() {
    CashmemoTheme(darkTheme = true) {
        Surface(color = MaterialTheme.colorScheme.surface) {
            FirstTimeSyncSetupContent(
                syncState = CentralSyncUiState(
                    syncEnabled = true,
                    firstTimeSummary = FirstTimeSummary(
                        mode = FirstTimeMode.JOIN,
                        downloadedCount = 140,
                        safetySnapshotPath = "/files/backups/snapshot.json",
                        message = "Joined shop sync safely."
                    )
                ),
                onRetryDryRun = {},
                onConfirmSetup = {},
                onDismiss = {}
            )
        }
    }
}
