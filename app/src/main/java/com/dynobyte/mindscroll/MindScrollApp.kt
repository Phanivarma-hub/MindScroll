package com.dynobyte.mindscroll

import android.app.Application
import app.rive.runtime.kotlin.core.Rive
import com.dynobyte.mindscroll.data.Repository
import com.dynobyte.mindscroll.data.WatchedApps
import com.dynobyte.mindscroll.debug.DebugLog
import com.dynobyte.mindscroll.util.AppPrefs
import com.dynobyte.mindscroll.util.PackageLabels
import com.dynobyte.mindscroll.util.Permissions
import com.dynobyte.mindscroll.util.SoundEffects

class MindScrollApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AppPrefs.init(this)
        SoundEffects.init(this)
        WatchedApps.init(this)
        PackageLabels.init(this)
        try {
            // WHY: rive-android 11.17.1 removes RiveInitializer from AndroidManifest via
            // tools:node="remove", so librive-android.so must be loaded explicitly on startup.
            Rive.init(this)
        } catch (t: Throwable) {
            DebugLog.e("MS_UI", "Rive initialization failed; static fallbacks will be used", t)
        }
        DebugLog.i(
            "MS_UI",
            "MindScroll Base application started; collection=${AppPrefs.collectionEnabled.value}, " +
                "consent=${AppPrefs.consentGiven.value}"
        )
        Permissions.logPermissionStates(this)
        Repository.get(this)
    }
}
