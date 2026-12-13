package com.dynobyte.mindscroll.ui.screens

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dynobyte.mindscroll.BuildConfig
import com.dynobyte.mindscroll.data.ReelView
import com.dynobyte.mindscroll.decide.ActivityRecommender
import com.dynobyte.mindscroll.decide.IntelligenceDebug
import com.dynobyte.mindscroll.decide.NudgeState
import com.dynobyte.mindscroll.reels.ReelMood
import com.dynobyte.mindscroll.ui.MetricChip
import com.dynobyte.mindscroll.ui.MindScrollViewModel
import com.dynobyte.mindscroll.ui.ScreenScaffold
import com.dynobyte.mindscroll.ui.SectionCard
import com.dynobyte.mindscroll.ui.designsystem.MindScrollNudgeShowcase
import com.dynobyte.mindscroll.ui.theme.StatusAmber
import com.dynobyte.mindscroll.ui.theme.StatusGreen
import com.dynobyte.mindscroll.ui.theme.StatusRed
import com.dynobyte.mindscroll.util.TimeFormat
import java.util.Locale

@Composable
fun ReelsScreen(viewModel: MindScrollViewModel) {
    val stats by viewModel.reelsStats.collectAsStateWithLifecycle()
    val reels by viewModel.recentReelViews.collectAsStateWithLifecycle()
    val manual by viewModel.manualGroundTruth.collectAsStateWithLifecycle()
    val collectionEnabled by viewModel.collectionEnabled.collectAsStateWithLifecycle()
    val intel by viewModel.intelligence.collectAsStateWithLifecycle()
    val digests by viewModel.recentReelDigests.collectAsStateWithLifecycle()
    val activityTestBusy by viewModel.activityTestBusy.collectAsStateWithLifecycle()

    ScreenScaffold(title = "Reels", tracking = collectionEnabled) {
        LazyColumn(
            modifier = Modifier
                .padding(it)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                SectionCard("Current session") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "${stats.sessionCount} reels",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = moodColor(stats.mood)
                            )
                            Text(
                                buildString {
                                    append(if (stats.inReelsMode) "Reels mode ON" else "Reels mode off")
                                    append(" · ")
                                    append(stats.packageName ?: "no package")
                                    append(" · ")
                                    append(if (stats.sessionActive) "session active" else "no session")
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        MoodBadge(stats.mood)
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MetricChip("avg dwell", formatMs(stats.averageDwellMs))
                        MetricChip("median", formatMs(stats.medianDwellMs))
                        MetricChip("reels/min", stats.reelsPerMinute.toString())
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MetricChip("quick-skips", stats.quickSkipStreak.toString())
                        MetricChip("fwd/back", "${stats.forwardCount}/${stats.backCount}")
                        MetricChip("session", formatMs(stats.sessionElapsedMs))
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "${stats.sessionRawScrolls} raw events -> ${stats.sessionCount} reels",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        "Current reel: ${stats.currentAuthor ?: "—"}" +
                            (stats.currentIndex?.let { " · idx $it" } ?: "") +
                            (if (stats.commentsOpen) " · comments open" else ""),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = viewModel::resetReelSession) {
                            Text("Reset session")
                        }
                        OutlinedButton(onClick = viewModel::refreshCounters) {
                            Text("Refresh")
                        }
                    }
                }
            }

            item {
                SectionCard("Ground truth") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Manual counter",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                "Tap +1 after every reel you personally count. " +
                                    "Compare with the app counter.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(onClick = viewModel::bumpGroundTruth) {
                            Text("+1")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "manual $manual vs app ${stats.sessionCount}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(onClick = viewModel::resetGroundTruth) {
                        Text("Reset manual")
                    }
                }
            }

            item {
                NudgeCard(
                    intel = intel,
                    digestCount = digests.size,
                    lastTopic = digests.firstOrNull()?.topic,
                    testBusy = activityTestBusy,
                    onTestLlm = viewModel::testActivityRecommendation,
                    onOpenLink = viewModel::openRecommendationLink
                )
            }

            item {
                Text(
                    "Latest reel views (${reels.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (reels.isEmpty()) {
                item {
                    Text(
                        "No closed reel views yet. Swipe through Reels with collection ON.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(reels, key = { it.id }) { reel ->
                    ReelRow(reel)
                }
            }
        }
    }
}

@Composable
private fun ReelRow(reel: ReelView) {
    SectionCard("${reel.author} · ${formatMs(reel.dwellMs)}") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(
                shape = MaterialTheme.shapes.extraSmall,
                color = classColor(reel.dwellClass).copy(alpha = 0.18f)
            ) {
                Text(
                    reel.dwellClass,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = classColor(reel.dwellClass)
                )
            }
            Spacer(Modifier.width(4.dp))
            Text(
                "${reel.direction} · ${TimeFormat.formatClock(reel.startEpoch)} · reelId=${reel.reelId}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            buildString {
                append("key=${reel.reelKey}")
                append(" · likes=${reel.likeCountText ?: "-"}")
                append(" · idx=${reel.indexAtStart ?: "-"}")
                append(" · comments=${reel.commentsOpen}")
            },
            style = MaterialTheme.typography.bodySmall,
            fontFamily = FontFamily.Monospace
        )
        Text(
            "start=${reel.startEpoch} end=${reel.endEpoch} dwell=${reel.dwellMs}ms " +
                "session=${reel.reelSessionId} reelId=${reel.reelId}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontFamily = FontFamily.Monospace
        )
    }
}

@Composable
private fun NudgeCard(
    intel: IntelligenceDebug,
    digestCount: Int,
    lastTopic: String?,
    testBusy: Boolean,
    onTestLlm: () -> Unit,
    onOpenLink: (String) -> Unit
) {
    val groqConfigured = BuildConfig.GROQ_API_KEY.isNotBlank()
    SectionCard("Nudge & actions") {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MetricChip("p", String.format(Locale.US, "%.3f", intel.p))
            MetricChip("state", intel.state.name)
            MetricChip("Groq key", if (groqConfigured) "OK" else "MISSING")
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MetricChip("reels", intel.sessionReels.toString())
            MetricChip("nudges this session", intel.nudgesThisSession.toString())
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MetricChip("nudge streak", intel.nudgeStreak.toString())
            MetricChip("breaks this session", intel.activitiesThisSession.toString())
            MetricChip(
                "watched since break",
                "${intel.reelsSinceActivity}/${ActivityRecommender.REELS_PER_ACTIVITY}"
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            intel.contextLine.ifBlank { "No context line yet. Scroll through Reels first." },
            style = MaterialTheme.typography.bodyMedium,
            color = nudgeColor(intel.state)
        )
        Spacer(Modifier.height(6.dp))
        Text(
            buildString {
                append("Session ")
                append(intel.sessionId ?: "—")
                append(" · digests ")
                append(digestCount)
                append(" · detector v")
                append(intel.detectorVersion)
                append(" · filler v")
                append(intel.fillerVersion)
                append(" (")
                append(intel.fillerSamples)
                append(" samples)")
                if (!lastTopic.isNullOrBlank()) {
                    append(" · topic ")
                    append(lastTopic)
                }
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(6.dp))
        val rec = intel.lastRecommendation
        Text(
            if (rec != null) {
                val tag = if (rec.isFallback) "fallback" else rec.type.wireName
                "Last recommendation ($tag): ${rec.activity} · ${rec.durationMin} min"
            } else {
                "Last recommendation: none yet"
            },
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold
        )
        if (rec != null) {
            Text(
                rec.message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (rec.url != null) {
                Text(
                    rec.url,
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (intel.lastRecommendationStatus.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            val timeSuffix = intel.lastRecommendationAttemptAt
                .takeIf { it > 0L }
                ?.let { " (${TimeFormat.formatClock(it)})" }
                .orEmpty()
            Text(
                "LLM status$timeSuffix: ${intel.lastRecommendationStatus}",
                style = MaterialTheme.typography.labelSmall,
                color = when {
                    intel.lastRecommendationStatus.startsWith("Error") ||
                        intel.lastRecommendationStatus.startsWith("Test failed") ||
                        intel.lastRecommendationStatus.startsWith("Test error") -> StatusRed
                    intel.lastRecommendationStatus == "fallback" -> StatusAmber
                    else -> MaterialTheme.colorScheme.primary
                }
            )
        }
        if (intel.lastLlmRequest.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                "Raw request:",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                intel.lastLlmRequest,
                style = MaterialTheme.typography.labelSmall,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (intel.lastLlmResponse.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                "Raw response:",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                intel.lastLlmResponse,
                style = MaterialTheme.typography.labelSmall,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(8.dp))
        MindScrollNudgeShowcase(
            modifier = Modifier.fillMaxWidth(),
            initialDizzySelected = intel.reelsSinceActivity >= (ActivityRecommender.REELS_PER_ACTIVITY - 2)
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onTestLlm, enabled = !testBusy) {
                Text(if (testBusy) "Testing Groq..." else "Test LLM recommendation")
            }
            val openUrl = rec?.url
            if (openUrl != null) {
                OutlinedButton(onClick = { onOpenLink(openUrl) }) {
                    Text("Open link")
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "Rules: nudge after 3 quick skips (<2 s, max 3/session, 10-reel cooldown); " +
                "activity break every ${ActivityRecommender.REELS_PER_ACTIVITY} watched reels (>=5 s dwell, max 5/session, 10 min cooldown).",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun nudgeColor(state: NudgeState) = when (state) {
    NudgeState.CALM -> StatusGreen
    NudgeState.WATCHING -> StatusAmber
    NudgeState.NUDGE_SHOWN -> StatusRed
}

@Composable
private fun MoodBadge(mood: ReelMood) {
    val color = moodColor(mood)
    Surface(shape = MaterialTheme.shapes.small, color = color.copy(alpha = 0.18f)) {
        Text(
            text = mood.name,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = color
        )
    }
}

@Composable
private fun moodColor(mood: ReelMood) = when (mood) {
    ReelMood.CALM -> StatusGreen
    ReelMood.AMBER -> StatusAmber
    ReelMood.RED -> StatusRed
}

@Composable
private fun classColor(dwellClass: String) = when (dwellClass) {
    "SKIP" -> StatusRed
    "GLANCE" -> StatusAmber
    "WATCH" -> MaterialTheme.colorScheme.primary
    "ENGAGED" -> StatusGreen
    else -> MaterialTheme.colorScheme.secondary
}

private fun formatMs(ms: Long?): String {
    if (ms == null) return "—"
    val seconds = ms / 1000.0
    return String.format(java.util.Locale.US, "%.1fs", seconds)
}
