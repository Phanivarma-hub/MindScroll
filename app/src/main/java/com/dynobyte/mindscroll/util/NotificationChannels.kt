package com.dynobyte.mindscroll.util

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import com.dynobyte.mindscroll.R

object NotificationChannels {
    const val COLLECTION_CHANNEL_ID = "mindscroll_collection"
    const val SCREEN_CAPTURE_CHANNEL_ID = "mindscroll_screen_capture"
    const val INTERVENTIONS_CHANNEL_ID = "mindscroll_interventions"

    fun create(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val collection = NotificationChannel(
            COLLECTION_CHANNEL_ID,
            context.getString(R.string.collection_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = context.getString(R.string.collection_channel_description)
            setShowBadge(false)
        }

        val capture = NotificationChannel(
            SCREEN_CAPTURE_CHANNEL_ID,
            context.getString(R.string.screen_capture_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = context.getString(R.string.screen_capture_channel_description)
            setShowBadge(false)
        }

        val interventions = NotificationChannel(
            INTERVENTIONS_CHANNEL_ID,
            context.getString(R.string.interventions_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.interventions_channel_description)
            setShowBadge(true)
        }

        manager.createNotificationChannel(collection)
        manager.createNotificationChannel(capture)
        manager.createNotificationChannel(interventions)
    }
}
