package com.vishalnursery.cashmemo.domain.model

import kotlin.math.roundToInt

/**
 * Text size presets for device-local UI scaling.
 * [FOLLOW_PHONE] leaves Android's system fontScale untouched.
 */
enum class AppFontScalePreset(
    val key: String,
    val label: String,
    val multiplier: Float?
) {
    FOLLOW_PHONE("follow_phone", "Follow phone", null),
    SMALL("small", "Small", 0.90f),
    MEDIUM("medium", "Medium", 1.00f),
    LARGE("large", "Large", 1.15f),
    EXTRA_LARGE("extra_large", "Extra large", 1.30f),
    HUGE("huge", "Huge", 1.50f),
    CUSTOM("custom", "Custom", null);

    companion object {
        fun fromKey(raw: String?): AppFontScalePreset {
            return entries.firstOrNull { it.key == raw } ?: FOLLOW_PHONE
        }
    }
}

/**
 * Typography choices bundled locally (all SIL OFL 1.1 with Latin + Devanagari)
 * or loaded from a user-selected font file on this phone.
 */
enum class AppFontOption(
    val key: String,
    val label: String,
    val subtitle: String,
    val isBuiltIn: Boolean
) {
    SYSTEM_DEFAULT("system_default", "Default (system)", "Phone's default font", true),
    POPPINS("poppins", "Poppins", "Crisp geometric Hindi & English", true),
    HIND("hind", "Hind", "Clear warm Devanagari UI sans", true),
    MARTEL_SANS("martel_sans", "Martel Sans", "Clean tall high-legibility sans", true),
    VESPER_LIBRE("vesper_libre", "Vesper Libre", "Classic bill-book serif", true),
    YANTRA_MANAV("yantramanav", "Yantramanav", "Compact neutral tabular sans", true),
    CUSTOM("custom", "Custom font…", "Use your own .ttf / .otf file", false);

    companion object {
        fun fromKey(raw: String?): AppFontOption {
            return entries.firstOrNull { it.key == raw } ?: SYSTEM_DEFAULT
        }
    }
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
 * Strictly device-local appearance preferences.
 * Never persisted in BusinessSettings, backups, or Firebase/legacy sync payloads.
 */
data class AppearanceSettings(
    val scalePreset: AppFontScalePreset = AppFontScalePreset.FOLLOW_PHONE,
    val customScale: Float = AppearanceScaleMath.DEFAULT_CUSTOM_SCALE,
    val fontOption: AppFontOption = AppFontOption.SYSTEM_DEFAULT,
    val customFontFileName: String = "",
    val customFontInternalName: String = "",
    val customFontHasDevanagari: Boolean = true
) {
    /**
     * Explicit scale multiplier to apply to LocalDensity, or null when Follow phone is selected
     * so LocalDensity preserves the phone's system fontScale untouched.
     */
    fun resolveOverrideFontScale(): Float? = when (scalePreset) {
        AppFontScalePreset.FOLLOW_PHONE -> null
        AppFontScalePreset.CUSTOM -> AppearanceScaleMath.clampScale(customScale)
        else -> scalePreset.multiplier?.let(AppearanceScaleMath::clampScale)
    }

    fun effectiveFontScale(systemFontScale: Float): Float {
        val safeSystem = if (systemFontScale.isFinite() && systemFontScale > 0f) systemFontScale else 1.0f
        return resolveOverrideFontScale() ?: safeSystem.coerceIn(0.5f, 3.0f)
    }

    fun effectiveScalePercent(systemFontScale: Float): Int {
        return (effectiveFontScale(systemFontScale) * 100f).roundToInt()
    }
}
