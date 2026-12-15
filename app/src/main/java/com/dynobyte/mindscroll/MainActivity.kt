package com.dynobyte.mindscroll

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.dynobyte.mindscroll.collectors.ForegroundTracker
import com.dynobyte.mindscroll.learn.MaintenanceRuntime
import com.dynobyte.mindscroll.reels.ReelTracker
import com.dynobyte.mindscroll.ui.MindScrollRoot
import com.dynobyte.mindscroll.ui.theme.MindScrollTheme
import com.dynobyte.mindscroll.widget.WidgetUpdateDispatcher

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)

        var keepSystemSplash = true
        splashScreen.setKeepOnScreenCondition { keepSystemSplash }
        // Safety release in case Rive's async worker has not emitted Frame 0 within 450ms.
        window.decorView.postDelayed({ keepSystemSplash = false }, 450L)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            MindScrollTheme {
                MindScrollRoot(
                    onSplashFirstFrameReady = { keepSystemSplash = false }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // The accessibility collector skips our own package, so without this the
        // previous watched app would stay "foreground" while MindScroll is open.
        ForegroundTracker.update(packageName)
        ReelTracker.onForegroundChanged(packageName)
        MaintenanceRuntime.maybeRunNightly(this)
        WidgetUpdateDispatcher.refreshAll(this)
    }
}
