package com.dynobyte.mindscroll.decide

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.dynobyte.mindscroll.debug.DebugLog
import java.net.URI

private const val TAG = "MS_DECIDE"

/**
 * The only class in the app that starts an ACTION_VIEW intent.
 *
 * `launch` is called from the guidance card's primary-button listener and nowhere
 * else. Every URI is validated against [UrlSafety.isAllowedLaunchUri] before launching.
 */
class ActionLauncher(private val context: Context) {

    fun launch(uri: String) {
        val trimmed = uri.trim()
        if (!UrlSafety.isAllowedLaunchUri(trimmed)) {
            DebugLog.w(TAG, "ACTION_VIEW blocked unsafe uri")
            return
        }
        val stdUri = try {
            URI(trimmed)
        } catch (_: Throwable) {
            DebugLog.w(TAG, "ACTION_VIEW blocked malformed uri")
            return
        }
        val parsed = Uri.parse(trimmed)
        if (!parsed.scheme.equals(stdUri.scheme, ignoreCase = true) ||
            (parsed.scheme.equals("https", ignoreCase = true) &&
                !parsed.host.equals(stdUri.host, ignoreCase = true))
        ) {
            DebugLog.w(TAG, "ACTION_VIEW blocked uri parser mismatch")
            return
        }
        val intent = Intent(Intent.ACTION_VIEW, parsed)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            .apply {
                if (parsed.scheme.equals("https", ignoreCase = true)) {
                    addCategory(Intent.CATEGORY_BROWSABLE)
                }
            }
        try {
            context.startActivity(intent)
            DebugLog.i(TAG, "ACTION_VIEW launched")
        } catch (_: ActivityNotFoundException) {
            DebugLog.w(TAG, "ACTION_VIEW had no handler")
            Toast.makeText(context, "No app can open this link", Toast.LENGTH_SHORT).show()
        } catch (t: Throwable) {
            DebugLog.e(TAG, "ACTION_VIEW failed", t)
            Toast.makeText(context, "Could not open this link", Toast.LENGTH_SHORT).show()
        }
    }
}
