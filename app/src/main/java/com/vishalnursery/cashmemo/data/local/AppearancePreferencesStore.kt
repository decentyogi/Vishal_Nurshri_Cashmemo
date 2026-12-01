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
import com.vishalnursery.cashmemo.domain.model.AppFontOption
import com.vishalnursery.cashmemo.domain.model.AppFontScalePreset
import com.vishalnursery.cashmemo.domain.model.AppearanceScaleMath
import com.vishalnursery.cashmemo.domain.model.AppearanceSettings
import com.vishalnursery.cashmemo.domain.util.FontValidator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private val Context.appearanceDataStore by preferencesDataStore(name = "vishal_appearance_prefs")

/**
 * Pure helper to determine safe initial font fallback when a previously picked
 * custom font file is missing or corrupt.
 */
object AppearanceFallbackResolver {
    fun resolveSafeFontState(
        settings: AppearanceSettings,
        isCustomFileValid: Boolean
    ): Pair<AppearanceSettings, Boolean> {
        if (settings.fontOption != AppFontOption.CUSTOM) {
            return settings to false
        }
        return if (isCustomFileValid && settings.customFontInternalName.isNotBlank()) {
            settings to false
        } else {
            settings.copy(
                fontOption = AppFontOption.SYSTEM_DEFAULT,
                customFontFileName = "",
                customFontInternalName = "",
                customFontHasDevanagari = true
            ) to true
        }
    }
}

/**
 * Device-local appearance store ("vishal_appearance_prefs" DataStore + warm startup cache).
 * Kept completely separate from BusinessSettings, backups, and Firebase/legacy sync.
 */
class AppearancePreferencesStore(private val context: Context) {

    private object Keys {
        val SCALE_PRESET = stringPreferencesKey("scale_preset")
        val CUSTOM_SCALE = floatPreferencesKey("custom_scale")
        val FONT_OPTION = stringPreferencesKey("font_option")
        val CUSTOM_FONT_DISPLAY_NAME = stringPreferencesKey("custom_font_display_name")
        val CUSTOM_FONT_INTERNAL_NAME = stringPreferencesKey("custom_font_internal_name")
        val CUSTOM_FONT_HAS_DEVANAGARI = booleanPreferencesKey("custom_font_has_devanagari")
    }

    private companion object {
        const val WARM_CACHE_NAME = "vishal_appearance_warm_cache"
        const val CUSTOM_FONTS_DIR = "appearance_custom_fonts"
        const val MAX_FONT_BYTES = 20L * 1024L * 1024L
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val warmPrefs = context.getSharedPreferences(WARM_CACHE_NAME, Context.MODE_PRIVATE)
    private val customFontsDir: File get() = File(context.filesDir, CUSTOM_FONTS_DIR)

    private val _appearanceState = MutableStateFlow(AppearanceSettings())
    val appearanceState: StateFlow<AppearanceSettings> = _appearanceState.asStateFlow()

    private val _customTypeface = MutableStateFlow<Typeface?>(null)
    val customTypeface: StateFlow<Typeface?> = _customTypeface.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: Flow<String> = _messages.asSharedFlow()

    @Volatile
    private var pendingStartupMessage: String? = null

    init {
        val warm = readWarmCache()
        val (safeWarm, tf, fellBack) = validateAndLoadCustomFont(warm)
        _appearanceState.value = safeWarm
        _customTypeface.value = tf
        if (fellBack) {
            writeWarmCache(safeWarm)
            pendingStartupMessage = "Saved custom font was missing or unreadable. Switched back to Default font."
            scope.launch {
                persistToDataStore(safeWarm)
            }
        }
        scope.launch {
            reconcileFromDataStore()
        }
    }

    fun consumePendingStartupMessage(): String? {
        val msg = pendingStartupMessage
        pendingStartupMessage = null
        return msg
    }

    private suspend fun reconcileFromDataStore() {
        runCatching {
            val prefs = context.appearanceDataStore.data.first()
            if (prefs.asMap().isEmpty()) {
                // Keep defaults or warm cache synced
                return
            }
            val loaded = AppearanceSettings(
                scalePreset = AppFontScalePreset.fromKey(prefs[Keys.SCALE_PRESET]),
                customScale = AppearanceScaleMath.clampScale(
                    prefs[Keys.CUSTOM_SCALE] ?: AppearanceScaleMath.DEFAULT_CUSTOM_SCALE
                ),
                fontOption = AppFontOption.fromKey(prefs[Keys.FONT_OPTION]),
                customFontFileName = prefs[Keys.CUSTOM_FONT_DISPLAY_NAME].orEmpty(),
                customFontInternalName = prefs[Keys.CUSTOM_FONT_INTERNAL_NAME].orEmpty(),
                customFontHasDevanagari = prefs[Keys.CUSTOM_FONT_HAS_DEVANAGARI] ?: true
            )
            val (safe, tf, fellBack) = validateAndLoadCustomFont(loaded)
            _appearanceState.value = safe
            _customTypeface.value = tf
            writeWarmCache(safe)
            if (fellBack) {
                persistToDataStore(safe)
                _messages.tryEmit("Saved custom font was missing or unreadable. Switched back to Default font.")
            }
        }
    }

    private fun readWarmCache(): AppearanceSettings {
        return AppearanceSettings(
            scalePreset = AppFontScalePreset.fromKey(warmPrefs.getString("scale_preset", null)),
            customScale = AppearanceScaleMath.clampScale(
                warmPrefs.getFloat("custom_scale", AppearanceScaleMath.DEFAULT_CUSTOM_SCALE)
            ),
            fontOption = AppFontOption.fromKey(warmPrefs.getString("font_option", null)),
            customFontFileName = warmPrefs.getString("custom_font_display_name", "").orEmpty(),
            customFontInternalName = warmPrefs.getString("custom_font_internal_name", "").orEmpty(),
            customFontHasDevanagari = warmPrefs.getBoolean("custom_font_has_devanagari", true)
        )
    }

    private fun writeWarmCache(settings: AppearanceSettings) {
        warmPrefs.edit()
            .putString("scale_preset", settings.scalePreset.key)
            .putFloat("custom_scale", settings.customScale)
            .putString("font_option", settings.fontOption.key)
            .putString("custom_font_display_name", settings.customFontFileName)
            .putString("custom_font_internal_name", settings.customFontInternalName)
            .putBoolean("custom_font_has_devanagari", settings.customFontHasDevanagari)
            .apply()
    }

    private suspend fun persistToDataStore(settings: AppearanceSettings) {
        context.appearanceDataStore.edit { prefs ->
            prefs[Keys.SCALE_PRESET] = settings.scalePreset.key
            prefs[Keys.CUSTOM_SCALE] = settings.customScale
            prefs[Keys.FONT_OPTION] = settings.fontOption.key
            prefs[Keys.CUSTOM_FONT_DISPLAY_NAME] = settings.customFontFileName
            prefs[Keys.CUSTOM_FONT_INTERNAL_NAME] = settings.customFontInternalName
            prefs[Keys.CUSTOM_FONT_HAS_DEVANAGARI] = settings.customFontHasDevanagari
        }
    }

    private fun validateAndLoadCustomFont(
        settings: AppearanceSettings
    ): Triple<AppearanceSettings, Typeface?, Boolean> {
        val loadedTypeface = if (settings.customFontInternalName.isNotBlank()) {
            loadTypefaceSafe(File(customFontsDir, settings.customFontInternalName))
        } else {
            null
        }
        val isCustomValid = loadedTypeface != null
        val (safeSettings, fellBack) = AppearanceFallbackResolver.resolveSafeFontState(settings, isCustomValid)
        val activeTf = if (safeSettings.fontOption == AppFontOption.CUSTOM) loadedTypeface else loadedTypeface
        return Triple(safeSettings, activeTf, fellBack)
    }

    private fun loadTypefaceSafe(file: File): Typeface? {
        if (!FontValidator.hasValidFontFile(file)) return null
        return runCatching { Typeface.createFromFile(file) }.getOrNull()
    }

    suspend fun setScalePreset(preset: AppFontScalePreset) {
        val next = _appearanceState.value.copy(
            scalePreset = preset,
            customScale = when {
                preset == AppFontScalePreset.CUSTOM ->
                    AppearanceScaleMath.clampScale(_appearanceState.value.customScale)
                preset.multiplier != null -> preset.multiplier
                else -> _appearanceState.value.customScale
            }
        )
        commitState(next)
    }

    suspend fun setCustomScale(scale: Float) {
        val snapped = AppearanceScaleMath.snapCustomScale(scale)
        val next = _appearanceState.value.copy(
            scalePreset = AppFontScalePreset.CUSTOM,
            customScale = snapped
        )
        commitState(next)
    }

    suspend fun selectFontOption(option: AppFontOption) {
        val current = _appearanceState.value
        if (option == AppFontOption.CUSTOM) {
            val fileValid = current.customFontInternalName.isNotBlank() &&
                loadTypefaceSafe(File(customFontsDir, current.customFontInternalName)) != null
            if (!fileValid) {
                _messages.tryEmit("Choose a .ttf or .otf font file first.")
                return
            }
        }
        commitState(current.copy(fontOption = option))
    }

    suspend fun importCustomFont(uri: Uri): Result<AppearanceSettings> = withContext(Dispatchers.IO) {
        runCatching {
            val displayName = resolveDisplayName(uri)
            val ext = displayName.substringAfterLast('.', "").lowercase()
                .takeIf { it == "ttf" || it == "otf" } ?: "ttf"

            val bytes = context.contentResolver.openInputStream(uri)?.use { stream ->
                val data = stream.readBytes()
                if (data.isEmpty() || data.size.toLong() > MAX_FONT_BYTES) {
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

            // Clean up any older custom font files
            customFontsDir.listFiles()?.forEach { old ->
                if (old.name != targetName) old.delete()
            }

            val hasDeva = if (bytes.size >= 16) {
                val magic = java.nio.ByteBuffer.wrap(bytes, 0, 4).int
                if (magic == 0x74746366) {
                    // Collection file: fall back to Android Paint check
                    Paint().apply { typeface = loadedTf }.hasGlyph("\u0915")
                } else {
                    FontValidator.hasDevanagariCoverage(bytes)
                }
            } else {
                false
            }

            val updated = _appearanceState.value.copy(
                fontOption = AppFontOption.CUSTOM,
                customFontFileName = displayName,
                customFontInternalName = targetName,
                customFontHasDevanagari = hasDeva
            )
            _customTypeface.value = loadedTf
            commitState(updated)
            updated
        }
    }

    suspend fun removeCustomFont() {
        withContext(Dispatchers.IO) {
            runCatching { customFontsDir.listFiles()?.forEach { it.delete() } }
        }
        val current = _appearanceState.value
        val next = current.copy(
            fontOption = if (current.fontOption == AppFontOption.CUSTOM) {
                AppFontOption.SYSTEM_DEFAULT
            } else {
                current.fontOption
            },
            customFontFileName = "",
            customFontInternalName = "",
            customFontHasDevanagari = true
        )
        _customTypeface.value = null
        commitState(next)
    }

    suspend fun resetToDefault() {
        withContext(Dispatchers.IO) {
            runCatching { customFontsDir.listFiles()?.forEach { it.delete() } }
        }
        val defaults = AppearanceSettings()
        _customTypeface.value = null
        commitState(defaults)
    }

    private suspend fun commitState(next: AppearanceSettings) {
        _appearanceState.value = next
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
        val raw = queried?.trim()?.takeIf { it.isNotBlank() }
            ?: uri.lastPathSegment?.substringAfterLast('/')?.trim()?.takeIf { it.isNotBlank() }
            ?: "custom_font.ttf"
        return raw
    }
}
