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
    fun followPhoneDoesNotOverrideDensityScaleAndSnapsSliderFromSystemScale() {
        val defaults = AppearanceSettings()
        assertNull(defaults.scaleOverride)
        assertEquals(AppearanceFonts.SYSTEM_DEFAULT_ID, defaults.fontId)
        assertEquals(AppearanceFonts.DEFAULT_DISPLAY_NAME, defaults.resolvedFontName())
        assertNull(defaults.resolveOverrideFontScale())
        assertEquals(1.45f, defaults.effectiveFontScale(1.45f), 0.0001f)
        assertEquals(145, defaults.effectiveScalePercent(1.45f))
        assertEquals(1.45f, defaults.initialSliderScale(1.45f), 0.0001f)
        assertEquals(2.00f, defaults.initialSliderScale(2.50f), 0.0001f)
        assertEquals(0.80f, defaults.initialSliderScale(0.60f), 0.0001f)
    }

    @Test
    fun explicitScaleOverrideIgnoresSystemScaleAndClamps() {
        val medium = AppearanceSettings(scaleOverride = 1.15f)
        assertEquals(1.15f, medium.resolveOverrideFontScale()!!, 0.0001f)
        assertEquals(1.15f, medium.effectiveFontScale(2.0f), 0.0001f)
        assertEquals(1.15f, medium.effectiveFontScale(0.75f), 0.0001f)
        assertEquals(115, medium.effectiveScalePercent(2.0f))

        val high = AppearanceSettings(scaleOverride = 5.0f)
        assertEquals(2.00f, high.resolveOverrideFontScale()!!, 0.0001f)
        val low = AppearanceSettings(scaleOverride = 0.25f)
        assertEquals(0.80f, low.resolveOverrideFontScale()!!, 0.0001f)
    }

    @Test
    fun customScaleIsClampedSnappedAndStepped() {
        assertEquals(0.80f, AppearanceScaleMath.clampScale(0.20f), 0.0001f)
        assertEquals(2.00f, AppearanceScaleMath.clampScale(3.50f), 0.0001f)
        assertEquals(1.00f, AppearanceScaleMath.clampScale(Float.NaN), 0.0001f)
        assertEquals(1.00f, AppearanceScaleMath.clampScale(Float.POSITIVE_INFINITY), 0.0001f)

        assertEquals(1.25f, AppearanceScaleMath.snapCustomScale(1.23f), 0.0001f)
        assertEquals(0.80f, AppearanceScaleMath.stepCustomScale(0.80f, -1), 0.0001f)
        assertEquals(0.85f, AppearanceScaleMath.stepCustomScale(0.80f, +1), 0.0001f)
        assertEquals(2.00f, AppearanceScaleMath.stepCustomScale(2.00f, +1), 0.0001f)
    }

    @Test
    fun legacyPresetMigrationMapsOldPresetsAndFollowPhoneCleanly() {
        assertNull(AppearanceScaleMigration.migrateLegacyScale("follow_phone", 1.35f))
        assertEquals(0.90f, AppearanceScaleMigration.migrateLegacyScale("small", null)!!, 0.0001f)
        assertEquals(1.00f, AppearanceScaleMigration.migrateLegacyScale("medium", null)!!, 0.0001f)
        assertEquals(1.15f, AppearanceScaleMigration.migrateLegacyScale("large", null)!!, 0.0001f)
        assertEquals(1.30f, AppearanceScaleMigration.migrateLegacyScale("extra_large", null)!!, 0.0001f)
        assertEquals(1.50f, AppearanceScaleMigration.migrateLegacyScale("huge", null)!!, 0.0001f)
        assertEquals(1.75f, AppearanceScaleMigration.migrateLegacyScale("custom", 1.75f)!!, 0.0001f)
        assertEquals(2.00f, AppearanceScaleMigration.migrateLegacyScale("custom", 4.00f)!!, 0.0001f)
        assertEquals(0.95f, AppearanceScaleMigration.migrateLegacyScale(null, 0.95f)!!, 0.0001f)
        assertNull(AppearanceScaleMigration.migrateLegacyScale(null, null))
    }

    @Test
    fun missingOrCorruptCustomOrDownloadedFontFallsBackToSystemDefault() {
        val corruptCustom = AppearanceSettings(
            scaleOverride = 1.15f,
            fontId = AppearanceFonts.CUSTOM_ID,
            fontDisplayName = "broken.ttf",
            customFontFileName = "broken.ttf",
            customFontInternalName = "user_font_broken.ttf",
            customFontHasDevanagari = false
        )

        val (resolvedInvalidCustom, customFellBack) = AppearanceFallbackResolver.resolveSafeFontState(
            settings = corruptCustom,
            isSelectedFileValid = false
        )
        assertTrue(customFellBack)
        assertEquals(AppearanceFonts.SYSTEM_DEFAULT_ID, resolvedInvalidCustom.fontId)
        assertEquals("", resolvedInvalidCustom.customFontFileName)
        assertEquals("", resolvedInvalidCustom.customFontInternalName)
        assertEquals(1.15f, resolvedInvalidCustom.scaleOverride!!, 0.0001f)

        val (resolvedValidCustom, customValidFellBack) = AppearanceFallbackResolver.resolveSafeFontState(
            settings = corruptCustom,
            isSelectedFileValid = true
        )
        assertFalse(customValidFellBack)
        assertEquals(AppearanceFonts.CUSTOM_ID, resolvedValidCustom.fontId)
        assertEquals("broken.ttf", resolvedValidCustom.resolvedFontName())

        val missingDownloaded = AppearanceSettings(
            scaleOverride = 1.25f,
            fontId = "roboto_slab",
            fontDisplayName = "Roboto Slab"
        )
        val (resolvedDownloadedFallback, downloadedFellBack) = AppearanceFallbackResolver.resolveSafeFontState(
            settings = missingDownloaded,
            isSelectedFileValid = false
        )
        assertTrue(downloadedFellBack)
        assertEquals(AppearanceFonts.SYSTEM_DEFAULT_ID, resolvedDownloadedFallback.fontId)
        assertEquals(1.25f, resolvedDownloadedFallback.scaleOverride!!, 0.0001f)

        val bundled = AppearanceSettings(fontId = AppearanceFonts.POPPINS_ID, fontDisplayName = "Poppins")
        val (resolvedBundled, bundledFellBack) = AppearanceFallbackResolver.resolveSafeFontState(
            settings = bundled,
            isSelectedFileValid = false
        )
        assertFalse(bundledFellBack)
        assertEquals("Poppins", resolvedBundled.resolvedFontName())
    }

    @Test
    fun fontValidatorRejectsCorruptFilesAndAcceptsSfntAndBundledFonts() {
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
            assertFalse(FontValidator.hasLatinCoverage(tempCorrupt.readBytes()))
            assertFalse(FontValidator.hasDevanagariCoverage(tempCorrupt.readBytes()))
            assertFalse(FontValidator.hasVariableWeightAxis(tempCorrupt.readBytes()))
        } finally {
            tempCorrupt.delete()
        }

        val candidates = listOf(
            File("src/main/res/font/poppins_regular.ttf"),
            File("app/src/main/res/font/poppins_regular.ttf")
        )
        val bundledFont = candidates.firstOrNull { it.exists() }
        if (bundledFont != null) {
            val bytes = bundledFont.readBytes()
            assertTrue(FontValidator.hasValidFontFile(bundledFont))
            assertTrue(FontValidator.hasLatinCoverage(bytes))
            assertTrue(FontValidator.hasDevanagariCoverage(bytes))
        }
    }

    @Test
    fun appearanceDownloadedFontsAndDraftsNeverLeakIntoSyncOrBackupDtos() {
        val forbiddenFragments = listOf(
            "appearance",
            "fontScale",
            "scalePreset",
            "scaleOverride",
            "fontOption",
            "fontId",
            "fontDisplayName",
            "customFont",
            "customScale",
            "downloadedFont",
            "draft",
            "playProtect"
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
                        "Unexpected local-only field ${field.name} on ${clazz.simpleName}",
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
