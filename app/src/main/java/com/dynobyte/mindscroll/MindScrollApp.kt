package com.dynobyte.mindscroll

import android.app.Application
import com.dynobyte.mindscroll.data.Repository
import com.dynobyte.mindscroll.data.WatchedApps
import com.dynobyte.mindscroll.debug.DebugLog
import com.dynobyte.mindscroll.util.AppPrefs
import com.dynobyte.mindscroll.util.NotificationChannels
import com.dynobyte.mindscroll.util.PackageLabels
import com.dynobyte.mindscroll.util.Permissions

class MindScrollApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AppPrefs.init(this)
        WatchedApps.init(this)
        PackageLabels.init(this)
        NotificationChannels.create(this)
        DebugLog.verbose = BuildConfig.DEBUG && AppPrefs.verboseLogging.value
        DebugLog.i(
            "MS_UI",
            "MindScroll Base application started; collection=${AppPrefs.collectionEnabled.value}, " +
                "consent=${AppPrefs.consentGiven.value}"
        )
        Permissions.logPermissionStates(this)
        Repository.get(this)
    }
}
