package com.dynobyte.mindscroll.collectors

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.inputmethod.InputMethodManager
import com.dynobyte.mindscroll.data.ClickEvent
import com.dynobyte.mindscroll.data.JsonCodec
import com.dynobyte.mindscroll.data.Repository
import com.dynobyte.mindscroll.data.ScrollEvent
import com.dynobyte.mindscroll.data.TextItem
import com.dynobyte.mindscroll.data.TextSnapshot
import com.dynobyte.mindscroll.data.WatchedApps
import com.dynobyte.mindscroll.debug.Counters
import com.dynobyte.mindscroll.debug.DebugLog
import com.dynobyte.mindscroll.debug.HealthState
import com.dynobyte.mindscroll.overlay.ReelOverlayController
import com.dynobyte.mindscroll.reels.ReelTracker
import com.dynobyte.mindscroll.util.AppPrefs
import com.dynobyte.mindscroll.util.Permissions
import java.security.MessageDigest
import java.util.ArrayDeque
import java.util.HashMap
import java.util.concurrent.atomic.AtomicLong

private const val TAG = "MS_R"

class ScrollWatcherService : AccessibilityService() {

    private data class TreeResult(
        val items: List<TextItem>,
        val nodesVisited: Int,
        val hash: String
    )

    private val lastScrollAt = HashMap<String, Long>()
    private val lastDumpAt = HashMap<String, Long>()
    private val lastDumpHash = HashMap<String, String>()

    private var imePackages: Set<String> = emptySet()
    private var lastImeRefresh = 0L
    private lateinit var repository: Repository
    private var overlayController: ReelOverlayController? = null

    private val handler = Handler(Looper.getMainLooper())
    private val rawScrollSeq = AtomicLong(System.currentTimeMillis())
    private var discoveryScheduled = false
    private var receiverRegistered = false

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    ReelTracker.onScreenOff()
                    DebugLog.i(TAG, "SCREEN_OFF")
                }

                Intent.ACTION_SCREEN_ON -> {
                    ReelTracker.onScreenOn()
                    DebugLog.i(TAG, "SCREEN_ON")
                }
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        repository = Repository.get(this)
        refreshImePackages()
        HealthState.setAccessibilityConnected(true)
        ReelTracker.attach(this, repository)
        // The receiver only reports future transitions; seed the current screen state.
        val power = getSystemService(Context.POWER_SERVICE) as PowerManager
        if (power.isInteractive) {
            ReelTracker.onScreenOn()
        } else {
            ReelTracker.onScreenOff()
        }
        overlayController?.detach()
        overlayController = ReelOverlayController(this).also { it.attach() }
        registerScreenReceiver()
        scheduleDiscovery()
        DebugLog.i("MS_A", "Accessibility service connected")
        DebugLog.i(
            "MS_PERM",
            "Accessibility connected; enabled=${Permissions.accessibilityEnabled(this)}"
        )
    }

    override fun onUnbind(intent: Intent?): Boolean {
        HealthState.setAccessibilityConnected(false)
        teardown()
        DebugLog.i("MS_A", "Accessibility service unbound")
        return super.onUnbind(intent)
    }

    override fun onInterrupt() {
        HealthState.setAccessibilityConnected(false)
        DebugLog.w("MS_A", "Accessibility service interrupted")
    }

    override fun onDestroy() {
        HealthState.setAccessibilityConnected(false)
        teardown()
        DebugLog.i("MS_A", "Accessibility service destroyed")
        super.onDestroy()
    }

    private fun teardown() {
        handler.removeCallbacksAndMessages(null)
        discoveryScheduled = false
        unregisterScreenReceiver()
        overlayController?.detach()
        overlayController = null
        ReelTracker.detach()
    }

    private fun registerScreenReceiver() {
        if (receiverRegistered) return
        try {
            registerReceiver(screenReceiver, IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_SCREEN_ON)
            })
            receiverRegistered = true
        } catch (t: Throwable) {
            DebugLog.e("MS_A", "Failed to register screen receiver", t)
        }
    }

    private fun unregisterScreenReceiver() {
        if (!receiverRegistered) return
        receiverRegistered = false
        try {
            unregisterReceiver(screenReceiver)
        } catch (_: Throwable) {
            // Already unregistered.
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        try {
            handleEvent(event)
        } catch (t: Throwable) {
            Counters.recordError()
            DebugLog.e("MS_A", "Unhandled accessibility event error", t)
        }
    }

    private fun handleEvent(event: AccessibilityEvent) {
        if (!AppPrefs.collectionEnabled.value) return

        val packageName = event.packageName?.toString()?.takeIf { it.isNotBlank() } ?: return
        if (packageName == this.packageName) return
        if (isIme(packageName)) return

        // Archived timestamps are always wall-clock epoch milliseconds. Durations
        // that stay inside the process use SystemClock.elapsedRealtime() instead.
        val timestamp = System.currentTimeMillis()

        val watched = WatchedApps.isWatched(packageName)
        val foregroundEvent = event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED ||
            event.eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED ||
            event.eventType == AccessibilityEvent.TYPE_VIEW_CLICKED ||
            // A watched app that keeps emitting content changes is still the active app;
            // this also seeds the foreground after the service reconnects.
            (watched && event.eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED)
        if (foregroundEvent && !isSystemUiPackage(packageName)) {
            ForegroundTracker.update(packageName, timestamp)
            // Any real foreground app change matters: an unwatched app also ends Reels
            // mode and should hide the overlay even though its events are not captured.
            ReelTracker.onForegroundChanged(packageName)
        }

        when (event.eventType) {
            AccessibilityEvent.TYPE_VIEW_SCROLLED -> {
                if (watched) {
                    recordScroll(event, packageName, timestamp)
                }
            }

            AccessibilityEvent.TYPE_VIEW_CLICKED -> {
                if (watched) {
                    recordClick(event, packageName, timestamp)
                }
            }

            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> {
                if (watched) {
                    dumpTreeIfAllowed(packageName, timestamp)
                    ReelTracker.onWindowChanged(packageName)
                }
            }
        }
    }

    private fun recordScroll(event: AccessibilityEvent, packageName: String, timestamp: Long) {
        val previous = lastScrollAt[packageName]
        val gapMs = previous?.let { (timestamp - it).coerceAtLeast(0) }
        lastScrollAt[packageName] = timestamp

        val deltaY = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            event.scrollDeltaY.toFloat()
        } else {
            null
        }
        val fromIndex = event.fromIndex.takeIf { it >= 0 }
        val toIndex = event.toIndex.takeIf { it >= 0 }
        val itemCount = event.itemCount.takeIf { it >= 0 }
        val seq = rawScrollSeq.incrementAndGet()

        repository.insertScroll(
            ScrollEvent(
                timestamp = timestamp,
                packageName = packageName,
                gapMs = gapMs,
                scrollDeltaY = deltaY,
                fromIndex = fromIndex,
                toIndex = toIndex,
                itemCount = itemCount,
                countedAsReel = false,
                rawScrollSeq = seq
            )
        )
        Counters.recordScroll(packageName, timestamp)
        ReelTracker.onScroll(
            packageName = packageName,
            toIndex = toIndex,
            rawScrollSeq = seq,
            eventElapsed = SystemClock.elapsedRealtime()
        )
        DebugLog.d(
            "MS_A",
            "SCROLL pkg=$packageName gap=${gapMs ?: "-"} delta=${deltaY ?: "-"} " +
                "from=${fromIndex ?: "-"} to=${toIndex ?: "-"} count=${itemCount ?: "-"} " +
                "seq=$seq"
        )
    }

    private fun recordClick(event: AccessibilityEvent, packageName: String, timestamp: Long) {
        val description = event.contentDescription?.toString()?.trim()?.takeIf { it.isNotEmpty() }
        val text = event.text.joinToString(" ").trim().takeIf { it.isNotEmpty() }
        val source = event.source
        val viewId = try {
            source?.viewIdResourceName
        } finally {
            try {
                source?.recycle()
            } catch (_: Throwable) {
                // Node was already recycled by the framework.
            }
        }
        val searchable = listOfNotNull(description, text).joinToString(" ")
        val isEngagement = ENGAGEMENT_REGEX.containsMatchIn(searchable)

        repository.insertClick(
            ClickEvent(
                timestamp = timestamp,
                packageName = packageName,
                contentDescription = description,
                text = text,
                viewId = viewId,
                isEngagement = isEngagement
            )
        )
        Counters.recordClick(packageName, timestamp)
        ReelTracker.onClick(
            packageName = packageName,
            viewId = viewId,
            text = text,
            contentDescription = description,
            timestampEpoch = timestamp
        )
        DebugLog.d(
            "MS_A",
            "CLICK pkg=$packageName engagement=$isEngagement " +
                "viewId=${viewId ?: "-"} text=${(text ?: description ?: "").take(120)}"
        )
    }

    private fun dumpTreeIfAllowed(packageName: String, timestamp: Long) {
        val now = SystemClock.elapsedRealtime()
        val last = lastDumpAt[packageName]
        if (last != null && now - last < DUMP_THROTTLE_MS) {
            Counters.recordThrottled()
            DebugLog.v("MS_A", "TEXT throttled pkg=$packageName reason=min-interval")
            return
        }
        lastDumpAt[packageName] = now

        val root = rootInActiveWindow ?: run {
            DebugLog.v("MS_A", "TEXT dump skipped pkg=$packageName reason=null-root")
            return
        }

        val rootPackage = try {
            root.packageName?.toString()
        } catch (_: Throwable) {
            null
        }
        if (rootPackage != null && (rootPackage == this.packageName || isIme(rootPackage))) {
            try {
                root.recycle()
            } catch (_: Throwable) {
                // Already recycled.
            }
            DebugLog.v("MS_A", "TEXT dump skipped pkg=$packageName reason=own-or-ime-root")
            return
        }

        val started = SystemClock.elapsedRealtime()
        val result = try {
            walkTree(root, packageName)
        } catch (t: Throwable) {
            Counters.recordError()
            DebugLog.e("MS_A", "Tree walk failed pkg=$packageName", t)
            return
        } finally {
            try {
                root.recycle()
            } catch (_: Throwable) {
                // Already recycled.
            }
        }
        val elapsed = SystemClock.elapsedRealtime() - started
        DebugLog.d(
            "MS_A",
            "TEXT dump pkg=$packageName nodes=${result.nodesVisited} " +
                "texts=${result.items.size} ms=$elapsed"
        )

        if (result.items.isEmpty()) return

        if (lastDumpHash[packageName] == result.hash) {
            Counters.recordDeduped()
            DebugLog.v("MS_A", "TEXT unchanged pkg=$packageName hash=${result.hash.take(12)}")
            return
        }
        lastDumpHash[packageName] = result.hash

        val hashtags = result.items
            .flatMap { item -> HASHTAG_REGEX.findAll(item.text).map { it.value }.toList() }
            .distinct()
            .joinToString(" ")
        val caption = result.items
            .map { it.text }
            .filter { it.length > 15 }
            .maxByOrNull { it.length }

        repository.insertText(
            TextSnapshot(
                timestamp = timestamp,
                packageName = packageName,
                itemsJson = JsonCodec.encodeTextItems(result.items),
                itemCount = result.items.size,
                hash = result.hash,
                hashtags = hashtags,
                caption = caption
            )
        )
        Counters.recordText(packageName, timestamp)
        DebugLog.d(
            "MS_A",
            "TEXT stored pkg=$packageName items=${result.items.size} " +
                "hashtags=${hashtags.ifBlank { "-" }} caption=${caption?.take(80) ?: "-"}"
        )
    }

    private fun scheduleDiscovery() {
        if (discoveryScheduled) return
        discoveryScheduled = true
        handler.postDelayed(discoveryRunnable, DISCOVERY_INTERVAL_MS)
    }

    private val discoveryRunnable = object : Runnable {
        override fun run() {
            if (!discoveryScheduled) return
            try {
                // Keeps per-minute metrics fresh even when nothing scrolls.
                ReelTracker.tick()
                if (AppPrefs.discoveryMode.value && AppPrefs.collectionEnabled.value) {
                    runDiscoveryDump()
                }
            } catch (t: Throwable) {
                DebugLog.e(TAG, "Discovery dump failed", t)
            }
            handler.postDelayed(this, DISCOVERY_INTERVAL_MS)
        }
    }

    private fun runDiscoveryDump() {
        val foreground = ForegroundTracker.current.value?.packageName
        if (foreground == null || foreground == this.packageName || isIme(foreground)) {
            DebugLog.d(TAG, "DISCOVERY skipped reason=no-watched-foreground")
            return
        }
        if (!WatchedApps.isWatched(foreground)) {
            DebugLog.d(TAG, "DISCOVERY skipped reason=not-watched pkg=$foreground")
            return
        }

        val root = rootInActiveWindow ?: run {
            DebugLog.d(TAG, "DISCOVERY skipped reason=no-root")
            return
        }
        try {
            val rootPackage = try {
                root.packageName?.toString()
            } catch (_: Throwable) {
                null
            }
            if (rootPackage != null && rootPackage != foreground) {
                DebugLog.d(
                    TAG,
                    "DISCOVERY skipped reason=root-mismatch pkg=$foreground root=$rootPackage"
                )
                return
            }
            val lines = StringBuilder()
            lines.append("DISCOVERY pkg=$foreground\n")
            val visited = intArrayOf(0)
            walkDiscovery(root, 0, lines, visited)
            lines.append("DISCOVERY end nodes=${visited[0]}")
            DebugLog.i(TAG, lines.toString())
        } finally {
            try {
                root.recycle()
            } catch (_: Throwable) {
                // Already recycled.
            }
        }
    }

    private fun walkDiscovery(
        node: AccessibilityNodeInfo,
        depth: Int,
        out: StringBuilder,
        visited: IntArray
    ) {
        if (depth > DISCOVERY_MAX_DEPTH || visited[0] >= DISCOVERY_MAX_NODES) return
        try {
            visited[0]++
            val viewId = node.viewIdResourceName ?: "-"
            val className = node.className?.toString() ?: "-"
            val text = (node.text?.toString() ?: node.contentDescription?.toString() ?: "")
                .trim()
                .replace('\n', ' ')
                .take(CONTENT_PREVIEW_CHARS)
                .ifBlank { "-" }
            if (node.isVisibleToUser) {
                val rect = android.graphics.Rect()
                node.getBoundsInScreen(rect)
                out.append("  [").append(depth).append("] ")
                out.append("id=").append(viewId).append(' ')
                out.append("cls=").append(className).append(' ')
                out.append("text=").append(text).append(' ')
                out.append("bounds=").append(rect.toShortString()).append('\n')
            }
            if (depth < DISCOVERY_MAX_DEPTH) {
                for (index in 0 until node.childCount) {
                    val child = try {
                        node.getChild(index)
                    } catch (_: Throwable) {
                        null
                    } ?: continue
                    try {
                        walkDiscovery(child, depth + 1, out, visited)
                    } finally {
                        try {
                            child.recycle()
                        } catch (_: Throwable) {
                            // Already recycled.
                        }
                    }
                }
            }
        } catch (_: Throwable) {
            // Ignore detached nodes during discovery.
        }
    }

    private fun walkTree(root: AccessibilityNodeInfo, packageName: String): TreeResult {
        val items = ArrayList<TextItem>(64)
        val seen = HashSet<String>()
        val queue = ArrayDeque<Pair<AccessibilityNodeInfo, Int>>()
        queue.addLast(root to 0)
        var visited = 0

        while (queue.isNotEmpty() && visited < MAX_NODES) {
            val (node, depth) = queue.removeFirst()
            visited++
            try {
                if (node.isPassword) {
                    DebugLog.v("MS_A", "Skipping password node pkg=$packageName")
                    continue
                }

                val text = node.text?.toString()?.trim()?.takeIf { it.isNotEmpty() }
                val description = node.contentDescription?.toString()?.trim()
                    ?.takeIf { it.isNotEmpty() }
                val className = node.className?.toString()
                val viewId = node.viewIdResourceName
                val combined = listOfNotNull(text, description).joinToString(" ").trim()

                if (combined.isNotEmpty()) {
                    val key = "$combined|$className|$viewId"
                    if (seen.add(key)) {
                        items.add(TextItem(combined, className, viewId))
                        if (DebugLog.verbose) {
                            DebugLog.v(
                                "MS_A",
                                "node pkg=$packageName depth=$depth class=$className " +
                                    "viewId=$viewId text=${combined.take(80)}"
                            )
                        }
                    }
                }

                if (depth < MAX_DEPTH) {
                    for (index in 0 until node.childCount) {
                        val child = try {
                            node.getChild(index)
                        } catch (t: Throwable) {
                            Counters.recordError()
                            DebugLog.e("MS_A", "getChild failed pkg=$packageName index=$index", t)
                            null
                        }
                        if (child != null) {
                            queue.addLast(child to depth + 1)
                        }
                    }
                }
            } catch (t: Throwable) {
                Counters.recordError()
                DebugLog.e("MS_A", "Node read failed pkg=$packageName", t)
            } finally {
                if (node !== root) {
                    try {
                        node.recycle()
                    } catch (_: Throwable) {
                        // Already recycled.
                    }
                }
            }
        }

        while (queue.isNotEmpty()) {
            val (node, _) = queue.removeFirst()
            if (node !== root) {
                try {
                    node.recycle()
                } catch (_: Throwable) {
                    // Already recycled.
                }
            }
        }

        val hash = sha256(
            items.joinToString("\n") { "${it.className}|${it.viewId}|${it.text}" }
        )
        return TreeResult(items, visited, hash)
    }

    private fun refreshImePackages() {
        imePackages = try {
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            imm.enabledInputMethodList.map { it.packageName }.toSet()
        } catch (t: Throwable) {
            DebugLog.e("MS_A", "Failed to read enabled IME list", t)
            emptySet()
        }
        lastImeRefresh = SystemClock.elapsedRealtime()
    }

    private fun isIme(packageName: String): Boolean {
        if (SystemClock.elapsedRealtime() - lastImeRefresh > 60_000L) {
            refreshImePackages()
        }
        return imePackages.contains(packageName)
    }

    /**
     * System panels (status bar clock updates, permission dialogs, the notification shade)
     * must not be treated as a foreground app switch. The IME is handled separately.
     */
    private fun isSystemUiPackage(packageName: String): Boolean =
        packageName == "com.android.systemui" ||
            packageName == "android" ||
            packageName.contains("permissioncontroller")

    private fun sha256(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it.toInt() and 0xff) }
    }

    companion object {
        private const val MAX_DEPTH = 40
        private const val MAX_NODES = 600
        private const val DUMP_THROTTLE_MS = 1000L
        private const val DISCOVERY_INTERVAL_MS = 2_000L
        private const val DISCOVERY_MAX_DEPTH = 30
        private const val DISCOVERY_MAX_NODES = 250
        private const val CONTENT_PREVIEW_CHARS = 40
        private val ENGAGEMENT_REGEX =
            Regex("(like|comment|share|save|follow|subscribe|repost)", RegexOption.IGNORE_CASE)
        private val HASHTAG_REGEX = Regex("#[\\p{L}\\p{N}_]+")
    }
}
