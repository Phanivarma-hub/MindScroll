package com.dynobyte.mindscroll.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dynobyte.mindscroll.data.JsonCodec
import com.dynobyte.mindscroll.data.OcrSnapshot
import com.dynobyte.mindscroll.data.TextSnapshot
import com.dynobyte.mindscroll.ui.CodeText
import com.dynobyte.mindscroll.ui.MindScrollViewModel
import com.dynobyte.mindscroll.ui.ScreenScaffold
import com.dynobyte.mindscroll.ui.SectionCard
import com.dynobyte.mindscroll.util.PackageLabels
import com.dynobyte.mindscroll.util.TimeFormat
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

@Composable
fun TextInspectorScreen(viewModel: MindScrollViewModel) {
    val watched by viewModel.watchedEnabled.collectAsStateWithLifecycle()
    val collectionEnabled by viewModel.collectionEnabled.collectAsStateWithLifecycle()

    val packages = remember(watched) {
        watched.sortedBy { PackageLabels.label(it) }
    }
    var selected by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(packages) {
        if (selected == null || packages.none { it == selected }) {
            selected = packages.firstOrNull()
        }
    }

    val textFlow: Flow<TextSnapshot?> = remember(selected) {
        selected?.let { viewModel.latestText(it) } ?: flowOf<TextSnapshot?>(null)
    }
    val ocrFlow: Flow<OcrSnapshot?> = remember(selected) {
        selected?.let { viewModel.latestOcr(it) } ?: flowOf<OcrSnapshot?>(null)
    }
    val latestText by textFlow.collectAsStateWithLifecycle(initialValue = null)
    val latestOcr by ocrFlow.collectAsStateWithLifecycle(initialValue = null)

    val textItems = remember(latestText) {
        latestText?.let { JsonCodec.decodeTextItems(it.itemsJson) } ?: emptyList()
    }
    val ocrLines = remember(latestOcr) {
        latestOcr?.let { JsonCodec.decodeLines(it.linesJson) } ?: emptyList()
    }

    var menuOpen by remember { mutableStateOf(false) }

    ScreenScaffold(title = "Text Inspector", tracking = collectionEnabled) {
        LazyColumn(
            modifier = Modifier
                .padding(it)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                SectionCard("Inspect app") {
                    if (packages.isEmpty()) {
                        Text(
                            "No watched apps yet. Add one on the Status screen.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    } else {
                        Box {
                            OutlinedButton(
                                onClick = { menuOpen = true },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    selected?.let { PackageLabels.label(it) }
                                        ?: "Choose a watched app"
                                )
                            }
                            DropdownMenu(
                                expanded = menuOpen,
                                onDismissRequest = { menuOpen = false }
                            ) {
                                packages.forEach { packageName ->
                                    DropdownMenuItem(
                                        text = {
                                            Column {
                                                Text(PackageLabels.label(packageName))
                                                Text(
                                                    packageName,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme
                                                        .onSurfaceVariant
                                                )
                                            }
                                        },
                                        onClick = {
                                            selected = packageName
                                            menuOpen = false
                                        }
                                    )
                                }
                            }
                        }
                        if (selected != null) {
                            Spacer(Modifier.height(6.dp))
                            CodeText(selected!!)
                        }
                    }
                }
            }

            item {
                SectionCard("Latest accessibility text snapshot") {
                    val snapshot = latestText
                    if (snapshot == null) {
                        Text(
                            "No accessibility text snapshot for this app yet. Open the app, " +
                                "scroll or tap once, and wait for a content change.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    } else {
                        SnapshotMeta(
                            timestamp = snapshot.timestamp,
                            primary = "${snapshot.itemCount} text items",
                            secondary = "hash ${snapshot.hash.take(16)}…" +
                                (snapshot.reelId?.let { " · reelId $it" } ?: "")
                        )
                        if (snapshot.hashtags.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Hashtags",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(snapshot.hashtags, style = MaterialTheme.typography.bodySmall)
                        }
                        if (!snapshot.caption.isNullOrBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Caption candidate",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            val caption = snapshot.caption
                            if (caption != null) {
                                Text(caption, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }

            if (textItems.isNotEmpty()) {
                item {
                    Text(
                        "Accessibility items (${textItems.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                itemsIndexed(textItems) { index, item ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp)
                    ) {
                        Text(
                            "${index + 1}. ${item.text}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        CodeText(
                            "${item.className ?: "unknown class"} · " +
                                (item.viewId ?: "no view id")
                        )
                    }
                }
            }

            item {
                SectionCard("Latest OCR snapshot") {
                    val snapshot = latestOcr
                    if (snapshot == null) {
                        Text(
                            "No OCR snapshot yet. Start Screen capture OCR on Status while a " +
                                "watched app is in the foreground.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    } else {
                        SnapshotMeta(
                            timestamp = snapshot.timestamp,
                            primary = "${snapshot.lineCount} lines · " +
                                "${snapshot.processingMs} ms" +
                                (snapshot.reelId?.let { " · reelId $it" } ?: "") +
                                (snapshot.checkpointIndex?.let { " · checkpoint $it" } ?: "") +
                                (snapshot.checkpointElapsedMs?.let { " · ${it}ms from reel start" } ?: ""),
                            secondary = "bitmap ${snapshot.bitmapWidth}×${snapshot.bitmapHeight}"
                        )
                    }
                }
            }

            if (ocrLines.isNotEmpty()) {
                itemsIndexed(ocrLines) { index, line ->
                    Row(modifier = Modifier.padding(horizontal = 4.dp)) {
                        Text(
                            "${index + 1}.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.width(28.dp)
                        )
                        CodeText(line)
                    }
                }
            }
        }
    }
}

@Composable
private fun SnapshotMeta(
    timestamp: Long,
    primary: String,
    secondary: String
) {
    Text(
        TimeFormat.formatDateTime(timestamp),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Spacer(Modifier.height(4.dp))
    Text(primary, style = MaterialTheme.typography.titleSmall)
    Text(
        secondary,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}
