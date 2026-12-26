package com.vishalnursery.cashmemo.ui.components

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.printToString
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.vishalnursery.cashmemo.domain.model.AppearanceSettings
import com.vishalnursery.cashmemo.domain.model.BillExportLayout
import com.vishalnursery.cashmemo.domain.model.BusinessSettings
import com.vishalnursery.cashmemo.domain.model.CashMemo
import com.vishalnursery.cashmemo.domain.model.MemoItem
import com.vishalnursery.cashmemo.domain.util.BillPagination
import com.vishalnursery.cashmemo.ui.screens.SettingsScreen
import com.vishalnursery.cashmemo.ui.theme.CashmemoTheme
import com.vishalnursery.cashmemo.ui.theme.LocalAppFontScale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class PageSetupBottomSheetTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun memoWithItems(count: Int): CashMemo = CashMemo(
        id = "m_$count",
        memoNumber = "1050",
        items = List(count) { i -> MemoItem(id = "it_$i", serialNo = i + 1, description = "Plant #${i + 1}", quantity = 1.0, rate = 10.0) }
    )

    @Test
    fun shouldPromptPageSetupOnlyForMultiPageBillsWhenEnabled() {
        val enabledClassic = BusinessSettings(billExportLayout = BillExportLayout.CLASSIC_NURSERY, askItemsPerPageOnExport = true)
        assertFalse(shouldPromptPageSetup(memoWithItems(0), enabledClassic))
        assertFalse(shouldPromptPageSetup(memoWithItems(15), enabledClassic))
        assertTrue(shouldPromptPageSetup(memoWithItems(16), enabledClassic))

        // Overriding to 16 items per page makes 16 items a single page -> no prompt
        val override16 = enabledClassic.copy(itemsPerPage = 16)
        assertFalse(shouldPromptPageSetup(memoWithItems(16), override16))
        assertTrue(shouldPromptPageSetup(memoWithItems(17), override16))

        // Disabled setting never prompts
        val disabled = enabledClassic.copy(askItemsPerPageOnExport = false)
        assertFalse(shouldPromptPageSetup(memoWithItems(32), disabled))
    }

    @Test
    fun pageSetupFitChipAndRememberDefaultWorkAndGuardDoubleTap() {
        val confirmations = mutableListOf<Pair<Int, Boolean>>()
        composeRule.setContent {
            CashmemoTheme {
                PageSetupBottomSheetContent(
                    action = PageSetupExportAction.SHARE_PDF,
                    itemCount = 32,
                    layout = BillExportLayout.CLASSIC_NURSERY,
                    initialPerPage = 15,
                    onConfirm = { chosen, remember -> confirmations.add(chosen to remember) },
                    onCancel = {}
                )
            }
        }

        composeRule.onNodeWithText("Page Setup").assertIsDisplayed()
        composeRule.onNodeWithText("32 items \u2022 3 pages (15 + 15 + 2)").assertIsDisplayed()
        composeRule.onNodeWithText("Fit In 2 Pages").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("32 items \u2022 2 pages (16 + 16)").assertIsDisplayed()
        composeRule.onNodeWithText("Remember As Default").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Share PDF").performClick()
        composeRule.onNodeWithText("Share PDF").performClick()
        composeRule.waitForIdle()

        assertEquals(listOf(16 to true), confirmations)
    }

    @Test
    fun pageSetupClampsTypedValueOnConfirmAtLargeScale320dp() {
        val confirmations = mutableListOf<Pair<Int, Boolean>>()
        composeRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(baseDensity.density, fontScale = 2.0f),
                LocalAppFontScale provides 2.0f
            ) {
                CashmemoTheme(appearance = AppearanceSettings(scaleOverride = 2.0f)) {
                    Box(modifier = Modifier.width(320.dp)) {
                        PageSetupBottomSheetContent(
                            action = PageSetupExportAction.PRINT,
                            itemCount = 32,
                            layout = BillExportLayout.CLASSIC_NURSERY,
                            initialPerPage = 15,
                            onConfirm = { chosen, remember -> confirmations.add(chosen to remember) },
                            onCancel = {}
                        )
                    }
                }
            }
        }

        composeRule.onNodeWithContentDescription("Items Per Page Value").performTextReplacement("2")
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Print").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals(listOf(BillPagination.MIN_ITEMS_PER_PAGE to false), confirmations)
    }

    @Test
    fun settingsShopSectionShowsItemsPerPageStepperAndUpdatesLayoutDefault() {
        val savedSettings = mutableListOf<BusinessSettings>()
        composeRule.setContent {
            CashmemoTheme(appearance = AppearanceSettings(scaleOverride = 1.0f)) {
                Box(modifier = Modifier.size(400.dp, 800.dp)) {
                    SettingsScreen(
                        settings = BusinessSettings(),
                        isSyncing = false,
                        syncProgressText = null,
                        lastSyncStatus = "Never synced",
                        dryRunPreview = null,
                        availableFlashModels = emptyList(),
                        isDetectingModels = false,
                        safetySnapshots = emptyList(),
                        onSaveSettings = { s, cb ->
                            savedSettings.add(s)
                            cb(true)
                        },
                        onSavePermanentQr = { _, _, _ -> },
                        onDetectFlashModels = {},
                        onTestConnection = {},
                        onRequestSync = { _, _ -> },
                        onConfirmDryRun = {},
                        onDismissDryRun = {},
                        onRestoreSnapshot = {},
                        onExportJsonBackup = {},
                        onImportJsonBackup = {},
                        onClose = {}
                    )
                }
            }
        }

        composeRule.onNodeWithText("Shop & Bill").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Default for this layout is 15").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Reset To Default").performScrollTo().assertIsNotEnabled()
        composeRule.onNodeWithText("Ask Before Exporting Multi-Page Bills").performScrollTo().assertIsDisplayed()

        // Switch layout chip to Modern Receipt -> default helper updates to 16 while custom override stays unset
        composeRule.onNodeWithText("Modern Receipt").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Default for this layout is 16").performScrollTo().assertIsDisplayed()

        // Step +1 -> 17 -> Reset To Default becomes enabled; save and assert SettingsScreen emits 17
        composeRule.onNodeWithContentDescription("Increase Items Per Page").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Reset To Default").performScrollTo().assertIsEnabled()
        composeRule.onNodeWithText("Ask Before Exporting Multi-Page Bills").performScrollTo().performClick()
        composeRule.waitForIdle()
        if (composeRule.onAllNodesWithText("Save").fetchSemanticsNodes().isEmpty()) {
            val tree = composeRule.onRoot().printToString().replace("\n", " | ")
            println("Caused by: SETTINGS_TREE=$tree")
        }
        composeRule.onNodeWithText("Save").performClick()
        composeRule.waitForIdle()

        assertEquals(1, savedSettings.size)
        assertEquals(BillExportLayout.MODERN_RECEIPT, savedSettings[0].billExportLayout)
        assertEquals(17, savedSettings[0].itemsPerPage)
        assertFalse(savedSettings[0].askItemsPerPageOnExport)

        // Reset clears back to null
        composeRule.onNodeWithText("Reset To Default").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Reset To Default").assertIsNotEnabled()
    }
}
