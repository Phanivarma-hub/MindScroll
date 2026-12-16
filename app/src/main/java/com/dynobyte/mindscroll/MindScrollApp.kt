package com.dynobyte.mindscroll

import android.app.Activity
import android.app.Application
import android.os.Bundle
import app.rive.runtime.kotlin.core.Rive
import com.dynobyte.mindscroll.data.Repository
import com.dynobyte.mindscroll.data.WatchedApps
import com.dynobyte.mindscroll.debug.DebugLog
import com.dynobyte.mindscroll.logo.DynamicIconManager
import com.dynobyte.mindscroll.logo.MidnightResetWorker
import com.dynobyte.mindscroll.util.AppPrefs
import com.dynobyte.mindscroll.util.PackageLabels
import com.dynobyte.mindscroll.util.Permissions
import com.dynobyte.mindscroll.util.SoundEffects

class MindScrollApp : Application() {
    private var startedActivities = 0

    override fun onCreate() {
        super.onCreate()
        AppPrefs.init(this)
        SoundEffects.init(this)
        WatchedApps.init(this)
        PackageLabels.init(this)
        DynamicIconManager.init(this)
        MidnightResetWorker.scheduleNextMidnight(this)
        registerActivityLifecycleCallbacks(
            object : ActivityLifecycleCallbacks {
                override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {}
                override fun onActivityStarted(activity: Activity) {
                    val wasBackground = startedActivities == 0
                    startedActivities++
                    if (wasBackground && !activity.isChangingConfigurations) {
                        DynamicIconManager.onAppForegrounded()
                    }
                }
                override fun onActivityResumed(activity: Activity) {}
                override fun onActivityPaused(activity: Activity) {}
                override fun onActivityStopped(activity: Activity) {
                    startedActivities = (startedActivities - 1).coerceAtLeast(0)
                    if (startedActivities == 0 && !activity.isChangingConfigurations) {
                        DynamicIconManager.onAppBackgrounded()
                    }
                }
                override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
                override fun onActivityDestroyed(activity: Activity) {}
            }
        )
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
