package com.dynobyte.mindscroll.util

import android.content.Context
import android.content.pm.PackageManager
import java.util.concurrent.ConcurrentHashMap

object PackageLabels {
    private lateinit var appContext: Context
    private val cache = ConcurrentHashMap<String, String>()

    fun init(context: Context) {
        if (::appContext.isInitialized) return
        appContext = context.applicationContext
    }

    fun label(packageName: String): String {
        cache[packageName]?.let { return it }
        val resolved = try {
            val info = appContext.packageManager.getApplicationInfo(packageName, 0)
            info.loadLabel(appContext.packageManager).toString()
        } catch (_: PackageManager.NameNotFoundException) {
            packageName
        } catch (_: Throwable) {
            packageName
        }
        cache[packageName] = resolved
        return resolved
    }

    fun clearCache() {
        cache.clear()
    }
}
