package com.vishalnursery.cashmemo

import android.app.Activity
import android.app.Application
import android.os.Bundle
import com.vishalnursery.cashmemo.data.local.AppearancePreferencesStore
import com.vishalnursery.cashmemo.data.local.CashmemoDatabase
import com.vishalnursery.cashmemo.data.local.DraftStore
import com.vishalnursery.cashmemo.data.local.SettingsDataStore
import com.vishalnursery.cashmemo.data.local.UpdaterPreferencesStore
import com.vishalnursery.cashmemo.data.ocr.GeminiVisionService
import com.vishalnursery.cashmemo.data.repository.CashmemoRepository
import com.vishalnursery.cashmemo.data.repository.NotesRepository
import com.vishalnursery.cashmemo.data.sync.SyncController

class CashmemoApplication : Application() {

    val database by lazy { CashmemoDatabase.getInstance(this) }
    val settingsDataStore by lazy { SettingsDataStore(this) }
    val appearancePreferencesStore by lazy { AppearancePreferencesStore(this) }
    val updaterPreferencesStore by lazy { UpdaterPreferencesStore(this) }
    val draftStore by lazy { DraftStore(this) }
    val syncController by lazy { SyncController(this, database, settingsDataStore) }
    val repository by lazy { CashmemoRepository(database, settingsDataStore, this, syncController) }
    val notesRepository by lazy { NotesRepository(database, syncController) }
    val geminiVisionService by lazy { GeminiVisionService(this) }

    private var startedActivityCount = 0
    private var suppressNextForeground = false

    override fun onCreate() {
        super.onCreate()
        // Preload device-local appearance preferences before first UI frame to avoid flicker
        appearancePreferencesStore
        draftStore
        syncController.initialize()
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit

            override fun onActivityStarted(activity: Activity) {
                if (startedActivityCount == 0) {
                    if (suppressNextForeground) {
                        suppressNextForeground = false
                    } else {
                        syncController.onAppForeground()
                    }
                }
                startedActivityCount++
            }

            override fun onActivityResumed(activity: Activity) = Unit

            override fun onActivityPaused(activity: Activity) {
                draftStore.flushAllBlocking()
            }

            override fun onActivityStopped(activity: Activity) {
                draftStore.flushAllBlocking()
                startedActivityCount = (startedActivityCount - 1).coerceAtLeast(0)
                if (startedActivityCount == 0) {
                    if (activity.isChangingConfigurations) {
                        suppressNextForeground = true
                    } else {
                        suppressNextForeground = false
                        syncController.onAppBackground()
                    }
                }
            }

            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {
                draftStore.flushAllBlocking()
            }

            override fun onActivityDestroyed(activity: Activity) = Unit
        })
    }
}
