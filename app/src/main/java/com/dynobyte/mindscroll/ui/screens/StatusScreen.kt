package com.dynobyte.mindscroll.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Context
import android.media.projection.MediaProjectionManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dynobyte.mindscroll.collectors.ScreenOcrService
import com.dynobyte.mindscroll.data.WatchedApps
import com.dynobyte.mindscroll.ui.MetricChip
import com.dynobyte.mindscroll.ui.MindScrollViewModel
import com.dynobyte.mindscroll.ui.RowStatus
import com.dynobyte.mindscroll.ui.ScreenScaffold
import com.dynobyte.mindscroll.ui.SectionCard
import com.dynobyte.mindscroll.ui.StatusGlyph
import com.dynobyte.mindscroll.ui.StatusRow
import com.dynobyte.mindscroll.util.PackageLabels
import com.dynobyte.mindscroll.util.Permissions
import com.dynobyte.mindscroll.util.TimeFormat

@Composable
fun StatusScreen(viewModel: MindScrollViewModel) {
    val context = LocalContext.current

    val consentGiven by viewModel.consentGiven.collectAsStateWithLifecycle()
    val collectionEnabled by viewModel.collectionEnabled.collectAsStateWithLifecycle()
    val overlayEnabled by viewModel.overlayEnabled.collectAsStateWithLifecycle()
    val watchedEnabled by viewModel.watchedEnabled.collectAsStateWithLifecycle()
    val customPackages by viewModel.customPackages.collectAsStateWithLifecycle()
    val counters by viewModel.counters.collectAsStateWithLifecycle()
    val foreground by viewModel.foreground.collectAsStateWithLifecycle()
    val accessibilityConnected by viewModel.accessibilityConnected.collectAsStateWithLifecycle()
    val screenCaptureRunning by viewModel.screenCaptureRunning.collectAsStateWithLifecycle()
    val lastOcrAt by viewModel.lastOcrAt.collectAsStateWithLifecycle()
    val serviceRunning by viewModel.collectionServiceRunning.collectAsStateWithLifecycle()
    val reelsStats by viewModel.reelsStats.collectAsStateWithLifecycle()
    val overlayAttached by viewModel.overlayAttached.collectAsStateWithLifecycle()
    val overlayDetailed by viewModel.overlayDetailed.collectAsStateWithLifecycle()
    val overlayUseSystemWindow by viewModel.overlayUseSystemWindow.collectAsStateWithLifecycle()
    val overlayShowAlways by viewModel.overlayShowAlways.collectAsStateWithLifecycle()

    var permissionRefresh by remember { mutableIntStateOf(0) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                permissionRefresh++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val accessibilityGranted = remember(permissionRefresh) {
        Permissions.accessibilityEnabled(context)
    }
    val usageGranted = remember(permissionRefresh) {
        Permissions.usageAccessGranted(context)
    }
    val notificationsGranted = remember(permissionRefresh) {
        Permissions.notificationsGranted(context)
    }
    val overlayGranted = remember(permissionRefresh) {
        Permissions.overlayGranted(context)
    }
    val batteryUnrestricted = remember(permissionRefresh) {
        Permissions.batteryOptimizationIgnored(context)
    }

    var usageTotals by remember { mutableStateOf<Map<String, Long>>(emptyMap()) }
    LaunchedEffect(permissionRefresh, collectionEnabled) {
        usageTotals = viewModel.usageTotals()
    }

    var statusMessage by remember { mutableStateOf<String?>(null) }
    var customInput by remember { mutableStateOf("") }
    var customError by remember { mutableStateOf<String?>(null) }
    var showClearDialog by remember { mutableStateOf(false) }

    val projectionManager = remember {
        context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
    }

    val projectionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val data = result.data
        if (result.resultCode == Activity.RESULT_OK && data != null) {
            val started = ScreenOcrService.start(context, result.resultCode, data)
            statusMessage = if (started) {
                "Screen capture OCR starting…"
            } else {
                "Failed to start the OCR foreground service."
            }
        } else {
            statusMessage = "Screen capture consent was denied."
        }
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionRefresh++
        statusMessage = if (granted) {
            "Notification permission granted."
        } else {
            "Notification permission denied. The foreground notification may be hidden."
        }
    }

    val watchedPackages = remember(watchedEnabled, customPackages) {
        WatchedApps.allKnownPackages().sortedBy { PackageLabels.label(it) }
    }

    ScreenScaffold(title = "Status", tracking = collectionEnabled) {
        Column(
            modifier = Modifier
                .padding(it)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                "Setup and live health",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            if (statusMessage != null) {
                Text(
                    statusMessage!!,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            SectionCard("Collection") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            if (collectionEnabled) "Collection is ON" else "Collection is OFF",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            if (collectionEnabled) {
                                if (serviceRunning) {
                                    "Foreground service running. UsageStats polls every 5 s."
                                } else {
                                    "Enabled, waiting for the foreground service to start."
                                }
                            } else {
                                "Nothing is captured while this is off. Turn it on after granting permissions."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = collectionEnabled,
                        onCheckedChange = { enabled ->
                            viewModel.setCollectionEnabled(enabled)
                            statusMessage = if (enabled) {
                                "Collection enabled. Keep the notification visible."
                            } else {
                                "Collection disabled. OCR stopped."
                            }
                        }
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MetricChip("scrolls", counters.scrollTotal.toString())
                    MetricChip("clicks", counters.clickTotal.toString())
                    MetricChip("text", counters.textTotal.toString())
                    MetricChip("sessions", counters.sessionTotal.toString())
                    MetricChip("OCR", counters.ocrTotal.toString())
                    MetricChip("reels", counters.ocrCheckpoints.toString())
                }
            }

            SectionCard("Permissions") {
                PermissionRow(
                    title = "Accessibility service",
                    granted = accessibilityGranted,
                    detail = if (accessibilityGranted && accessibilityConnected) {
                        "Enabled and connected to the collector."
                    } else if (accessibilityGranted) {
                        "Enabled in settings, but the service is not connected yet."
                    } else {
                        "Required for scroll, click, and text capture."
                    },
                    actionLabel = "Open",
                    onAction = {
                        Permissions.safeStart(context, Permissions.accessibilitySettingsIntent())
                    }
                )
                PermissionRow(
                    title = "Usage access",
                    granted = usageGranted,
                    detail = if (usageGranted) {
                        "Granted. Today's foreground totals are available."
                    } else {
                        "Required for foreground sessions and today's totals."
                    },
                    actionLabel = "Open",
                    onAction = {
                        Permissions.safeStart(context, Permissions.usageAccessSettingsIntent(context))
                    }
                )
                PermissionRow(
                    title = "Notifications",
                    granted = notificationsGranted,
                    detail = if (notificationsGranted) {
                        "Foreground collection notification can be shown."
                    } else {
                        "Android 13+ needs permission for the persistent notification."
                    },
                    actionLabel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        !notificationsGranted
                    ) {
                        "Allow"
                    } else {
                        "Open"
                    },
                    onAction = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            !notificationsGranted
                        ) {
                            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            Permissions.safeStart(
                                context,
                                Permissions.notificationSettingsIntent(context)
                            )
                        }
                    }
                )
                PermissionRow(
                    title = "Display over other apps",
                    granted = overlayGranted,
                    detail = if (overlayGranted) {
                        "Granted. Optional, only used when the accessibility overlay " +
                            "fallback is enabled."
                    } else {
                        "Optional. The reel overlay uses the accessibility overlay window " +
                            "and needs no permission unless you enable the system-window fallback."
                    },
                    actionLabel = "Open",
                    onAction = {
                        Permissions.safeStart(context, Permissions.overlaySettingsIntent(context))
                    }
                )
                PermissionRow(
                    title = "Battery optimization",
                    granted = batteryUnrestricted,
                    detail = if (batteryUnrestricted) {
                        "This app is exempt from battery optimization."
                    } else {
                        "Optional. Some OEMs kill long-running collectors."
                    },
                    actionLabel = "Open",
                    onAction = {
                        Permissions.safeStart(
                            context,
                            Permissions.batteryOptimizationSettingsIntent()
                        )
                    }
                )
            }

            SectionCard("Foreground and counters") {
                Text(
                    foreground?.let { PackageLabels.label(it.packageName) } ?: "Unknown app",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    foreground?.let {
                        "${it.packageName} · updated ${TimeFormat.relative(it.updatedAt)}"
                    } ?: "No foreground event observed yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "Last captured event: " +
                        (counters.lastEventPackage?.let { PackageLabels.label(it) } ?: "none") +
                        " · " + TimeFormat.relative(counters.lastEventAt),
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    "Per-minute A/C: ${counters.scrollPerMin} scrolls, " +
                        "${counters.clickPerMin} clicks, ${counters.textPerMin} text, " +
                        "${counters.sessionPerMin} sessions, ${counters.ocrPerMin} OCR",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (counters.dropped > 0 || counters.errors > 0) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Dropped=${counters.dropped} · throttled=${counters.throttled} · " +
                            "deduped=${counters.deduped} · errors=${counters.errors} · " +
                            "OCR skipped=${counters.ocrSkipped} · OCR deduped=${counters.ocrDeduped} · " +
                            "OCR empty=${counters.ocrEmpty} · OCR checkpoints=${counters.ocrCheckpoints}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            SectionCard("Watched apps (${watchedEnabled.size}/${watchedPackages.size})") {
                Text(
                    "Only these packages are captured. Labels fall back to the package name " +
                        "when Android cannot resolve them.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                watchedPackages.forEach { packageName ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                PackageLabels.label(packageName),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                packageName,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (customPackages.contains(packageName)) {
                            IconButton(onClick = {
                                viewModel.removeCustomPackage(packageName)
                                statusMessage = "Removed $packageName"
                            }) {
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription = "Remove custom package"
                                )
                            }
                        }
                        Switch(
                            checked = watchedEnabled.contains(packageName),
                            onCheckedChange = { viewModel.toggleWatched(packageName) }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = customInput,
                        onValueChange = {
                            customInput = it
                            customError = null
                        },
                        label = { Text("Custom package") },
                        placeholder = { Text("com.example.app") },
                        singleLine = true,
                        isError = customError != null,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Button(onClick = {
                        val error = viewModel.addCustomPackage(customInput)
                        if (error == null) {
                            customInput = ""
                            customError = null
                            statusMessage = "Custom package added and watched."
                        } else {
                            customError = error
                        }
                    }) {
                        Text("Add")
                    }
                }
                if (customError != null) {
                    Text(
                        customError!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            SectionCard("Reels engine") {
                StatusRow(
                    status = if (reelsStats.inReelsMode) RowStatus.OK else RowStatus.UNKNOWN,
                    title = "In reels mode",
                    value = if (reelsStats.inReelsMode) {
                        "yes · ${reelsStats.packageName ?: "-"}"
                    } else {
                        "no · watching for Instagram Reels fingerprint"
                    }
                )
                StatusRow(
                    status = if (reelsStats.currentAuthor != null) RowStatus.OK else RowStatus.UNKNOWN,
                    title = "Current reel",
                    value = reelsStats.currentAuthor?.let { author ->
                        "@$author" +
                            (reelsStats.currentIndex?.let { " · index $it" } ?: "") +
                            (if (reelsStats.commentsOpen) " · comments open" else "") +
                            (reelsStats.currentReelId?.let { " · reelId $it" } ?: "")
                    } ?: "none confirmed yet"
                )
                StatusRow(
                    status = if (overlayAttached) RowStatus.OK else RowStatus.WARN,
                    title = "Overlay",
                    value = if (overlayAttached) {
                        "attached · ${if (overlayDetailed) "Detailed" else "Compact"} style"
                    } else {
                        "not attached (collection, watched app, and overlay toggle required)"
                    }
                )
                StatusRow(
                    status = if (reelsStats.sessionActive) RowStatus.OK else RowStatus.UNKNOWN,
                    title = "Reel session",
                    value = reelsStats.sessionId?.let { id ->
                        "id=$id · ${reelsStats.sessionCount} reels · " +
                            "${reelsStats.forwardCount} fwd / ${reelsStats.backCount} back"
                    } ?: "none"
                )
            }

            SectionCard("Capture pipeline") {
                if (reelsStats.inReelsMode && reelsStats.currentReelId != null) {
                    StatusRow(
                        status = RowStatus.OK,
                        title = "Active reel",
                        value = "reelId=${reelsStats.currentReelId} · @${reelsStats.currentAuthor ?: "-"}"
                    )
                    StatusRow(
                        status = RowStatus.OK,
                        title = "Next OCR checkpoint",
                        value = reelsStats.nextCheckpointIndex?.let { idx ->
                            "checkpoint $idx at ${TimeFormat.relative(reelsStats.nextCheckpointAtElapsed ?: 0L)}"
                        } ?: "none scheduled"
                    )
                    StatusRow(
                        status = if (reelsStats.ocrAttached) RowStatus.OK else RowStatus.WARN,
                        title = "OCR scheduler",
                        value = if (reelsStats.ocrAttached) "attached" else "not attached (start OCR on Status)"
                    )
                    StatusRow(
                        status = RowStatus.OK,
                        title = "OCR outcomes",
                        value = "saved=${reelsStats.ocrSavedCount} deduped=${reelsStats.ocrDedupedCount} empty=${reelsStats.ocrEmptyCount} skipped=${reelsStats.ocrSkippedCount}"
                    )
                } else {
                    Text(
                        "No active reel. OCR checkpoints run only during confirmed reel sessions.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            SectionCard("Reel overlay") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Show overlay",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            "Cream counter pill hosted by the accessibility service. " +
                                "No overlay permission needed in Accessibility mode.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = overlayEnabled,
                        onCheckedChange = viewModel::setOverlayEnabled
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Detailed style", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Always expanded with last/avg dwell and quick-skips.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = overlayDetailed,
                        onCheckedChange = viewModel::setOverlayDetailed
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Show outside Reels", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Keep the pill visible for any watched app; it only counts " +
                                "while Reels mode is active.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = overlayShowAlways,
                        onCheckedChange = viewModel::setOverlayShowAlways
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("System-window fallback", style = MaterialTheme.typography.titleSmall)
                        Text(
                            if (overlayGranted) {
                                "Use TYPE_APPLICATION_OVERLAY instead of the accessibility " +
                                    "overlay window."
                            } else {
                                "Requires overlay permission before it can be used."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = overlayUseSystemWindow,
                        onCheckedChange = { checked ->
                            if (checked && !overlayGranted) {
                                statusMessage =
                                    "Grant overlay permission before enabling the fallback."
                                Permissions.safeStart(
                                    context,
                                    Permissions.overlaySettingsIntent(context)
                                )
                            } else {
                                viewModel.setOverlayUseSystemWindow(checked)
                            }
                        }
                    )
                }
            }

            SectionCard("Screen capture OCR (Collector B)") {
                Text(
                    "Half-resolution frames are read in memory and OCR'd on-device. " +
                        "No image is persisted. Android shows a capture consent dialog each start." +
                        "\n\nOCR now runs on a checkpoint schedule tied to reel sessions: " +
                        "~600 ms, 15 s, 35 s, then every 20 s (max 10 checkpoints per reel). " +
                        "Start OCR here, then open a watched short-form app.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (screenCaptureRunning) {
                        OutlinedButton(onClick = {
                            ScreenOcrService.stop(context)
                            statusMessage = "Stopping screen capture OCR…"
                        }) {
                            Text("Stop OCR")
                        }
                    } else {
                        Button(
                            onClick = {
                                if (!collectionEnabled) {
                                    statusMessage = "Turn collection ON before starting OCR."
                                    return@Button
                                }
                                try {
                                    projectionLauncher.launch(
                                        projectionManager.createScreenCaptureIntent()
                                    )
                                } catch (t: Throwable) {
                                    statusMessage =
                                        "Cannot request screen capture: ${t.message}"
                                }
                            },
                            enabled = collectionEnabled
                        ) {
                            Text("Start OCR")
                        }
                    }
                    Text(
                        if (screenCaptureRunning) {
                            "Running · last OCR ${TimeFormat.relative(lastOcrAt)}"
                        } else {
                            "Stopped"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            SectionCard("Today (UsageStats)") {
                if (!usageGranted) {
                    Text(
                        "Grant Usage Access to see today's foreground totals.",
                        style = MaterialTheme.typography.bodySmall
                    )
                } else if (usageTotals.isEmpty()) {
                    Text(
                        "No watched-app usage recorded today yet.",
                        style = MaterialTheme.typography.bodySmall
                    )
                } else {
                    usageTotals.entries
                        .sortedByDescending { it.value }
                        .forEach { (packageName, durationMs) ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 2.dp)
                            ) {
                                Text(
                                    PackageLabels.label(packageName),
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    TimeFormat.formatDuration(durationMs),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                }
            }

            SectionCard("Debug actions") {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(onClick = {
                        viewModel.simulateEvents()
                        statusMessage = "Inserted one simulated row of each event type."
                    }) {
                        Text("Simulate event")
                    }
                    OutlinedButton(onClick = { showClearDialog = true }) {
                        Text("Clear all data")
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "Consent accepted: $consentGiven · rows are retained for 24 h.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("Clear all local data?") },
            text = {
                Text(
                    "This deletes every captured row and the in-app log. " +
                        "It cannot be undone."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showClearDialog = false
                    viewModel.clearAllData()
                    statusMessage = "Clearing local data…"
                }) {
                    Text("Clear all")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun PermissionRow(
    title: String,
    granted: Boolean,
    detail: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        StatusGlyph(if (granted) RowStatus.OK else RowStatus.WARN)
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        TextButton(onClick = onAction) {
            Text(actionLabel)
        }
    }
}
