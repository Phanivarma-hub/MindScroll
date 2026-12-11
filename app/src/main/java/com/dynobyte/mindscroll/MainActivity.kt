package com.dynobyte.mindscroll

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.dynobyte.mindscroll.collectors.CollectionService
import com.dynobyte.mindscroll.collectors.ForegroundTracker
import com.dynobyte.mindscroll.debug.HealthState
import com.dynobyte.mindscroll.interventions.InterventionCoordinator
import com.dynobyte.mindscroll.overlay.ExitMomentOverlayHost
import com.dynobyte.mindscroll.reels.ReelTracker
import com.dynobyte.mindscroll.ui.MindScrollRoot
import com.dynobyte.mindscroll.ui.theme.MindScrollTheme
import com.dynobyte.mindscroll.util.AppPrefs
import com.dynobyte.mindscroll.util.Permissions

class MainActivity : ComponentActivity() {
    private var pendingRoute by mutableStateOf<String?>(null)
    private val mainHandler = Handler(Looper.getMainLooper())
    private var activityVisible = false
    private var pendingFallbackCheck: Runnable? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pendingRoute = extractRequestedRoute(intent)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            MindScrollTheme {
                MindScrollRoot(
                    requestedRoute = pendingRoute,
                    onRequestedRouteHandled = { pendingRoute = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractRequestedRoute(intent)?.let { route ->
            pendingRoute = route
        }
    }

    override fun onResume() {
        super.onResume()
        activityVisible = true
        pendingFallbackCheck?.let { mainHandler.removeCallbacks(it) }
        pendingFallbackCheck = null
        ExitMomentOverlayHost.clearMindScrollClosed()
        // The accessibility collector skips our own package, so without this the
        // previous watched app would stay "foreground" while MindScroll is open.
        ForegroundTracker.update(packageName)
        ReelTracker.onForegroundChanged(packageName)
        // Re-arm after a process restart or a reboot. A user pause is stored and respected.
        if (AppPrefs.consentGiven.value && AppPrefs.collectionEnabled.value && !HealthState.collectionServiceRunning.value) {
            CollectionService.start(this)
        }
    }

    override fun onStop() {
        super.onStop()
        activityVisible = false
        if (isChangingConfigurations) return
        if (!Permissions.isScreenOn(this)) return

        ExitMomentOverlayHost.noteMindScrollClosed()
        val appCtx = applicationContext
        val fallback = Runnable {
            pendingFallbackCheck = null
            if (!activityVisible &&
                ExitMomentOverlayHost.wasMindScrollClosedRecently() &&
                Permissions.overlayGranted(appCtx) &&
                ForegroundTracker.current.value?.packageName == appCtx.packageName
            ) {
                ExitMomentOverlayHost.maybeShowOverlayFallback(appCtx)
            }
        }
        pendingFallbackCheck = fallback
        mainHandler.postDelayed(fallback, 450L)
    }

    override fun onDestroy() {
        pendingFallbackCheck?.let { mainHandler.removeCallbacks(it) }
        pendingFallbackCheck = null
        super.onDestroy()
    }

    private fun extractRequestedRoute(intent: Intent?): String? =
        intent?.getStringExtra(InterventionCoordinator.EXTRA_OPEN_ROUTE)
            ?.takeIf { it == InterventionCoordinator.ROUTE_INTERVENTIONS }
}
