package com.dynobyte.mindscroll.util

import android.Manifest
import android.app.Activity
import android.app.AppOpsManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import androidx.core.app.NotificationManagerCompat
import com.dynobyte.mindscroll.collectors.ScrollWatcherService
import com.dynobyte.mindscroll.debug.DebugLog

object Permissions {
    private data class PermissionState(
        val accessibility: Boolean,
        val usageAccess: Boolean,
        val notifications: Boolean,
        val overlay: Boolean,
        val batteryUnrestricted: Boolean
    )

    private var lastState: PermissionState? = null

    fun accessibilityEnabled(context: Context): Boolean {
        return try {
            val master = Settings.Secure.getInt(
                context.contentResolver,
                Settings.Secure.ACCESSIBILITY_ENABLED,
                0
            ) == 1
            val enabledServices = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            val component = ComponentName(context, ScrollWatcherService::class.java)
            val flat = component.flattenToString()
            val short = component.flattenToShortString()
            master && enabledServices.split(':').any {
                it.equals(flat, ignoreCase = true) || it.equals(short, ignoreCase = true)
            }
        } catch (_: Throwable) {
            false
        }
    }

    fun usageAccessGranted(context: Context): Boolean {
        return try {
            val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                appOps.unsafeCheckOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(),
                    context.packageName
                )
            } else {
                @Suppress("DEPRECATION")
                appOps.checkOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(),
                    context.packageName
                )
            }
            mode == AppOpsManager.MODE_ALLOWED
        } catch (_: Throwable) {
            false
        }
    }

    fun notificationsGranted(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }

    fun overlayGranted(context: Context): Boolean = Settings.canDrawOverlays(context)

    fun batteryOptimizationIgnored(context: Context): Boolean {
        return try {
            val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
            powerManager.isIgnoringBatteryOptimizations(context.packageName)
        } catch (_: Throwable) {
            false
        }
    }

    fun isScreenOn(context: Context): Boolean {
        return try {
            val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
            powerManager.isInteractive
        } catch (_: Throwable) {
            true
        }
    }

    fun isImePackage(context: Context, packageName: String): Boolean {
        return try {
            val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            imm.enabledInputMethodList.any { it.packageName == packageName }
        } catch (_: Throwable) {
            false
        }
    }

    fun logPermissionStates(context: Context) {
        val current = PermissionState(
            accessibility = accessibilityEnabled(context),
            usageAccess = usageAccessGranted(context),
            notifications = notificationsGranted(context),
            overlay = overlayGranted(context),
            batteryUnrestricted = batteryOptimizationIgnored(context)
        )
        synchronized(this) {
            if (current != lastState) {
                lastState = current
                DebugLog.i(
                    "MS_PERM",
                    "Permission check: accessibility=${current.accessibility}, " +
                        "usageAccess=${current.usageAccess}, " +
                        "notifications=${current.notifications}, " +
                        "overlay=${current.overlay}, " +
                        "batteryUnrestricted=${current.batteryUnrestricted}"
                )
            }
        }
    }

    fun accessibilitySettingsIntent(): Intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)

    fun usageAccessSettingsIntent(context: Context): Intent =
        Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
        }

    fun overlaySettingsIntent(context: Context): Intent =
        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION).apply {
            data = Uri.parse("package:${context.packageName}")
        }

    fun batteryOptimizationSettingsIntent(): Intent =
        Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)

    fun appDetailsSettingsIntent(context: Context): Intent =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
        }

    fun notificationSettingsIntent(context: Context): Intent =
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        }

    fun safeStart(context: Context, intent: Intent): Boolean {
        return try {
            if (context !is Activity) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (t: ActivityNotFoundException) {
            DebugLog.e("MS_PERM", "No activity for intent ${intent.action}", t)
            false
        } catch (t: Throwable) {
            DebugLog.e("MS_PERM", "Failed to launch intent ${intent.action}", t)
            false
        }
    }
}
