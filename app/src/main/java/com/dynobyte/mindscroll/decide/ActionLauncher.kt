package com.dynobyte.mindscroll.decide

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.dynobyte.mindscroll.debug.DebugLog
import com.dynobyte.mindscroll.understand.ReelDigest

private const val TAG = "MS_DECIDE"

/** URI templates from `docs/BUILD_PROMPT.md` step 3. Every value is encoded. */
object ActionUris {

    fun forArm(arm: ActionArm, digest: ReelDigest?): String? = when (arm) {
        ActionArm.OPEN_AUTHOR -> digest?.author
            ?.takeIf { it.isNotBlank() }
            ?.let { "https://www.instagram.com/${Uri.encode(it)}/" }

        ActionArm.SEARCH_TOPIC_YOUTUBE -> digest?.topic
            ?.takeIf { it.isNotBlank() }
            ?.let { "https://www.youtube.com/results?search_query=${Uri.encode(it)}" }

        ActionArm.MAPS_PLACE -> digest?.place
            ?.takeIf { it.isNotBlank() }
            ?.let { "geo:0,0?q=${Uri.encode(it)}" }

        ActionArm.OPEN_HASHTAG -> digest?.hashtags
            ?.firstOrNull { it.isNotBlank() }
            ?.let { "https://www.instagram.com/explore/tags/${Uri.encode(it)}/" }

        ActionArm.SAVE_LOCAL, ActionArm.DO_NOTHING -> null
    }
}

/**
 * The only class in the app that starts an ACTION_VIEW intent.
 *
 * `launch` is called from the guidance card's primary-button listener and nowhere
 * else. There is no timer, no dwell hook and no automatic call.
 */
class ActionLauncher(private val context: Context) {

    fun launch(uri: String) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(uri))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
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
