package com.vishalnursery.cashmemo.domain.model

import com.google.gson.Gson
import com.vishalnursery.cashmemo.data.local.AppearanceFallbackResolver
import com.vishalnursery.cashmemo.data.remote.dto.BackupPayloadDto
import com.vishalnursery.cashmemo.data.remote.dto.SettingsDto
import com.vishalnursery.cashmemo.data.repository.toDto
import com.vishalnursery.cashmemo.domain.sync.ShopSettings
import com.vishalnursery.cashmemo.domain.sync.toShopSettings
import com.vishalnursery.cashmemo.domain.util.FontValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

class AppearanceModelsTest {

    @Test
    fun followPhoneDoesNotOverrideDensityScale() {
        val defaults = AppearanceSettings()
        assertEquals(AppFontScalePreset.FOLLOW_PHONE, defaults.scalePreset)
        assertEquals(AppFontOption.SYSTEM_DEFAULT, defaults.fontOption)
        assertNull(defaults.resolveOverrideFontScale())
        assertEquals(1.45f, defaults.effectiveFontScale(1.45f), 0.0001f)
        assertEquals(145, defaults.effectiveScalePercent(1.45f))
    }

    @Test
    fun fixedPresetsIgnoreSystemFontScale() {
        val cases = listOf(
            AppFontScalePreset.SMALL to 0.90f,
            AppFontScalePreset.MEDIUM to 1.00f,
            AppFontScalePreset.LARGE to 1.15f,
            AppFontScalePreset.EXTRA_LARGE to 1.30f,
            AppFontScalePreset.HUGE to 1.50f
        )
        for ((preset, expected) in cases) {
            val settings = AppearanceSettings(scalePreset = preset, customScale = 1.99f)
            assertEquals(expected, settings.resolveOverrideFontScale()!!, 0.0001f)
            assertEquals(expected, settings.effectiveFontScale(2.0f), 0.0001f)
            assertEquals(expected, settings.effectiveFontScale(0.7f), 0.0001f)
        }
    }

    @Test
    fun customScaleIsClampedAndStepped() {
        assertEquals(0.80f, AppearanceScaleMath.clampScale(0.20f), 0.0001f)
        assertEquals(2.00f, AppearanceScaleMath.clampScale(3.50f), 0.0001f)
        assertEquals(1.00f, AppearanceScaleMath.clampScale(Float.NaN), 0.0001f)
        assertEquals(1.00f, AppearanceScaleMath.clampScale(Float.POSITIVE_INFINITY), 0.0001f)

        assertEquals(1.25f, AppearanceScaleMath.snapCustomScale(1.23f), 0.0001f)
        assertEquals(0.80f, AppearanceScaleMath.stepCustomScale(0.80f, -1), 0.0001f)
        assertEquals(0.85f, AppearanceScaleMath.stepCustomScale(0.80f, +1), 0.0001f)
        assertEquals(2.00f, AppearanceScaleMath.stepCustomScale(2.00f, +1), 0.0001f)

        val highCustom = AppearanceSettings(scalePreset = AppFontScalePreset.CUSTOM, customScale = 5.0f)
        assertEquals(2.00f, highCustom.resolveOverrideFontScale()!!, 0.0001f)
    }

    @Test
    fun missingOrCorruptCustomFontFallsBackToSystemDefault() {
        val corruptCustom = AppearanceSettings(
            scalePreset = AppFontScalePreset.LARGE,
            fontOption = AppFontOption.CUSTOM,
            customFontFileName = "broken.ttf",
            customFontInternalName = "user_font_broken.ttf",
            customFontHasDevanagari = false
        )

        val (resolvedInvalid, fellBack) = AppearanceFallbackResolver.resolveSafeFontState(
            settings = corruptCustom,
            isCustomFileValid = false
        )
        assertTrue(fellBack)
        assertEquals(AppFontOption.SYSTEM_DEFAULT, resolvedInvalid.fontOption)
        assertEquals("", resolvedInvalid.customFontFileName)
        assertEquals("", resolvedInvalid.customFontInternalName)
        assertEquals(AppFontScalePreset.LARGE, resolvedInvalid.scalePreset)

        val (resolvedValid, validFellBack) = AppearanceFallbackResolver.resolveSafeFontState(
            settings = corruptCustom,
            isCustomFileValid = true
        )
        assertFalse(validFellBack)
        assertEquals(AppFontOption.CUSTOM, resolvedValid.fontOption)
        assertEquals("broken.ttf", resolvedValid.customFontFileName)
    }

    @Test
    fun fontValidatorRejectsCorruptFilesAndAcceptsSfntHeaders() {
        assertFalse(FontValidator.hasValidFontHeader(byteArrayOf()))
        assertFalse(FontValidator.hasValidFontHeader("plain text file".toByteArray()))
        assertTrue(
            FontValidator.hasValidFontHeader(
                ByteBuffer.allocate(12).order(ByteOrder.BIG_ENDIAN)
                    .putInt(0x00010000)
                    .array()
            )
        )
        assertTrue(
            FontValidator.hasValidFontHeader(
                ByteBuffer.allocate(12).order(ByteOrder.BIG_ENDIAN)
                    .putInt(0x4F54544F) // 'OTTO'
                    .array()
            )
        )

        val tempCorrupt = File.createTempFile("bad_font_", ".ttf")
        try {
            tempCorrupt.writeText("definitely not a font binary")
            assertFalse(FontValidator.hasValidFontFile(tempCorrupt))
            assertFalse(FontValidator.hasDevanagariCoverage(tempCorrupt.readBytes()))
        } finally {
            tempCorrupt.delete()
        }

        // Verify at least one bundled OFL font resolves Latin + Devanagari cleanly when run from project dir
        val candidates = listOf(
            File("src/main/res/font/poppins_regular.ttf"),
            File("app/src/main/res/font/poppins_regular.ttf")
        )
        val bundledFont = candidates.firstOrNull { it.exists() }
        if (bundledFont != null) {
            assertTrue(FontValidator.hasValidFontFile(bundledFont))
            assertTrue(FontValidator.hasDevanagariCoverage(bundledFont.readBytes()))
        }
    }

    @Test
    fun appearanceSettingsNeverLeakIntoSyncOrBackupDtos() {
        val forbiddenFragments = listOf(
            "appearance",
            "fontScale",
            "scalePreset",
            "fontOption",
            "customFont",
            "customScale"
        )

        val classesToInspect = listOf(
            BusinessSettings::class.java,
            SettingsDto::class.java,
            ShopSettings::class.java,
            BackupPayloadDto::class.java
        )
        for (clazz in classesToInspect) {
            for (field in clazz.declaredFields) {
                val lower = field.name.lowercase()
                for (fragment in forbiddenFragments) {
                    assertFalse(
                        "Unexpected appearance field ${field.name} on ${clazz.simpleName}",
                        lower.contains(fragment.lowercase())
                    )
                }
            }
        }

        val gson = Gson()
        val settingsJson = gson.toJson(BusinessSettings().toDto()).lowercase()
        val shopJson = gson.toJson(BusinessSettings().toShopSettings()).lowercase()
        val backupJson = gson.toJson(BackupPayloadDto(settings = BusinessSettings().toDto())).lowercase()
        for (fragment in forbiddenFragments) {
            val f = fragment.lowercase()
            assertFalse("SettingsDto JSON leaked $fragment", settingsJson.contains(f))
            assertFalse("ShopSettings JSON leaked $fragment", shopJson.contains(f))
            assertFalse("BackupPayloadDto JSON leaked $fragment", backupJson.contains(f))
        }
    }
}
