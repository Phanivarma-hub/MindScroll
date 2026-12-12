package com.dynobyte.mindscroll.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dynobyte.mindscroll.debug.DatasetReplay
import com.dynobyte.mindscroll.debug.Exporter
import com.dynobyte.mindscroll.debug.ReplaySummary
import com.dynobyte.mindscroll.ui.MindScrollViewModel
import com.dynobyte.mindscroll.ui.ScreenScaffold
import com.dynobyte.mindscroll.ui.SectionCard
import com.dynobyte.mindscroll.ui.theme.StatusAmber
import com.dynobyte.mindscroll.ui.theme.StatusRed
import java.io.File
import kotlinx.coroutines.launch

@Composable
fun LogsExportScreen(viewModel: MindScrollViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val discoveryEnabled by viewModel.discoveryMode.collectAsStateWithLifecycle()
    val collectionEnabled by viewModel.collectionEnabled.collectAsStateWithLifecycle()

    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var showClearDialog by remember { mutableStateOf(false) }

    fun shareFiles(files: List<File>, mime: String, title: String) {
        try {
            val intent = Exporter.shareIntent(context, files, mime)
            context.startActivity(Intent.createChooser(intent, title))
        } catch (t: Throwable) {
            message = "Share failed: ${t.message}"
        }
    }

    ScreenScaffold(title = "Export & Data", tracking = collectionEnabled) {
        LazyColumn(
            modifier = Modifier
                .padding(it)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                SectionCard("Export") {
                    Text(
                        "Exports are written to the app cache, then handed to the Android " +
                            "share sheet through FileProvider. Nothing is uploaded by MindScroll.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                scope.launch {
                                    busy = true
                                    message = null
                                    try {
                                        val file = viewModel.exportJson()
                                        shareFiles(
                                            listOf(file),
                                            "application/json",
                                            "Share JSON export"
                                        )
                                        message = "Wrote ${file.name}"
                                    } catch (t: Throwable) {
                                        message = "JSON export failed: ${t.message}"
                                    }
                                    busy = false
                                }
                            },
                            enabled = !busy
                        ) {
                            Text("Export JSON")
                        }
                        Button(
                            onClick = {
                                scope.launch {
                                    busy = true
                                    message = null
                                    try {
                                        val files = viewModel.exportCsv()
                                        shareFiles(files, "text/csv", "Share CSV export")
                                        message = "Wrote ${files.size} CSV files"
                                    } catch (t: Throwable) {
                                        message = "CSV export failed: ${t.message}"
                                    }
                                    busy = false
                                }
                            },
                            enabled = !busy
                        ) {
                            Text("Export CSV")
                        }
                    }
                    if (message != null) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            message!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            item {
                SectionCard("Maintenance") {
                    OutlinedButton(onClick = { showClearDialog = true }) {
                        Text("Clear all data")
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Rows older than 24 h are pruned on startup and resume (1 h throttle). " +
                            "In-app log buffering is disabled to save battery and memory.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                SectionCard("Reels discovery mode") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Discovery Mode",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                "Every 2 s, dump visible nodes of the watched foreground app " +
                                    "to Logcat tag MS_R and this log: viewId, class, text (first " +
                                    "40 chars), and bounds.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = discoveryEnabled,
                            onCheckedChange = viewModel::setDiscoveryMode
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Warning: discovery writes visible screen text to Logcat. Turn it " +
                            "off after finding the Instagram/YouTube/TikTok view IDs.",
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusAmber
                    )
                }
            }

            item {
                SectionCard("Calibration & Replay") {
                    var replayResult by remember { mutableStateOf<ReplaySummary?>(null) }
                    var replayBusy by remember { mutableStateOf(false) }
                    var replayMessage by remember { mutableStateOf<String?>(null) }

                    fun runReplay(uri: Uri) {
                        scope.launch {
                            replayBusy = true
                            replayMessage = null
                            try {
                                val summary = viewModel.replayDataset(uri)
                                replayResult = summary
                                replayMessage = "Replay complete: ${summary.rows} rows, ${summary.users.size} users"
                            } catch (t: Throwable) {
                                replayMessage = "Replay failed: ${t.message}"
                            }
                            replayBusy = false
                        }
                    }

                    val replayLauncher = rememberLauncherForActivityResult(
                        ActivityResultContracts.OpenDocument()
                    ) { uri: Uri? ->
                        uri?.let { runReplay(it) }
                    }

                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    replayLauncher.launch(arrayOf("application/json", "text/plain"))
                                },
                                enabled = !replayBusy
                            ) {
                                Text("Run replay (pick reels.jsonl)")
                            }
                            if (replayBusy) {
                                androidx.compose.material3.CircularProgressIndicator(
                                    modifier = Modifier.size(24.dp),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        if (replayMessage != null) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                replayMessage!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        replayResult?.let { summary ->
                            val doomedTotal = summary.sessions.count { it.label == "DOOMED" }
                            val engagedTotal = summary.sessions.count { it.label == "ENGAGED" }
                            Spacer(Modifier.height(8.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    "Replay Summary",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    "Rows: ${summary.rows} · Skipped: ${summary.skippedLines} · Users: ${summary.users.joinToString()}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    "DOOMED sessions reaching WATCHING: ${summary.doomedWatching}/$doomedTotal",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (summary.doomedWatching > 0) MaterialTheme.colorScheme.primary else StatusRed
                                )
                                Text(
                                    "ENGAGED sessions reaching WATCHING: ${summary.engagedWatching}/$engagedTotal",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (summary.engagedWatching == 0) MaterialTheme.colorScheme.primary else StatusAmber
                                )
                                summary.topPhrasesByUser.forEach { (user, phrases) ->
                                    if (phrases.isNotEmpty()) {
                                        val topPhrases = phrases.joinToString(", ")
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            "Top phrases for $user: $topPhrases",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                summary.sessions.forEach { session ->
                                    val maxPFormatted = String.format("%.3f", session.maxP)
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        "${session.file}: ${session.label} reels=${session.reels} maxP=$maxPFormatted state=${session.finalState} nudgesDue=${session.nudgesDue}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = FontFamily.Monospace,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                if (showClearDialog) {
                    AlertDialog(
                        onDismissRequest = { showClearDialog = false },
                        title = { Text("Clear all local data?") },
                        text = {
                            Text(
                                "This deletes every captured row from local storage. " +
                                    "It cannot be undone."
                            )
                        },
                        confirmButton = {
                            TextButton(onClick = {
                                showClearDialog = false
                                viewModel.clearAllData()
                                message = "Clearing local data…"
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
        }
    }
}
