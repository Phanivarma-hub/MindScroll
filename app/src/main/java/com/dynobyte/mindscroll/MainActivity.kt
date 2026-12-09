package com.dynobyte.mindscroll

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.dynobyte.mindscroll.collectors.ForegroundTracker
import com.dynobyte.mindscroll.reels.ReelTracker
import com.dynobyte.mindscroll.ui.MindScrollRoot
import com.dynobyte.mindscroll.ui.theme.MindScrollTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MindScrollTheme {
                MindScrollRoot()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // The accessibility collector skips our own package, so without this the
        // previous watched app would stay "foreground" while MindScroll is open.
        ForegroundTracker.update(packageName)
        ReelTracker.onForegroundChanged(packageName)
    }
}
