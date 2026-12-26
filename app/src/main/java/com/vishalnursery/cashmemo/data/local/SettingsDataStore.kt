package com.vishalnursery.cashmemo.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.vishalnursery.cashmemo.domain.model.BillExportLayout
import com.vishalnursery.cashmemo.domain.model.BusinessSettings
import com.vishalnursery.cashmemo.domain.model.RateNameStyle
import com.vishalnursery.cashmemo.domain.model.ScanEngine
import com.vishalnursery.cashmemo.domain.model.TranslationMode
import com.vishalnursery.cashmemo.domain.model.normalized
import com.vishalnursery.cashmemo.domain.util.BillPagination
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "vishal_cashmemo_settings")

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val SHOP_NAME_HINDI = stringPreferencesKey("shop_name_hindi")
        val SHOP_NAME_ENGLISH = stringPreferencesKey("shop_name_english")
        val TAGLINE = stringPreferencesKey("tagline")
        val PHONE = stringPreferencesKey("phone")
        val EMAIL = stringPreferencesKey("email")
        val ADDRESS_LINE1 = stringPreferencesKey("address_line_1")
        val ADDRESS_LINE2 = stringPreferencesKey("address_line_2")
        val GSTIN = stringPreferencesKey("gstin")
        val CURRENCY_SYMBOL = stringPreferencesKey("currency_symbol")
        val MEMO_PREFIX = stringPreferencesKey("memo_prefix")
        val NEXT_MEMO_NUMBER = intPreferencesKey("next_memo_number")
        val NEXT_ORDER_NUMBER = intPreferencesKey("next_order_number")
        val DEFAULT_TAX_PCT = doublePreferencesKey("default_tax_pct")
        val ENABLE_TAX = booleanPreferencesKey("enable_tax")
        val TAX_TYPE = stringPreferencesKey("tax_type")
        val UPI_VPA = stringPreferencesKey("upi_vpa")
        val UPI_DEFAULT_NOTE = stringPreferencesKey("upi_default_note")
        val SIGNER_NAME = stringPreferencesKey("signer_name")
        val TERMS_NOTE = stringPreferencesKey("terms_note")
        val SERVER_BASE_URL = stringPreferencesKey("server_base_url")
        val AUTO_SYNC_ENABLED = booleanPreferencesKey("auto_sync_enabled")
        val GEMINI_API_KEY = stringPreferencesKey("gemini_api_key")
        val GEMINI_MODEL = stringPreferencesKey("gemini_model")
        val TRANSLATION_MODE = stringPreferencesKey("translation_mode")
        val BILL_EXPORT_LAYOUT = stringPreferencesKey("bill_export_layout")
        val ITEMS_PER_PAGE = intPreferencesKey("items_per_page")
        val ASK_ITEMS_PER_PAGE_ON_EXPORT = booleanPreferencesKey("ask_items_per_page_on_export")
        val SCAN_ENGINE = stringPreferencesKey("scan_engine")
        val RATE_NAME_STYLE = stringPreferencesKey("rate_name_style")
        val LAST_SYNC_STATUS = stringPreferencesKey("last_sync_status")
    }

    private val defaults = BusinessSettings()

    val settingsFlow: Flow<BusinessSettings> = context.settingsDataStore.data.map { prefs ->
        BusinessSettings(
            shopNameHindi = prefs[Keys.SHOP_NAME_HINDI] ?: defaults.shopNameHindi,
            shopNameEnglish = prefs[Keys.SHOP_NAME_ENGLISH] ?: defaults.shopNameEnglish,
            tagline = prefs[Keys.TAGLINE] ?: defaults.tagline,
            phone = prefs[Keys.PHONE] ?: defaults.phone,
            email = prefs[Keys.EMAIL] ?: defaults.email,
            addressLine1 = prefs[Keys.ADDRESS_LINE1] ?: defaults.addressLine1,
            addressLine2 = prefs[Keys.ADDRESS_LINE2] ?: defaults.addressLine2,
            gstin = prefs[Keys.GSTIN]?.trim()?.uppercase()?.takeUnless { it.isBlank() || it.equals("NaN", ignoreCase = true) || it.equals("N/A", ignoreCase = true) } ?: defaults.gstin,
            currencySymbol = prefs[Keys.CURRENCY_SYMBOL] ?: defaults.currencySymbol,
            memoPrefix = prefs[Keys.MEMO_PREFIX] ?: defaults.memoPrefix,
            nextMemoNumber = prefs[Keys.NEXT_MEMO_NUMBER] ?: defaults.nextMemoNumber,
            nextOrderNumber = prefs[Keys.NEXT_ORDER_NUMBER] ?: defaults.nextOrderNumber,
            defaultTaxPercentage = prefs[Keys.DEFAULT_TAX_PCT] ?: defaults.defaultTaxPercentage,
            enableTax = prefs[Keys.ENABLE_TAX] ?: defaults.enableTax,
            taxType = prefs[Keys.TAX_TYPE] ?: defaults.taxType,
            upiVpa = prefs[Keys.UPI_VPA]?.trim() ?: defaults.upiVpa,
            upiDefaultNote = prefs[Keys.UPI_DEFAULT_NOTE] ?: defaults.upiDefaultNote,
            signerName = prefs[Keys.SIGNER_NAME] ?: defaults.signerName,
            termsNote = prefs[Keys.TERMS_NOTE]?.takeIf { it.isNotBlank() } ?: defaults.termsNote,
            serverBaseUrl = prefs[Keys.SERVER_BASE_URL] ?: defaults.serverBaseUrl,
            autoSyncEnabled = prefs[Keys.AUTO_SYNC_ENABLED] ?: defaults.autoSyncEnabled,
            geminiApiKey = prefs[Keys.GEMINI_API_KEY] ?: defaults.geminiApiKey,
            geminiModel = prefs[Keys.GEMINI_MODEL]?.takeIf { it.isNotBlank() } ?: defaults.geminiModel,
            translationMode = TranslationMode.fromWire(prefs[Keys.TRANSLATION_MODE]),
            billExportLayout = BillExportLayout.fromWire(prefs[Keys.BILL_EXPORT_LAYOUT]),
            itemsPerPage = prefs[Keys.ITEMS_PER_PAGE]?.let { BillPagination.clamp(it) },
            askItemsPerPageOnExport = prefs[Keys.ASK_ITEMS_PER_PAGE_ON_EXPORT] ?: defaults.askItemsPerPageOnExport,
            scanEngine = ScanEngine.fromWire(prefs[Keys.SCAN_ENGINE]),
            rateNameStyle = RateNameStyle.fromWire(prefs[Keys.RATE_NAME_STYLE])
        )
    }

    val lastSyncStatusFlow: Flow<String> = context.settingsDataStore.data.map { prefs ->
        prefs[Keys.LAST_SYNC_STATUS] ?: "Never synced"
    }

    suspend fun saveLastSyncStatus(status: String) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.LAST_SYNC_STATUS] = status
        }
    }

    suspend fun getSettingsOnce(): BusinessSettings = settingsFlow.first()

    suspend fun saveSettings(settings: BusinessSettings) {
        val normalized = settings.normalized()
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.SHOP_NAME_HINDI] = normalized.shopNameHindi
            prefs[Keys.SHOP_NAME_ENGLISH] = normalized.shopNameEnglish
            prefs[Keys.TAGLINE] = normalized.tagline
            prefs[Keys.PHONE] = normalized.phone
            prefs[Keys.EMAIL] = normalized.email
            prefs[Keys.ADDRESS_LINE1] = normalized.addressLine1
            prefs[Keys.ADDRESS_LINE2] = normalized.addressLine2
            prefs[Keys.GSTIN] = normalized.gstin
            prefs[Keys.CURRENCY_SYMBOL] = normalized.currencySymbol
            prefs[Keys.MEMO_PREFIX] = normalized.memoPrefix
            prefs[Keys.NEXT_MEMO_NUMBER] = normalized.nextMemoNumber
            prefs[Keys.NEXT_ORDER_NUMBER] = normalized.nextOrderNumber
            prefs[Keys.DEFAULT_TAX_PCT] = normalized.defaultTaxPercentage
            prefs[Keys.ENABLE_TAX] = normalized.enableTax
            prefs[Keys.TAX_TYPE] = normalized.taxType
            prefs[Keys.UPI_VPA] = normalized.upiVpa
            prefs[Keys.UPI_DEFAULT_NOTE] = normalized.upiDefaultNote
            prefs[Keys.SIGNER_NAME] = normalized.signerName
            prefs[Keys.TERMS_NOTE] = normalized.termsNote
            prefs[Keys.SERVER_BASE_URL] = normalized.serverBaseUrl
            prefs[Keys.AUTO_SYNC_ENABLED] = normalized.autoSyncEnabled
            prefs[Keys.GEMINI_API_KEY] = normalized.geminiApiKey
            prefs[Keys.GEMINI_MODEL] = normalized.geminiModel
            prefs[Keys.TRANSLATION_MODE] = normalized.translationMode.wireValue
            prefs[Keys.BILL_EXPORT_LAYOUT] = normalized.billExportLayout.wireValue
            if (normalized.itemsPerPage != null) {
                prefs[Keys.ITEMS_PER_PAGE] = normalized.itemsPerPage
            } else {
                prefs.remove(Keys.ITEMS_PER_PAGE)
            }
            prefs[Keys.ASK_ITEMS_PER_PAGE_ON_EXPORT] = normalized.askItemsPerPageOnExport
            prefs[Keys.SCAN_ENGINE] = normalized.scanEngine.wireValue
            prefs[Keys.RATE_NAME_STYLE] = normalized.rateNameStyle.wireValue
        }
    }

    suspend fun incrementNextMemoIfNeeded(usedMemoNumber: String) {
        val digits = usedMemoNumber.filter { it.isDigit() }.toIntOrNull() ?: return
        context.settingsDataStore.edit { prefs ->
            val current = prefs[Keys.NEXT_MEMO_NUMBER] ?: defaults.nextMemoNumber
            if (digits >= current) {
                prefs[Keys.NEXT_MEMO_NUMBER] = digits + 1
            }
        }
    }

    suspend fun incrementNextOrderIfNeeded(usedOrderNumber: String) {
        val digits = usedOrderNumber.filter { it.isDigit() }.toIntOrNull() ?: return
        context.settingsDataStore.edit { prefs ->
            val current = prefs[Keys.NEXT_ORDER_NUMBER] ?: defaults.nextOrderNumber
            if (digits >= current) {
                prefs[Keys.NEXT_ORDER_NUMBER] = digits + 1
            }
        }
    }
}
