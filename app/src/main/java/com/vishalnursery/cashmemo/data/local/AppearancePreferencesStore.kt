package com.vishalnursery.cashmemo.data.local

import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import android.provider.OpenableColumns
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.vishalnursery.cashmemo.domain.model.AppearanceFonts
import com.vishalnursery.cashmemo.domain.model.AppearanceScaleMath
import com.vishalnursery.cashmemo.domain.model.AppearanceScaleMigration
import com.vishalnursery.cashmemo.domain.model.AppearanceSettings
import com.vishalnursery.cashmemo.domain.model.FontCatalogEntry
import com.vishalnursery.cashmemo.domain.model.FontDownloadState
import com.vishalnursery.cashmemo.domain.util.FontValidator
import com.vishalnursery.cashmemo.ui.theme.FontDescriptor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap

private val Context.appearanceDataStore by preferencesDataStore(name = "vishal_appearance_prefs")

/**
 * Pure helper to determine safe initial font fallback when a previously selected
 * custom or downloaded font file is missing or corrupt.
 */
object AppearanceFallbackResolver {
    fun resolveSafeFontState(
        settings: AppearanceSettings,
        isSelectedFileValid: Boolean
    ): Pair<AppearanceSettings, Boolean> {
        val id = settings.fontId
        if (AppearanceFonts.isBundledOrSystem(id)) {
            return settings to false
        }
        val customHasName = id != AppearanceFonts.CUSTOM_ID || settings.customFontInternalName.isNotBlank()
        return if (isSelectedFileValid && customHasName) {
            settings to false
        } else {
            settings.copy(
                fontId = AppearanceFonts.SYSTEM_DEFAULT_ID,
                fontDisplayName = AppearanceFonts.DEFAULT_DISPLAY_NAME,
                customFontFileName = if (id == AppearanceFonts.CUSTOM_ID) "" else settings.customFontFileName,
                customFontInternalName = if (id == AppearanceFonts.CUSTOM_ID) "" else settings.customFontInternalName,
                customFontHasDevanagari = true
            ) to true
        }
    }
}

/**
 * Device-local appearance store ("vishal_appearance_prefs" DataStore + warm startup cache +
 * downloaded Google Fonts cache). Excluded from backups, BusinessSettings, and sync.
 */
class AppearancePreferencesStore(private val context: Context) {

    private object Keys {
        // Legacy keys kept for transparent migration
        val LEGACY_SCALE_PRESET = stringPreferencesKey("scale_preset")
        val LEGACY_CUSTOM_SCALE = floatPreferencesKey("custom_scale")
        val LEGACY_FONT_OPTION = stringPreferencesKey("font_option")
        // Current keys
        val SCALE_OVERRIDE_SET = booleanPreferencesKey("scale_override_set")
        val SCALE_OVERRIDE = floatPreferencesKey("scale_override")
        val FONT_ID = stringPreferencesKey("font_id")
        val FONT_DISPLAY_NAME = stringPreferencesKey("font_display_name")
        val CUSTOM_FONT_DISPLAY_NAME = stringPreferencesKey("custom_font_display_name")
        val CUSTOM_FONT_INTERNAL_NAME = stringPreferencesKey("custom_font_internal_name")
        val CUSTOM_FONT_HAS_DEVANAGARI = booleanPreferencesKey("custom_font_has_devanagari")
    }

    private companion object {
        const val WARM_CACHE_NAME = "vishal_appearance_warm_cache"
        const val CUSTOM_FONTS_DIR = "appearance_custom_fonts"
        const val MAX_CUSTOM_FONT_BYTES = 20L * 1024L * 1024L
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val warmPrefs = context.getSharedPreferences(WARM_CACHE_NAME, Context.MODE_PRIVATE)
    private val customFontsDir: File get() = File(context.filesDir, CUSTOM_FONTS_DIR)
    val fontsRootDir: File get() = FontCatalogRepository.fontsRootDir(context)
    private val downloader = FontDownloader(fontsRootDir)
    private val activeDownloads = ConcurrentHashMap<String, Job>()

    private val _appearanceState = MutableStateFlow(AppearanceSettings())
    val appearanceState: StateFlow<AppearanceSettings> = _appearanceState.asStateFlow()

    private val _activeFontDescriptor = MutableStateFlow<FontDescriptor?>(null)
    val activeFontDescriptor: StateFlow<FontDescriptor?> = _activeFontDescriptor.asStateFlow()

    private val _catalogEntries = MutableStateFlow<List<FontCatalogEntry>>(emptyList())
    val catalogEntries: StateFlow<List<FontCatalogEntry>> = _catalogEntries.asStateFlow()

    private val _downloadedFontIds = MutableStateFlow<Set<String>>(emptySet())
    val downloadedFontIds: StateFlow<Set<String>> = _downloadedFontIds.asStateFlow()

    private val _downloadStates = MutableStateFlow<Map<String, FontDownloadState>>(emptyMap())
    val downloadStates: StateFlow<Map<String, FontDownloadState>> = _downloadStates.asStateFlow()

    private val _downloadedStats = MutableStateFlow(0 to 0L)
    val downloadedStats: StateFlow<Pair<Int, Long>> = _downloadedStats.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 6)
    val messages: Flow<String> = _messages.asSharedFlow()

    @Volatile
    private var pendingStartupMessage: String? = null

    init {
        refreshDownloadedInventorySync()
        val warm = readWarmCache()
        val (safeWarm, descriptor, fellBack) = validateAndResolveActiveFont(warm)
        _appearanceState.value = safeWarm
        _activeFontDescriptor.value = descriptor
        if (fellBack) {
            writeWarmCache(safeWarm)
            pendingStartupMessage = "Saved font was missing or unreadable. Switched back to Default (System)."
            scope.launch { persistToDataStore(safeWarm) }
        }
        scope.launch {
            _catalogEntries.value = FontCatalogRepository.loadCatalogFromAssets(context).fonts
            reconcileFromDataStore()
            refreshDownloadedInventorySync()
        }
    }

    fun consumePendingStartupMessage(): String? {
        val msg = pendingStartupMessage
        pendingStartupMessage = null
        return msg
    }

    fun descriptorForDownloaded(fontId: String): FontDescriptor? {
        return when {
            fontId == AppearanceFonts.CUSTOM_ID -> {
                val name = _appearanceState.value.customFontInternalName
                if (name.isBlank()) null else resolveCustomDescriptor(name)
            }
            fontId in _downloadedFontIds.value -> FontCatalogRepository.resolveDownloadedDescriptor(fontsRootDir, fontId)
            else -> null
        }
    }

    private fun refreshDownloadedInventorySync() {
        _downloadedFontIds.value = FontCatalogRepository.listDownloadedIds(fontsRootDir)
        _downloadedStats.value = FontCatalogRepository.computeDownloadedStats(fontsRootDir)
    }

    private suspend fun reconcileFromDataStore() {
        runCatching {
            val prefs = context.appearanceDataStore.data.first()
            if (prefs.asMap().isEmpty()) {
                return
            }
            val scaleOverride: Float? = if (prefs[Keys.SCALE_OVERRIDE_SET] == true) {
                prefs[Keys.SCALE_OVERRIDE]?.let(AppearanceScaleMath::clampScale)
            } else {
                val oldPreset = prefs[Keys.LEGACY_SCALE_PRESET]
                val oldScale = prefs[Keys.LEGACY_CUSTOM_SCALE]
                AppearanceScaleMigration.migrateLegacyScale(oldPreset, oldScale)
            }

            val rawFontId = prefs[Keys.FONT_ID]
                ?: prefs[Keys.LEGACY_FONT_OPTION]
                ?: AppearanceFonts.SYSTEM_DEFAULT_ID
            val rawCustomDisplay = prefs[Keys.CUSTOM_FONT_DISPLAY_NAME].orEmpty()
            val rawCustomInternal = prefs[Keys.CUSTOM_FONT_INTERNAL_NAME].orEmpty()
            val rawDisplayName = prefs[Keys.FONT_DISPLAY_NAME].orEmpty().ifBlank {
                resolveDefaultDisplayName(rawFontId, rawCustomDisplay)
            }

            val loaded = AppearanceSettings(
                scaleOverride = scaleOverride,
                fontId = rawFontId,
                fontDisplayName = rawDisplayName,
                customFontFileName = rawCustomDisplay,
                customFontInternalName = rawCustomInternal,
                customFontHasDevanagari = prefs[Keys.CUSTOM_FONT_HAS_DEVANAGARI] ?: true
            )
            val (safe, descriptor, fellBack) = validateAndResolveActiveFont(loaded)
            _appearanceState.value = safe
            _activeFontDescriptor.value = descriptor
            writeWarmCache(safe)
            // Persist migrated layout once so legacy keys are normalized
            if (prefs[Keys.SCALE_OVERRIDE_SET] != true || prefs[Keys.FONT_ID] == null || fellBack) {
                persistToDataStore(safe)
            }
            if (fellBack) {
                _messages.tryEmit("Saved font was missing or unreadable. Switched back to Default (System).")
            }
        }
    }

    private fun resolveDefaultDisplayName(fontId: String, customDisplay: String): String {
        if (fontId == AppearanceFonts.CUSTOM_ID && customDisplay.isNotBlank()) return customDisplay
        return AppearanceFonts.findBundled(fontId)?.family
            ?: _catalogEntries.value.firstOrNull { it.id == fontId }?.family
            ?: FontCatalogRepository.readDownloadedMeta(fontsRootDir, fontId)?.family
            ?: AppearanceFonts.DEFAULT_DISPLAY_NAME
    }

    private fun readWarmCache(): AppearanceSettings {
        val scaleOverride = if (warmPrefs.contains("scale_override_set")) {
            if (warmPrefs.getBoolean("scale_override_set", false)) {
                AppearanceScaleMath.clampScale(warmPrefs.getFloat("scale_override", 1.0f))
            } else {
                null
            }
        } else {
            val oldPreset = warmPrefs.getString("scale_preset", null)
            val hasOldScale = warmPrefs.contains("custom_scale")
            val oldScale = if (hasOldScale) warmPrefs.getFloat("custom_scale", 1.0f) else null
            AppearanceScaleMigration.migrateLegacyScale(oldPreset, oldScale)
        }
        val fontId = warmPrefs.getString("font_id", null)
            ?: warmPrefs.getString("font_option", null)
            ?: AppearanceFonts.SYSTEM_DEFAULT_ID
        val customDisplay = warmPrefs.getString("custom_font_display_name", "").orEmpty()
        val display = warmPrefs.getString("font_display_name", "").orEmpty()
            .ifBlank { resolveDefaultDisplayName(fontId, customDisplay) }

        return AppearanceSettings(
            scaleOverride = scaleOverride,
            fontId = fontId,
            fontDisplayName = display,
            customFontFileName = customDisplay,
            customFontInternalName = warmPrefs.getString("custom_font_internal_name", "").orEmpty(),
            customFontHasDevanagari = warmPrefs.getBoolean("custom_font_has_devanagari", true)
        )
    }

    private fun writeWarmCache(settings: AppearanceSettings) {
        warmPrefs.edit()
            .putBoolean("scale_override_set", settings.scaleOverride != null)
            .apply {
                if (settings.scaleOverride != null) {
                    putFloat("scale_override", settings.scaleOverride)
                } else {
                    remove("scale_override")
                }
            }
            .putString("font_id", settings.fontId)
            .putString("font_display_name", settings.fontDisplayName)
            .putString("custom_font_display_name", settings.customFontFileName)
            .putString("custom_font_internal_name", settings.customFontInternalName)
            .putBoolean("custom_font_has_devanagari", settings.customFontHasDevanagari)
            .apply()
    }

    private suspend fun persistToDataStore(settings: AppearanceSettings) {
        context.appearanceDataStore.edit { prefs ->
            prefs[Keys.SCALE_OVERRIDE_SET] = settings.scaleOverride != null
            if (settings.scaleOverride != null) {
                prefs[Keys.SCALE_OVERRIDE] = settings.scaleOverride
            } else {
                prefs.remove(Keys.SCALE_OVERRIDE)
            }
            prefs[Keys.FONT_ID] = settings.fontId
            prefs[Keys.FONT_DISPLAY_NAME] = settings.fontDisplayName
            prefs[Keys.CUSTOM_FONT_DISPLAY_NAME] = settings.customFontFileName
            prefs[Keys.CUSTOM_FONT_INTERNAL_NAME] = settings.customFontInternalName
            prefs[Keys.CUSTOM_FONT_HAS_DEVANAGARI] = settings.customFontHasDevanagari
        }
    }

    private fun validateAndResolveActiveFont(
        settings: AppearanceSettings
    ): Triple<AppearanceSettings, FontDescriptor?, Boolean> {
        val descriptor: FontDescriptor? = when {
            AppearanceFonts.isBundledOrSystem(settings.fontId) -> null
            settings.fontId == AppearanceFonts.CUSTOM_ID ->
                resolveCustomDescriptor(settings.customFontInternalName)
            else ->
                FontCatalogRepository.resolveDownloadedDescriptor(fontsRootDir, settings.fontId)
        }

        val isFileValid = descriptor != null && loadTypefaceSafe(descriptor.regularFile) != null
        val (safeSettings, fellBack) = AppearanceFallbackResolver.resolveSafeFontState(
            settings = settings,
            isSelectedFileValid = isFileValid
        )
        return Triple(safeSettings, if (fellBack) null else descriptor, fellBack)
    }

    private fun resolveCustomDescriptor(internalName: String): FontDescriptor? {
        if (internalName.isBlank()) return null
        val file = File(customFontsDir, internalName)
        if (!FontValidator.hasValidFontFile(file, MAX_CUSTOM_FONT_BYTES)) return null
        if (loadTypefaceSafe(file) == null) return null
        val isVar = FontValidator.isFileVariableWeight(file)
        return FontDescriptor(regularFile = file, boldFile = null, isVariableWeight = isVar)
    }

    private fun loadTypefaceSafe(file: File): Typeface? {
        if (!FontValidator.hasValidFontFile(file, MAX_CUSTOM_FONT_BYTES)) return null
        return runCatching { Typeface.createFromFile(file) }.getOrNull()
    }

    suspend fun setCustomScale(scale: Float) {
        val snapped = AppearanceScaleMath.snapCustomScale(scale)
        val next = _appearanceState.value.copy(scaleOverride = snapped)
        commitState(next, _activeFontDescriptor.value)
    }

    suspend fun selectBuiltInOrCustomFont(fontId: String) {
        val current = _appearanceState.value
        when {
            AppearanceFonts.isBundledOrSystem(fontId) -> {
                val info = AppearanceFonts.findBundled(fontId)
                val next = current.copy(
                    fontId = fontId,
                    fontDisplayName = info?.family ?: AppearanceFonts.DEFAULT_DISPLAY_NAME
                )
                commitState(next, null)
            }
            fontId == AppearanceFonts.CUSTOM_ID -> {
                val descriptor = resolveCustomDescriptor(current.customFontInternalName)
                if (descriptor == null) {
                    _messages.tryEmit("Choose a .ttf or .otf font file first.")
                    return
                }
                val next = current.copy(
                    fontId = AppearanceFonts.CUSTOM_ID,
                    fontDisplayName = current.customFontFileName.ifBlank { "Custom Font" }
                )
                commitState(next, descriptor)
            }
            else -> {
                val descriptor = FontCatalogRepository.resolveDownloadedDescriptor(fontsRootDir, fontId)
                if (descriptor != null && loadTypefaceSafe(descriptor.regularFile) != null) {
                    val displayName = resolveDefaultDisplayName(fontId, "")
                    val next = current.copy(
                        fontId = fontId,
                        fontDisplayName = displayName
                    )
                    commitState(next, descriptor)
                } else {
                    val catalogEntry = _catalogEntries.value.firstOrNull { it.id == fontId }
                    if (catalogEntry != null) {
                        downloadAndApplyFont(catalogEntry)
                    } else {
                        _messages.tryEmit("Font file missing or corrupted.")
                    }
                }
            }
        }
    }

    fun selectOrDownloadCatalogFont(entry: FontCatalogEntry) {
        scope.launch {
            val descriptor = FontCatalogRepository.resolveDownloadedDescriptor(fontsRootDir, entry.id)
            if (descriptor != null && loadTypefaceSafe(descriptor.regularFile) != null) {
                val next = _appearanceState.value.copy(
                    fontId = entry.id,
                    fontDisplayName = entry.family
                )
                commitState(next, descriptor)
            } else {
                downloadAndApplyFont(entry)
            }
        }
    }

    fun downloadAndApplyFont(entry: FontCatalogEntry) {
        if (activeDownloads[entry.id]?.isActive == true) return
        if (!FontDownloader.isNetworkOnline(context)) {
            _downloadStates.update {
                it + (entry.id to FontDownloadState.Error("You're offline. Only downloaded fonts can be used."))
            }
            return
        }
        val job = scope.launch {
            _downloadStates.update {
                it + (entry.id to FontDownloadState.Downloading(0f, 0L, entry.sizeBytes.coerceAtLeast(1L)))
            }
            try {
                when (
                    val outcome = downloader.downloadFont(entry) { read, total ->
                        val frac = (read.toFloat() / total.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
                        _downloadStates.update {
                            it + (entry.id to FontDownloadState.Downloading(frac, read, total))
                        }
                    }
                ) {
                    is FontDownloader.DownloadOutcome.Success -> {
                        refreshDownloadedInventorySync()
                        _downloadStates.update { it - entry.id }
                        val descriptor = FontCatalogRepository.resolveDownloadedDescriptor(fontsRootDir, entry.id)
                        if (descriptor != null) {
                            val next = _appearanceState.value.copy(
                                fontId = entry.id,
                                fontDisplayName = entry.family
                            )
                            commitState(next, descriptor)
                        }
                    }
                    is FontDownloader.DownloadOutcome.Failed -> {
                        _downloadStates.update {
                            it + (entry.id to FontDownloadState.Error(outcome.message))
                        }
                    }
                    FontDownloader.DownloadOutcome.Cancelled -> {
                        _downloadStates.update { it - entry.id }
                    }
                }
            } catch (ce: CancellationException) {
                _downloadStates.update { it - entry.id }
                throw ce
            } finally {
                activeDownloads.remove(entry.id)
            }
        }
        activeDownloads[entry.id] = job
    }

    fun cancelFontDownload(fontId: String) {
        activeDownloads.remove(fontId)?.cancel()
        _downloadStates.update { it - fontId }
    }

    fun clearDownloadError(fontId: String) {
        _downloadStates.update { it - fontId }
    }

    suspend fun deleteDownloadedFont(fontId: String) {
        cancelFontDownload(fontId)
        withContext(Dispatchers.IO) {
            FontCatalogRepository.deleteDownloadedFont(fontsRootDir, fontId)
            refreshDownloadedInventorySync()
        }
        if (_appearanceState.value.fontId == fontId) {
            val next = _appearanceState.value.copy(
                fontId = AppearanceFonts.SYSTEM_DEFAULT_ID,
                fontDisplayName = AppearanceFonts.DEFAULT_DISPLAY_NAME
            )
            commitState(next, null)
        }
    }

    suspend fun deleteAllDownloadedFonts() {
        activeDownloads.values.forEach { it.cancel() }
        activeDownloads.clear()
        _downloadStates.value = emptyMap()
        withContext(Dispatchers.IO) {
            FontCatalogRepository.deleteAllDownloadedFonts(fontsRootDir)
            refreshDownloadedInventorySync()
        }
        val current = _appearanceState.value
        if (!AppearanceFonts.isBundledOrSystem(current.fontId) && current.fontId != AppearanceFonts.CUSTOM_ID) {
            val next = current.copy(
                fontId = AppearanceFonts.SYSTEM_DEFAULT_ID,
                fontDisplayName = AppearanceFonts.DEFAULT_DISPLAY_NAME
            )
            commitState(next, null)
        }
    }

    suspend fun importCustomFont(uri: Uri): Result<AppearanceSettings> = withContext(Dispatchers.IO) {
        runCatching {
            val displayName = resolveDisplayName(uri)
            val ext = displayName.substringAfterLast('.', "").lowercase()
                .takeIf { it == "ttf" || it == "otf" } ?: "ttf"

            val bytes = context.contentResolver.openInputStream(uri)?.use { stream ->
                val data = stream.readBytes()
                if (data.isEmpty() || data.size.toLong() > MAX_CUSTOM_FONT_BYTES) {
                    error("Font file is empty or too large.")
                }
                data
            } ?: error("Unable to open the selected font file.")

            if (!FontValidator.hasValidFontHeader(bytes)) {
                error("Selected file is not a valid .ttf or .otf font.")
            }

            customFontsDir.mkdirs()
            val targetName = "user_font_${System.currentTimeMillis()}.$ext"
            val targetFile = File(customFontsDir, targetName)
            targetFile.writeBytes(bytes)

            val loadedTf = runCatching { Typeface.createFromFile(targetFile) }.getOrNull()
            if (loadedTf == null) {
                targetFile.delete()
                error("Could not load the selected font file.")
            }

            customFontsDir.listFiles()?.forEach { old ->
                if (old.name != targetName) old.delete()
            }

            val hasDeva = if (bytes.size >= 16) {
                val magic = java.nio.ByteBuffer.wrap(bytes, 0, 4).int
                if (magic == 0x74746366) {
                    Paint().apply { typeface = loadedTf }.hasGlyph("\u0915")
                } else {
                    FontValidator.hasDevanagariCoverage(bytes)
                }
            } else {
                false
            }

            val isVar = FontValidator.hasVariableWeightAxis(bytes)
            val descriptor = FontDescriptor(
                regularFile = targetFile,
                boldFile = null,
                isVariableWeight = isVar
            )

            val updated = _appearanceState.value.copy(
                fontId = AppearanceFonts.CUSTOM_ID,
                fontDisplayName = displayName,
                customFontFileName = displayName,
                customFontInternalName = targetName,
                customFontHasDevanagari = hasDeva
            )
            commitState(updated, descriptor)
            updated
        }
    }

    suspend fun removeCustomFont() {
        withContext(Dispatchers.IO) {
            runCatching { customFontsDir.listFiles()?.forEach { it.delete() } }
        }
        val current = _appearanceState.value
        val wasCustom = current.fontId == AppearanceFonts.CUSTOM_ID
        val next = current.copy(
            fontId = if (wasCustom) AppearanceFonts.SYSTEM_DEFAULT_ID else current.fontId,
            fontDisplayName = if (wasCustom) AppearanceFonts.DEFAULT_DISPLAY_NAME else current.fontDisplayName,
            customFontFileName = "",
            customFontInternalName = "",
            customFontHasDevanagari = true
        )
        commitState(next, if (wasCustom) null else _activeFontDescriptor.value)
    }

    suspend fun resetToDefault() {
        withContext(Dispatchers.IO) {
            runCatching { customFontsDir.listFiles()?.forEach { it.delete() } }
        }
        val defaults = AppearanceSettings()
        commitState(defaults, null)
    }

    private suspend fun commitState(next: AppearanceSettings, descriptor: FontDescriptor?) {
        _appearanceState.value = next
        _activeFontDescriptor.value = descriptor
        writeWarmCache(next)
        persistToDataStore(next)
    }

    private fun resolveDisplayName(uri: Uri): String {
        val queried = runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
            }
        }.getOrNull()
        return queried?.trim()?.takeIf { it.isNotBlank() }
            ?: uri.lastPathSegment?.substringAfterLast('/')?.trim()?.takeIf { it.isNotBlank() }
            ?: "custom_font.ttf"
    }
}
