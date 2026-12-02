@file:OptIn(
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class
)

package com.vishalnursery.cashmemo.ui.components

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.vishalnursery.cashmemo.R
import com.vishalnursery.cashmemo.domain.model.AppearanceFonts
import com.vishalnursery.cashmemo.domain.model.AppearanceSettings
import com.vishalnursery.cashmemo.domain.model.BundledFontInfo
import com.vishalnursery.cashmemo.domain.model.FontCatalogEntry
import com.vishalnursery.cashmemo.domain.model.FontCategory
import com.vishalnursery.cashmemo.domain.model.FontDownloadState
import com.vishalnursery.cashmemo.domain.model.FontPickerFilter
import com.vishalnursery.cashmemo.ui.theme.CashmemoTheme
import com.vishalnursery.cashmemo.ui.theme.FontDescriptor
import com.vishalnursery.cashmemo.ui.theme.FontRegistry
import com.vishalnursery.cashmemo.ui.theme.NurseryColors
import java.util.Locale

@Composable
fun FontPickerDialog(
    appearance: AppearanceSettings,
    activeDescriptor: FontDescriptor?,
    catalogEntries: List<FontCatalogEntry>,
    downloadedFontIds: Set<String>,
    downloadStates: Map<String, FontDownloadState>,
    downloadedStats: Pair<Int, Long>,
    isOnline: Boolean,
    resolveDownloadedDescriptor: (String) -> FontDescriptor?,
    onSelectBuiltInOrCustom: (String) -> Unit,
    onSelectOrDownloadCatalog: (FontCatalogEntry) -> Unit,
    onRetryDownload: (FontCatalogEntry) -> Unit,
    onCancelDownload: (String) -> Unit,
    onDeleteDownloadedFont: (String) -> Unit,
    onDeleteAllDownloadedFonts: () -> Unit,
    onPickCustomFont: () -> Unit,
    onRemoveCustomFont: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        FontPickerDialogContent(
            appearance = appearance,
            activeDescriptor = activeDescriptor,
            catalogEntries = catalogEntries,
            downloadedFontIds = downloadedFontIds,
            downloadStates = downloadStates,
            downloadedStats = downloadedStats,
            isOnline = isOnline,
            resolveDownloadedDescriptor = resolveDownloadedDescriptor,
            onSelectBuiltInOrCustom = onSelectBuiltInOrCustom,
            onSelectOrDownloadCatalog = onSelectOrDownloadCatalog,
            onRetryDownload = onRetryDownload,
            onCancelDownload = onCancelDownload,
            onDeleteDownloadedFont = onDeleteDownloadedFont,
            onDeleteAllDownloadedFonts = onDeleteAllDownloadedFonts,
            onPickCustomFont = onPickCustomFont,
            onRemoveCustomFont = onRemoveCustomFont,
            onDismiss = onDismiss
        )
    }
}

@Composable
fun FontPickerDialogContent(
    appearance: AppearanceSettings,
    activeDescriptor: FontDescriptor?,
    catalogEntries: List<FontCatalogEntry>,
    downloadedFontIds: Set<String>,
    downloadStates: Map<String, FontDownloadState>,
    downloadedStats: Pair<Int, Long>,
    isOnline: Boolean,
    resolveDownloadedDescriptor: (String) -> FontDescriptor?,
    onSelectBuiltInOrCustom: (String) -> Unit,
    onSelectOrDownloadCatalog: (FontCatalogEntry) -> Unit,
    onRetryDownload: (FontCatalogEntry) -> Unit,
    onCancelDownload: (String) -> Unit,
    onDeleteDownloadedFont: (String) -> Unit,
    onDeleteAllDownloadedFonts: () -> Unit,
    onPickCustomFont: () -> Unit,
    onRemoveCustomFont: () -> Unit,
    onDismiss: () -> Unit
) {
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedFilterName by rememberSaveable { mutableStateOf(FontPickerFilter.ALL.name) }
    var confirmDeleteAll by rememberSaveable { mutableStateOf(false) }

    val activeFilter = FontPickerFilter.entries.firstOrNull { it.name == selectedFilterName }
        ?: FontPickerFilter.ALL
    val q = searchQuery.trim().lowercase(Locale.US)

    val hasCustom = appearance.customFontFileName.isNotBlank() &&
        (appearance.fontId == AppearanceFonts.CUSTOM_ID && activeDescriptor != null ||
            resolveDownloadedDescriptor(AppearanceFonts.CUSTOM_ID) != null)

    val showCustomRow = (activeFilter == FontPickerFilter.ALL ||
        activeFilter == FontPickerFilter.DOWNLOADED ||
        (activeFilter == FontPickerFilter.HINDI && hasCustom && appearance.customFontHasDevanagari)) &&
        (q.isBlank() ||
            "custom".contains(q) ||
            appearance.customFontFileName.lowercase(Locale.US).contains(q))

    val filteredIncluded = remember(q, activeFilter) {
        AppearanceFonts.INCLUDED.filter { info ->
            val filterMatch = when (activeFilter) {
                FontPickerFilter.ALL -> true
                FontPickerFilter.DOWNLOADED -> false
                FontPickerFilter.HINDI -> info.hasDevanagari
                FontPickerFilter.SANS_SERIF -> info.category == FontCategory.SANS_SERIF
                FontPickerFilter.SERIF -> info.category == FontCategory.SERIF
                FontPickerFilter.DISPLAY -> info.category == FontCategory.DISPLAY
                FontPickerFilter.HANDWRITING -> info.category == FontCategory.HANDWRITING
                FontPickerFilter.MONOSPACE -> info.category == FontCategory.MONOSPACE
            }
            val queryMatch = q.isBlank() ||
                info.family.lowercase(Locale.US).contains(q) ||
                info.category.label.lowercase(Locale.US).contains(q)
            filterMatch && queryMatch
        }
    }

    val filteredCatalog = remember(catalogEntries, q, activeFilter, downloadedFontIds) {
        catalogEntries.filter { entry ->
            val filterMatch = when (activeFilter) {
                FontPickerFilter.ALL -> true
                FontPickerFilter.DOWNLOADED -> entry.id in downloadedFontIds
                FontPickerFilter.HINDI -> entry.hasDevanagari
                FontPickerFilter.SANS_SERIF -> entry.parsedCategory == FontCategory.SANS_SERIF
                FontPickerFilter.SERIF -> entry.parsedCategory == FontCategory.SERIF
                FontPickerFilter.DISPLAY -> entry.parsedCategory == FontCategory.DISPLAY
                FontPickerFilter.HANDWRITING -> entry.parsedCategory == FontCategory.HANDWRITING
                FontPickerFilter.MONOSPACE -> entry.parsedCategory == FontCategory.MONOSPACE
            }
            val queryMatch = q.isBlank() ||
                entry.family.lowercase(Locale.US).contains(q) ||
                entry.parsedCategory.label.lowercase(Locale.US).contains(q) ||
                entry.license.lowercase(Locale.US).contains(q)
            filterMatch && queryMatch
        }
    }

    if (confirmDeleteAll) {
        AlertDialog(
            onDismissRequest = { confirmDeleteAll = false },
            title = { Text("Delete All Downloaded Fonts?", fontWeight = FontWeight.Bold) },
            text = {
                Text("This will remove all downloaded font files stored on this device. Bundled fonts stay intact.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDeleteAll = false
                        onDeleteAllDownloadedFonts()
                    }
                ) {
                    Text("Delete All", color = NurseryColors.DueRed, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteAll = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    Scaffold(
        containerColor = NurseryColors.CreamBackground,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.font_picker_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = NurseryColors.PaperSurface,
                    titleContentColor = NurseryColors.InkDark
                )
            )
        },
        bottomBar = {
            FontPickerFooter(
                downloadedCount = downloadedStats.first,
                downloadedBytes = downloadedStats.second,
                onDeleteAllClick = { confirmDeleteAll = true }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (!isOnline) {
                Surface(
                    color = NurseryColors.WarningSoft,
                    border = BorderStroke(1.dp, NurseryColors.DueRed.copy(alpha = 0.25f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.WifiOff,
                            contentDescription = null,
                            tint = NurseryColors.WarningHeader,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.font_picker_offline_banner),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = NurseryColors.WarningHeader
                        )
                    }
                }
            }

            CompactSearchBar(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                placeholder = "Search fonts...",
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            )

            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(FontPickerFilter.entries, key = { it.name }) { filter ->
                    CompactChip(
                        label = filter.label,
                        selected = activeFilter == filter,
                        onClick = { selectedFilterName = filter.name }
                    )
                }
            }

            HorizontalDivider(color = NurseryColors.OutlineSoft)

            OverscrollLazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (showCustomRow) {
                    item(key = "custom_font_row") {
                        val customDescriptor = if (appearance.fontId == AppearanceFonts.CUSTOM_ID) {
                            activeDescriptor ?: resolveDownloadedDescriptor(AppearanceFonts.CUSTOM_ID)
                        } else {
                            resolveDownloadedDescriptor(AppearanceFonts.CUSTOM_ID)
                        }
                        CustomFontFileCard(
                            appearance = appearance,
                            hasCustom = hasCustom,
                            customDescriptor = customDescriptor,
                            selected = appearance.fontId == AppearanceFonts.CUSTOM_ID && hasCustom,
                            onApply = {
                                if (hasCustom) {
                                    onSelectBuiltInOrCustom(AppearanceFonts.CUSTOM_ID)
                                } else {
                                    onPickCustomFont()
                                }
                            },
                            onPickFile = onPickCustomFont,
                            onRemoveCustom = onRemoveCustomFont
                        )
                    }
                }

                if (filteredIncluded.isNotEmpty()) {
                    item(key = "section_included") {
                        PickerSectionHeader(title = stringResource(R.string.font_picker_section_included))
                    }
                    items(filteredIncluded, key = { "included_${it.id}" }) { info ->
                        BundledFontRow(
                            info = info,
                            selected = appearance.fontId == info.id,
                            onClick = { onSelectBuiltInOrCustom(info.id) }
                        )
                    }
                }

                if (filteredCatalog.isNotEmpty()) {
                    item(key = "section_google_fonts") {
                        PickerSectionHeader(title = stringResource(R.string.font_picker_section_google))
                    }
                    items(filteredCatalog, key = { "gf_${it.id}" }) { entry ->
                        val isDownloaded = entry.id in downloadedFontIds
                        val descriptor = remember(entry.id, isDownloaded) {
                            if (isDownloaded) resolveDownloadedDescriptor(entry.id) else null
                        }
                        CatalogFontRow(
                            entry = entry,
                            selected = appearance.fontId == entry.id,
                            isDownloaded = isDownloaded,
                            descriptor = descriptor,
                            downloadState = downloadStates[entry.id] ?: FontDownloadState.Idle,
                            isOnline = isOnline,
                            onSelectOrDownload = { onSelectOrDownloadCatalog(entry) },
                            onRetry = { onRetryDownload(entry) },
                            onCancel = { onCancelDownload(entry.id) },
                            onDelete = { onDeleteDownloadedFont(entry.id) }
                        )
                    }
                }

                if (!showCustomRow && filteredIncluded.isEmpty() && filteredCatalog.isEmpty()) {
                    item(key = "font_empty") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No matching fonts found.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = NurseryColors.MutedInk
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PickerSectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        color = NurseryColors.Maroon,
        modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
    )
}

@Composable
private fun CustomFontFileCard(
    appearance: AppearanceSettings,
    hasCustom: Boolean,
    customDescriptor: FontDescriptor?,
    selected: Boolean,
    onApply: () -> Unit,
    onPickFile: () -> Unit,
    onRemoveCustom: () -> Unit
) {
    val previewFamily = remember(customDescriptor) {
        FontRegistry.buildFileFontFamily(customDescriptor) ?: FontFamily.Default
    }
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) NurseryColors.MaroonLight else NurseryColors.PaperSurface,
        border = BorderStroke(1.dp, if (selected) NurseryColors.Maroon else NurseryColors.OutlineSoft),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onApply)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.appearance_pick_custom_font),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (selected) NurseryColors.Maroon else NurseryColors.InkDark,
                        fontFamily = if (hasCustom) previewFamily else FontFamily.Default
                    )
                    Text(
                        text = if (hasCustom) {
                            appearance.customFontFileName
                        } else {
                            "Import A .ttf Or .otf Font File From Storage"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = NurseryColors.MutedInk,
                        fontFamily = if (hasCustom) previewFamily else FontFamily.Default
                    )
                }
                if (selected) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "Selected",
                        tint = NurseryColors.Maroon,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            if (hasCustom && !appearance.customFontHasDevanagari) {
                Surface(
                    color = NurseryColors.WarningSoft,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = stringResource(R.string.appearance_custom_font_devanagari_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = NurseryColors.WarningHeader,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(
                    onClick = onPickFile,
                    shape = RoundedCornerShape(18.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.heightIn(min = 40.dp)
                ) {
                    Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (hasCustom) {
                            stringResource(R.string.appearance_replace_custom_font)
                        } else {
                            stringResource(R.string.font_picker_choose_file)
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                if (hasCustom) {
                    TextButton(
                        onClick = onRemoveCustom,
                        modifier = Modifier.heightIn(min = 40.dp)
                    ) {
                        Icon(
                            Icons.Default.DeleteOutline,
                            contentDescription = null,
                            tint = NurseryColors.DueRed,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.appearance_remove_custom_font),
                            color = NurseryColors.DueRed,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BundledFontRow(
    info: BundledFontInfo,
    selected: Boolean,
    onClick: () -> Unit
) {
    val previewFamily = remember(info.id) {
        FontRegistry.previewFontFamily(info.id, null)
    }
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) NurseryColors.MaroonLight else NurseryColors.PaperSurface,
        border = BorderStroke(1.dp, if (selected) NurseryColors.Maroon else NurseryColors.OutlineSoft),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = info.family,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold,
                    fontFamily = previewFamily,
                    color = if (selected) NurseryColors.Maroon else NurseryColors.InkDark
                )
                FontMetadataLine(
                    category = info.category.label,
                    hasHindi = info.hasDevanagari,
                    sizeText = if (info.id == AppearanceFonts.SYSTEM_DEFAULT_ID) "System" else "Included",
                    license = info.license
                )
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = "Selected",
                    tint = NurseryColors.Maroon,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
private fun CatalogFontRow(
    entry: FontCatalogEntry,
    selected: Boolean,
    isDownloaded: Boolean,
    descriptor: FontDescriptor?,
    downloadState: FontDownloadState,
    isOnline: Boolean,
    onSelectOrDownload: () -> Unit,
    onRetry: () -> Unit,
    onCancel: () -> Unit,
    onDelete: () -> Unit
) {
    val rowFamily = remember(entry.id, descriptor) {
        FontRegistry.buildFileFontFamily(descriptor) ?: FontFamily.Default
    }
    var menuOpen by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) NurseryColors.MaroonLight else NurseryColors.PaperSurface,
        border = BorderStroke(1.dp, if (selected) NurseryColors.Maroon else NurseryColors.OutlineSoft),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(enabled = downloadState !is FontDownloadState.Downloading) {
                onSelectOrDownload()
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = entry.family,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Bold,
                        fontFamily = rowFamily,
                        color = if (selected) NurseryColors.Maroon else NurseryColors.InkDark
                    )
                    FontMetadataLine(
                        category = entry.parsedCategory.label,
                        hasHindi = entry.hasDevanagari,
                        sizeText = formatFontBytes(entry.sizeBytes),
                        license = entry.license
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    when (downloadState) {
                        is FontDownloadState.Downloading -> {
                            CircularProgressIndicator(
                                progress = { downloadState.progressFraction },
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.5.dp,
                                color = NurseryColors.Maroon
                            )
                            IconButton(onClick = onCancel) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Cancel",
                                    tint = NurseryColors.MutedInk
                                )
                            }
                        }
                        is FontDownloadState.Error -> {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = "Selected",
                                    tint = NurseryColors.Maroon,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        FontDownloadState.Idle -> {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = "Selected",
                                    tint = NurseryColors.Maroon,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            if (isDownloaded) {
                                Box {
                                    IconButton(onClick = { menuOpen = true }) {
                                        Icon(
                                            imageVector = Icons.Default.MoreVert,
                                            contentDescription = "Font Options",
                                            tint = NurseryColors.MutedInk
                                        )
                                    }
                                    DropdownMenu(
                                        expanded = menuOpen,
                                        onDismissRequest = { menuOpen = false }
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text("Delete", color = NurseryColors.DueRed) },
                                            leadingIcon = {
                                                Icon(
                                                    Icons.Default.DeleteOutline,
                                                    contentDescription = null,
                                                    tint = NurseryColors.DueRed
                                                )
                                            },
                                            onClick = {
                                                menuOpen = false
                                                onDelete()
                                            }
                                        )
                                    }
                                }
                            } else {
                                IconButton(onClick = onSelectOrDownload) {
                                    Icon(
                                        imageVector = Icons.Default.Download,
                                        contentDescription = "Download",
                                        tint = if (isOnline) NurseryColors.Maroon else NurseryColors.MutedInk.copy(alpha = 0.45f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (downloadState is FontDownloadState.Downloading) {
                LinearProgressIndicator(
                    progress = { downloadState.progressFraction },
                    modifier = Modifier.fillMaxWidth(),
                    color = NurseryColors.Maroon,
                    trackColor = NurseryColors.OutlineSoft
                )
            } else if (downloadState is FontDownloadState.Error) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = downloadState.message,
                        style = MaterialTheme.typography.labelSmall,
                        color = NurseryColors.DueRed,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    TextButton(
                        onClick = onRetry,
                        modifier = Modifier.heightIn(min = 36.dp)
                    ) {
                        Text("Retry", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun FontMetadataLine(
    category: String,
    hasHindi: Boolean,
    sizeText: String,
    license: String
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = category,
            style = MaterialTheme.typography.labelSmall,
            color = NurseryColors.MutedInk,
            modifier = Modifier.align(Alignment.CenterVertically)
        )
        if (hasHindi) {
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = NurseryColors.BotanicalGreenLight,
                modifier = Modifier.align(Alignment.CenterVertically)
            ) {
                Text(
                    text = "Hindi",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = NurseryColors.BotanicalGreen,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                )
            }
        }
        Text(
            text = "• $sizeText • $license",
            style = MaterialTheme.typography.labelSmall,
            color = NurseryColors.MutedInk,
            modifier = Modifier.align(Alignment.CenterVertically)
        )
    }
}

@Composable
private fun FontPickerFooter(
    downloadedCount: Int,
    downloadedBytes: Long,
    onDeleteAllClick: () -> Unit
) {
    Surface(
        color = NurseryColors.PaperSurface,
        border = BorderStroke(1.dp, NurseryColors.OutlineSoft),
        modifier = Modifier.fillMaxWidth()
    ) {
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val noun = if (downloadedCount == 1) "Font" else "Fonts"
            Text(
                text = "Downloaded: $downloadedCount $noun • ${formatFontBytes(downloadedBytes)}",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = NurseryColors.InkDark,
                modifier = Modifier.align(Alignment.CenterVertically)
            )
            TextButton(
                onClick = onDeleteAllClick,
                enabled = downloadedCount > 0,
                modifier = Modifier
                    .heightIn(min = 40.dp)
                    .align(Alignment.CenterVertically)
            ) {
                Text(
                    text = stringResource(R.string.font_picker_delete_all),
                    color = if (downloadedCount > 0) NurseryColors.DueRed else NurseryColors.MutedInk,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

fun formatFontBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 MB"
    val mb = bytes.toDouble() / (1024.0 * 1024.0)
    return if (mb >= 1.0) {
        String.format(Locale.US, "%.1f MB", mb)
    } else {
        val kb = (bytes / 1024L).coerceAtLeast(1L)
        "$kb KB"
    }
}

private val previewSampleEntries = listOf(
    FontCatalogEntry(
        id = "inter",
        family = "Inter",
        category = FontCategory.SANS_SERIF.key,
        hasDevanagari = false,
        license = "OFL-1.1",
        regularUrl = "https://raw.githubusercontent.com/example/Inter.ttf",
        sizeBytes = 876576L,
        sha256 = "0".repeat(64)
    ),
    FontCatalogEntry(
        id = "noto_sans_devanagari",
        family = "Noto Sans Devanagari",
        category = FontCategory.SANS_SERIF.key,
        hasDevanagari = true,
        license = "OFL-1.1",
        regularUrl = "https://raw.githubusercontent.com/example/Noto.ttf",
        sizeBytes = 420100L,
        sha256 = "1".repeat(64)
    ),
    FontCatalogEntry(
        id = "ubuntu",
        family = "Ubuntu",
        category = FontCategory.SANS_SERIF.key,
        hasDevanagari = false,
        license = "UFL-1.0",
        regularUrl = "https://raw.githubusercontent.com/example/Ubuntu.ttf",
        sizeBytes = 351884L,
        sha256 = "2".repeat(64)
    )
)

@Preview(name = "Font Picker - Scale 1.0 @ 320dp", showBackground = true, widthDp = 320, fontScale = 1.0f)
@Preview(name = "Font Picker - Scale 1.5 @ 320dp", showBackground = true, widthDp = 320, fontScale = 1.5f)
@Preview(name = "Font Picker - Scale 2.0 @ 320dp", showBackground = true, widthDp = 320, fontScale = 2.0f)
@Composable
private fun PreviewFontPickerDialogMatrix() {
    CashmemoTheme {
        FontPickerDialogContent(
            appearance = AppearanceSettings(fontId = "inter", fontDisplayName = "Inter"),
            activeDescriptor = null,
            catalogEntries = previewSampleEntries,
            downloadedFontIds = setOf("inter"),
            downloadStates = mapOf(
                "noto_sans_devanagari" to FontDownloadState.Downloading(0.55f, 230_000L, 420_100L),
                "ubuntu" to FontDownloadState.Error("Checksum verification failed.")
            ),
            downloadedStats = 1 to 876_576L,
            isOnline = false,
            resolveDownloadedDescriptor = { null },
            onSelectBuiltInOrCustom = {},
            onSelectOrDownloadCatalog = {},
            onRetryDownload = {},
            onCancelDownload = {},
            onDeleteDownloadedFont = {},
            onDeleteAllDownloadedFonts = {},
            onPickCustomFont = {},
            onRemoveCustomFont = {},
            onDismiss = {}
        )
    }
}
