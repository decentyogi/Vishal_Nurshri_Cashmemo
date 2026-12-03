package com.vishalnursery.cashmemo.data.local

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Device-local preferences for in-app update UI notices.
 * Excluded from Android Auto Backup and never included in backups or sync payloads.
 */
class UpdaterPreferencesStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    private val _dontShowPlayProtectNotice = MutableStateFlow(
        prefs.getBoolean(KEY_DONT_SHOW_PLAY_PROTECT_NOTICE, false)
    )
    val dontShowPlayProtectNotice: StateFlow<Boolean> =
        _dontShowPlayProtectNotice.asStateFlow()

    fun shouldShowPlayProtectNotice(): Boolean =
        !prefs.getBoolean(KEY_DONT_SHOW_PLAY_PROTECT_NOTICE, false)

    fun setDontShowPlayProtectNotice(dontShow: Boolean) {
        prefs.edit().putBoolean(KEY_DONT_SHOW_PLAY_PROTECT_NOTICE, dontShow).apply()
        _dontShowPlayProtectNotice.value = dontShow
    }

    fun getDismissedUpdateVersion(): String =
        prefs.getString(KEY_DISMISSED_UPDATE_VERSION, "").orEmpty()

    fun setDismissedUpdateVersion(version: String) {
        prefs.edit().putString(KEY_DISMISSED_UPDATE_VERSION, version.trim()).apply()
    }

    companion object {
        const val PREFS_NAME = "vishal_updater_prefs"
        private const val KEY_DONT_SHOW_PLAY_PROTECT_NOTICE = "dont_show_play_protect_notice"
        private const val KEY_DISMISSED_UPDATE_VERSION = "dismissed_update_version"
    }
}
