@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.vishalnursery.cashmemo.ui.components

import androidx.annotation.Keep
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vishalnursery.cashmemo.domain.model.BillExportLayout
import com.vishalnursery.cashmemo.domain.model.BusinessSettings
import com.vishalnursery.cashmemo.domain.model.CashMemo
import com.vishalnursery.cashmemo.domain.util.BillPagination
import com.vishalnursery.cashmemo.ui.theme.CashmemoTheme
import com.vishalnursery.cashmemo.ui.theme.CompactTokens
import com.vishalnursery.cashmemo.ui.theme.NurseryColors
import com.vishalnursery.cashmemo.ui.theme.rememberAnimationsEnabled

enum class PageSetupExportAction(val primaryButtonLabel: String) {
    PRINT("Print"),
    SHARE_PDF("Share PDF"),
    SHARE_JPEG("Share JPEG")
}

@Keep
data class SavedPageSetupPayload(
    val actionName: String,
    val memoJson: String,
    val settingsJson: String,
    val chosenPerPage: Int,
    val rememberAsDefault: Boolean
)

fun shouldPromptPageSetup(memo: CashMemo, settings: BusinessSettings): Boolean {
    if (!settings.askItemsPerPageOnExport) return false
    val effective = BillPagination.effectivePerPage(settings.billExportLayout, settings.itemsPerPage)
    return BillPagination.pageCount(memo.items.size, effective) > 1
}

fun commitPerPageInput(rawText: String, fallback: Int): Int {
    val parsed = rawText.trim().toIntOrNull()
    return BillPagination.clamp(parsed ?: fallback)
}

@Composable
fun ItemsPerPageStepper(
    value: Int,
    textValue: String,
    onTextValueChange: (String) -> Unit,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val clamped = BillPagination.clamp(value)
    val focusManager = LocalFocusManager.current

    fun commitTextField() {
        val committed = commitPerPageInput(textValue, clamped)
        onTextValueChange(committed.toString())
        if (committed != clamped) {
            onValueChange(committed)
        }
    }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        OutlinedIconButton(
            onClick = {
                val next = BillPagination.clamp(clamped - 1)
                onTextValueChange(next.toString())
                onValueChange(next)
            },
            enabled = clamped > BillPagination.MIN_ITEMS_PER_PAGE,
            modifier = Modifier
                .size(48.dp)
                .semantics { contentDescription = "Decrease Items Per Page" }
        ) {
            Icon(
                imageVector = Icons.Default.Remove,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
        }

        CompactTextField(
            value = textValue,
            onValueChange = { raw ->
                val digitsOnly = raw.filter { it.isDigit() }.take(3)
                onTextValueChange(digitsOnly)
                val parsed = digitsOnly.toIntOrNull()
                if (parsed != null && parsed in BillPagination.MIN_ITEMS_PER_PAGE..BillPagination.MAX_ITEMS_PER_PAGE) {
                    if (parsed != clamped) {
                        onValueChange(parsed)
                    }
                }
            },
            singleLine = true,
            textStyle = MaterialTheme.typography.titleSmall.copy(
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                color = NurseryColors.InkDark,
                textAlign = TextAlign.Center
            ),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Number,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(
                onDone = {
                    commitTextField()
                    focusManager.clearFocus()
                }
            ),
            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
            modifier = Modifier
                .widthIn(min = 64.dp, max = 78.dp)
                .heightIn(min = 48.dp)
                .onFocusChanged { focusState ->
                    if (!focusState.isFocused) {
                        val normalized = commitPerPageInput(textValue, clamped)
                        if (textValue != normalized.toString()) {
                            onTextValueChange(normalized.toString())
                        }
                        if (normalized != clamped) {
                            onValueChange(normalized)
                        }
                    }
                }
                .semantics { contentDescription = "Items Per Page Value" }
        )

        OutlinedIconButton(
            onClick = {
                val next = BillPagination.clamp(clamped + 1)
                onTextValueChange(next.toString())
                onValueChange(next)
            },
            enabled = clamped < BillPagination.MAX_ITEMS_PER_PAGE,
            modifier = Modifier
                .size(48.dp)
                .semantics { contentDescription = "Increase Items Per Page" }
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PageSetupBottomSheet(
    action: PageSetupExportAction,
    itemCount: Int,
    layout: BillExportLayout,
    initialPerPage: Int,
    onChosenPerPageChanged: (Int) -> Unit,
    rememberAsDefault: Boolean,
    onRememberAsDefaultChanged: (Boolean) -> Unit,
    onConfirm: (chosenPerPage: Int, rememberAsDefault: Boolean) -> Unit,
    onCancel: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onCancel,
        sheetState = sheetState,
        containerColor = NurseryColors.PaperSurface,
        contentColor = NurseryColors.DarkInk
    ) {
        PageSetupBottomSheetContent(
            action = action,
            itemCount = itemCount,
            layout = layout,
            initialPerPage = initialPerPage,
            onChosenPerPageChanged = onChosenPerPageChanged,
            rememberAsDefault = rememberAsDefault,
            onRememberAsDefaultChanged = onRememberAsDefaultChanged,
            onConfirm = onConfirm,
            onCancel = onCancel
        )
    }
}

@Composable
fun PageSetupBottomSheetContent(
    action: PageSetupExportAction,
    itemCount: Int,
    layout: BillExportLayout,
    initialPerPage: Int,
    onChosenPerPageChanged: (Int) -> Unit = {},
    rememberAsDefault: Boolean = false,
    onRememberAsDefaultChanged: (Boolean) -> Unit = {},
    onConfirm: (chosenPerPage: Int, rememberAsDefault: Boolean) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val animationsEnabled = rememberAnimationsEnabled()
    var chosenPerPage by rememberSaveable { mutableIntStateOf(BillPagination.clamp(initialPerPage)) }
    var textValue by rememberSaveable { mutableStateOf(chosenPerPage.toString()) }
    var rememberChecked by rememberSaveable { mutableStateOf(rememberAsDefault) }
    var submitted by remember { mutableStateOf(false) }

    LaunchedEffect(chosenPerPage) {
        onChosenPerPageChanged(chosenPerPage)
    }

    val effectiveForPreview = commitPerPageInput(textValue, chosenPerPage)
    val summaryLine = BillPagination.formatSummaryLine(itemCount, effectiveForPreview)
    val suggestion = BillPagination.suggestFewerPages(itemCount, effectiveForPreview, layout)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Description,
                contentDescription = null,
                tint = NurseryColors.Maroon
            )
            Text(
                text = "Page Setup",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = NurseryColors.Maroon
            )
        }

        Surface(
            shape = RoundedCornerShape(CompactTokens.CardCornerRadius),
            color = NurseryColors.CreamBackground,
            border = BorderStroke(1.dp, NurseryColors.OutlineSoft),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ScaleSafeSplitRow(
                    leading = {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "Items Per Page",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = NurseryColors.DarkInk
                            )
                            Text(
                                text = summaryLine,
                                style = MaterialTheme.typography.labelMedium,
                                color = NurseryColors.MutedInk
                            )
                        }
                    },
                    trailing = {
                        ItemsPerPageStepper(
                            value = chosenPerPage,
                            textValue = textValue,
                            onTextValueChange = { textValue = it },
                            onValueChange = { chosenPerPage = it }
                        )
                    }
                )

                AnimatedVisibility(
                    visible = suggestion != null,
                    enter = if (animationsEnabled) expandVertically() + fadeIn() else EnterTransition.None,
                    exit = if (animationsEnabled) shrinkVertically() + fadeOut() else ExitTransition.None
                ) {
                    suggestion?.let { sug ->
                        FilterChip(
                            selected = false,
                            onClick = {
                                chosenPerPage = sug.perPage
                                textValue = sug.perPage.toString()
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.AutoFixHigh,
                                    contentDescription = null,
                                    tint = NurseryColors.BotanicalGreen,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = "Fit In ${sug.pageCount} Pages",
                                    fontWeight = FontWeight.SemiBold,
                                    color = NurseryColors.BotanicalGreen
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = NurseryColors.BotanicalGreenLight
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = false,
                                borderColor = NurseryColors.BotanicalGreen.copy(alpha = 0.35f)
                            ),
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .toggleable(
                    value = rememberChecked,
                    role = Role.Checkbox,
                    onValueChange = {
                        rememberChecked = it
                        onRememberAsDefaultChanged(it)
                    }
                )
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = rememberChecked,
                onCheckedChange = null,
                colors = CheckboxDefaults.colors(
                    checkedColor = NurseryColors.Maroon,
                    uncheckedColor = NurseryColors.MutedInk
                )
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Remember As Default",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = NurseryColors.DarkInk
            )
        }

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onCancel,
                enabled = !submitted,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minWidth = 110.dp)
                    .heightIn(min = 48.dp)
            ) {
                Text("Cancel", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Button(
                onClick = {
                    if (submitted) return@Button
                    submitted = true
                    val committed = commitPerPageInput(textValue, chosenPerPage)
                    chosenPerPage = committed
                    textValue = committed.toString()
                    onConfirm(committed, rememberChecked)
                },
                enabled = !submitted,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = NurseryColors.Maroon),
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minWidth = 120.dp)
                    .heightIn(min = 48.dp)
            ) {
                Text(action.primaryButtonLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Preview(name = "Page Setup 360dp 1.0x", showBackground = true, widthDp = 360, fontScale = 1.0f)
@Preview(name = "Page Setup 320dp 1.5x", showBackground = true, widthDp = 320, fontScale = 1.5f)
@Preview(name = "Page Setup 320dp 2.0x", showBackground = true, widthDp = 320, fontScale = 2.0f)
@Composable
private fun PreviewPageSetupBottomSheet() {
    CashmemoTheme {
        Surface(color = NurseryColors.PaperSurface) {
            PageSetupBottomSheetContent(
                action = PageSetupExportAction.SHARE_PDF,
                itemCount = 32,
                layout = BillExportLayout.CLASSIC_NURSERY,
                initialPerPage = 15,
                onConfirm = { _, _ -> },
                onCancel = {}
            )
        }
    }
}
