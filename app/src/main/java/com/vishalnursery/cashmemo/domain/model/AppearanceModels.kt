package com.vishalnursery.cashmemo.domain.model

import kotlin.math.roundToInt

enum class FontCategory(val key: String, val label: String) {
    SANS_SERIF("SANS_SERIF", "Sans Serif"),
    SERIF("SERIF", "Serif"),
    DISPLAY("DISPLAY", "Display"),
    HANDWRITING("HANDWRITING", "Handwriting"),
    MONOSPACE("MONOSPACE", "Monospace");

    companion object {
        fun fromKey(raw: String?): FontCategory {
            return entries.firstOrNull { it.key.equals(raw?.trim(), ignoreCase = true) }
                ?: SANS_SERIF
        }
    }
}

enum class FontPickerFilter(val label: String) {
    ALL("All"),
    DOWNLOADED("Downloaded"),
    HINDI("Hindi"),
    SANS_SERIF("Sans Serif"),
    SERIF("Serif"),
    DISPLAY("Display"),
    HANDWRITING("Handwriting"),
    MONOSPACE("Monospace")
}

data class BundledFontInfo(
    val id: String,
    val family: String,
    val category: FontCategory,
    val hasDevanagari: Boolean,
    val license: String,
    val sizeBytes: Long = 0L
)

object AppearanceFonts {
    const val SYSTEM_DEFAULT_ID = "system_default"
    const val CUSTOM_ID = "custom"
    const val POPPINS_ID = "poppins"
    const val HIND_ID = "hind"
    const val MARTEL_SANS_ID = "martel_sans"
    const val VESPER_LIBRE_ID = "vesper_libre"
    const val YANTRA_MANAV_ID = "yantramanav"

    const val DEFAULT_DISPLAY_NAME = "Default (System)"

    val INCLUDED: List<BundledFontInfo> = listOf(
        BundledFontInfo(
            id = SYSTEM_DEFAULT_ID,
            family = DEFAULT_DISPLAY_NAME,
            category = FontCategory.SANS_SERIF,
            hasDevanagari = true,
            license = "System"
        ),
        BundledFontInfo(
            id = POPPINS_ID,
            family = "Poppins",
            category = FontCategory.SANS_SERIF,
            hasDevanagari = true,
            license = "OFL-1.1"
        ),
        BundledFontInfo(
            id = HIND_ID,
            family = "Hind",
            category = FontCategory.SANS_SERIF,
            hasDevanagari = true,
            license = "OFL-1.1"
        ),
        BundledFontInfo(
            id = MARTEL_SANS_ID,
            family = "Martel Sans",
            category = FontCategory.SANS_SERIF,
            hasDevanagari = true,
            license = "OFL-1.1"
        ),
        BundledFontInfo(
            id = VESPER_LIBRE_ID,
            family = "Vesper Libre",
            category = FontCategory.SERIF,
            hasDevanagari = true,
            license = "OFL-1.1"
        ),
        BundledFontInfo(
            id = YANTRA_MANAV_ID,
            family = "Yantramanav",
            category = FontCategory.SANS_SERIF,
            hasDevanagari = true,
            license = "OFL-1.1"
        )
    )

    private val includedById = INCLUDED.associateBy { it.id }

    fun isBundledOrSystem(id: String): Boolean = id in includedById

    fun findBundled(id: String): BundledFontInfo? = includedById[id]
}

data class FontCatalogEntry(
    val id: String = "",
    val family: String = "",
    val category: String = FontCategory.SANS_SERIF.key,
    val hasDevanagari: Boolean = false,
    val license: String = "",
    val regularUrl: String = "",
    val boldUrl: String? = null,
    val sizeBytes: Long = 0L,
    val sha256: String = "",
    val boldSha256: String? = null,
    val isVariable: Boolean = false
) {
    val parsedCategory: FontCategory
        get() = FontCategory.fromKey(category)
}

data class FontCatalogDocument(
    val schemaVersion: Int = 1,
    val commitSha: String = "",
    val fonts: List<FontCatalogEntry> = emptyList()
)

sealed interface FontDownloadState {
    object Idle : FontDownloadState
    data class Downloading(
        val progressFraction: Float,
        val bytesRead: Long,
        val totalBytes: Long
    ) : FontDownloadState
    data class Error(val message: String) : FontDownloadState
}

object AppearanceScaleMath {
    const val MIN_SCALE: Float = 0.80f
    const val MAX_SCALE: Float = 2.00f
    const val STEP: Float = 0.05f
    const val DEFAULT_CUSTOM_SCALE: Float = 1.00f

    fun clampScale(raw: Float): Float {
        if (!raw.isFinite()) return DEFAULT_CUSTOM_SCALE
        val clamped = raw.coerceIn(MIN_SCALE, MAX_SCALE)
        return (clamped * 100f).roundToInt() / 100f
    }

    fun snapCustomScale(raw: Float): Float {
        if (!raw.isFinite()) return DEFAULT_CUSTOM_SCALE
        val clamped = raw.coerceIn(MIN_SCALE, MAX_SCALE)
        val steps = (clamped / STEP).roundToInt()
        return ((steps * 5).coerceIn(80, 200)) / 100f
    }

    fun stepCustomScale(current: Float, deltaSteps: Int): Float {
        val currentSteps = (clampScale(current) * 100f).roundToInt() / 5
        val targetPercent = ((currentSteps + deltaSteps) * 5).coerceIn(80, 200)
        return targetPercent / 100f
    }
}

/**
 * Pure migration helper mapping legacy preset keys (`scale_preset`, `custom_scale`)
 * to the single explicit `scaleOverride` (or null for follow-phone).
 */
object AppearanceScaleMigration {
    private val LEGACY_MULTIPLIERS = mapOf(
        "small" to 0.90f,
        "medium" to 1.00f,
        "large" to 1.15f,
        "extra_large" to 1.30f,
        "huge" to 1.50f
    )

    fun migrateLegacyScale(oldPresetKey: String?, oldCustomScale: Float?): Float? {
        return when (oldPresetKey?.trim()?.lowercase()) {
            "custom" -> oldCustomScale?.takeIf { it.isFinite() }?.let(AppearanceScaleMath::clampScale)
            "follow_phone" -> null
            in LEGACY_MULTIPLIERS -> LEGACY_MULTIPLIERS[oldPresetKey?.trim()?.lowercase()]
                ?.let(AppearanceScaleMath::clampScale)
            null, "" -> oldCustomScale?.takeIf { it.isFinite() }?.let(AppearanceScaleMath::clampScale)
            else -> null
        }
    }
}

/**
 * Strictly device-local appearance preferences.
 * Never persisted in BusinessSettings, backups, or Firebase/legacy sync payloads.
 */
data class AppearanceSettings(
    val scaleOverride: Float? = null,
    val fontId: String = AppearanceFonts.SYSTEM_DEFAULT_ID,
    val fontDisplayName: String = AppearanceFonts.DEFAULT_DISPLAY_NAME,
    val customFontFileName: String = "",
    val customFontInternalName: String = "",
    val customFontHasDevanagari: Boolean = true
) {
    fun resolveOverrideFontScale(): Float? =
        scaleOverride?.let(AppearanceScaleMath::clampScale)

    fun effectiveFontScale(systemFontScale: Float): Float {
        val safeSystem = if (systemFontScale.isFinite() && systemFontScale > 0f) systemFontScale else 1.0f
        return resolveOverrideFontScale() ?: safeSystem.coerceIn(0.5f, 3.0f)
    }

    fun effectiveScalePercent(systemFontScale: Float): Int {
        return (effectiveFontScale(systemFontScale) * 100f).roundToInt()
    }

    fun initialSliderScale(systemFontScale: Float): Float {
        val base = resolveOverrideFontScale() ?: effectiveFontScale(systemFontScale)
        return AppearanceScaleMath.snapCustomScale(base)
    }

    fun resolvedFontName(): String {
        if (fontId == AppearanceFonts.CUSTOM_ID && customFontFileName.isNotBlank()) {
            return customFontFileName
        }
        return AppearanceFonts.findBundled(fontId)?.family
            ?: fontDisplayName.ifBlank { AppearanceFonts.DEFAULT_DISPLAY_NAME }
    }
}
