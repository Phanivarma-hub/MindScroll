package com.dynobyte.mindscroll.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dynobyte.mindscroll.data.ReelView
import com.dynobyte.mindscroll.data.SessionDetailData
import com.dynobyte.mindscroll.data.isEpochInSleepWindow
import com.dynobyte.mindscroll.reels.DwellClasses
import com.dynobyte.mindscroll.ui.MindScrollViewModel
import com.dynobyte.mindscroll.ui.designsystem.MindScrollCard
import com.dynobyte.mindscroll.ui.designsystem.MindScrollChip
import com.dynobyte.mindscroll.ui.designsystem.MindScrollProgressBar
import com.dynobyte.mindscroll.ui.designsystem.MindScrollStateCard
import com.dynobyte.mindscroll.ui.designsystem.MindScrollStateKind
import com.dynobyte.mindscroll.ui.designsystem.MindyExpression
import com.dynobyte.mindscroll.ui.designsystem.MindyMessageCard
import com.dynobyte.mindscroll.ui.designsystem.MindyReactions
import com.dynobyte.mindscroll.ui.designsystem.mindScrollStaggerEnter
import com.dynobyte.mindscroll.ui.designsystem.rememberReducedMotion
import com.dynobyte.mindscroll.ui.theme.MindScrollAmber
import com.dynobyte.mindscroll.ui.theme.MindScrollBackground
import com.dynobyte.mindscroll.ui.theme.MindScrollBorderSubtle
import com.dynobyte.mindscroll.ui.theme.MindScrollCoral
import com.dynobyte.mindscroll.ui.theme.MindScrollCoralContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollLime
import com.dynobyte.mindscroll.ui.theme.MindScrollLimeContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollOnCoralContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollOnLimeContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollRadii
import com.dynobyte.mindscroll.ui.theme.MindScrollSpacing
import com.dynobyte.mindscroll.ui.theme.MindScrollSurfaceElevated
import com.dynobyte.mindscroll.ui.theme.MindScrollTextPrimary
import com.dynobyte.mindscroll.ui.theme.MindScrollTextSecondary
import com.dynobyte.mindscroll.util.SoundCue
import com.dynobyte.mindscroll.util.TimeFormat
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.flow.map

private sealed interface SessionDetailUiState {
    data object Loading : SessionDetailUiState
    data class Ready(val data: SessionDetailData?) : SessionDetailUiState
}

@Composable
fun SessionDetailScreen(
    sessionId: Long,
    viewModel: MindScrollViewModel,
    onBack: () -> Unit
) {
    val flow = remember(sessionId) {
        viewModel.sessionDetail(sessionId).map { SessionDetailUiState.Ready(it) }
    }
    val uiState by flow.collectAsStateWithLifecycle(initialValue = SessionDetailUiState.Loading)
    val bedtimeMinutes by viewModel.bedtimeMinutes.collectAsStateWithLifecycle()
    val wakeupMinutes by viewModel.wakeupMinutes.collectAsStateWithLifecycle()
    val personality by viewModel.reminderPersonality.collectAsStateWithLifecycle()
    val humorEnabled by viewModel.humorEnabled.collectAsStateWithLifecycle()
    val reducedMotion = rememberReducedMotion()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MindScrollBackground),
        contentPadding = PaddingValues(
            horizontal = MindScrollSpacing.lg,
            vertical = MindScrollSpacing.lg
        ),
        verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.md)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.sm)
            ) {
                MindScrollChip(
                    label = "← Trends",
                    selected = false,
                    accentColor = MindScrollLime,
                    soundCue = SoundCue.BACK,
                    onClick = onBack
                )
                Text(
                    text = "Session breakdown",
                    style = MaterialTheme.typography.titleLarge,
                    color = MindScrollTextPrimary,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        when (val state = uiState) {
            SessionDetailUiState.Loading -> {
                item {
                    MindScrollStateCard(
                        title = "Loading session...",
                        message = "Reading captured events from local storage.",
                        kind = MindScrollStateKind.LOADING
                    )
                }
            }

            is SessionDetailUiState.Ready -> {
                val detail = state.data
                if (detail == null) {
                    item {
                        MindScrollStateCard(
                            title = "Session not available",
                            message = "This session was cleared or rolled into daily summaries after 24h.",
                            kind = MindScrollStateKind.EMPTY,
                            expression = MindyExpression.CURIOUS,
                            actionLabel = "Back to Trends",
                            onAction = onBack
                        )
                    }
                } else {
                    val isLateNight = isEpochInSleepWindow(
                        epochMs = detail.session.startTime,
                        bedtimeMinutes = bedtimeMinutes,
                        wakeupMinutes = wakeupMinutes
                    )
                    val quickSkips = detail.reels.count { it.dwellClass == DwellClasses.SKIP }
                    val maxReelDwellMs = detail.reels.maxOfOrNull { it.dwellMs }?.coerceAtLeast(1L) ?: 1L
                    val sessionMood = when {
                        isLateNight -> MindyExpression.DRAINED
                        quickSkips >= 5 -> MindyExpression.UNIMPRESSED
                        detail.reels.size >= 15 -> MindyExpression.SAD
                        else -> MindyExpression.HAPPY
                    }
                    val verdict = MindyReactions.sessionVerdictLine(
                        personality = personality,
                        humorEnabled = humorEnabled,
                        reelCount = detail.reels.size,
                        quickSkipCount = quickSkips,
                        durationMinutes = (detail.session.durationMs / 60_000L).toInt().coerceAtLeast(1),
                        isLateNight = isLateNight
                    )

                    item {
                        SessionHeaderCard(
                            detail = detail,
                            longestReelMs = detail.reels.maxOfOrNull { it.dwellMs } ?: 0L,
                            isLateNight = isLateNight,
                            modifier = Modifier.mindScrollStaggerEnter(0, reducedMotion)
                        )
                    }

                    item {
                        MindyMessageCard(
                            expression = sessionMood,
                            message = verdict,
                            badge = if (isLateNight) "LATE NIGHT" else "SESSION TAKE",
                            elevated = true,
                            modifier = Modifier.mindScrollStaggerEnter(1, reducedMotion)
                        )
                    }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Reel dwell timeline",
                                style = MaterialTheme.typography.titleMedium,
                                color = MindScrollTextPrimary
                            )
                            Surface(
                                shape = RoundedCornerShape(MindScrollRadii.pill),
                                color = MindScrollSurfaceElevated
                            ) {
                                Text(
                                    text = "${detail.reels.size} reels",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MindScrollLime,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    if (detail.reels.isEmpty()) {
                        item {
                            MindScrollStateCard(
                                title = "No individual reels logged",
                                message = "Per-reel dwell applies to Instagram Reels; other feeds record time and scrolls.",
                                kind = MindScrollStateKind.EMPTY,
                                expression = MindyExpression.CURIOUS
                            )
                        }
                    } else {
                        items(detail.reels, key = { it.id }) { reel ->
                            ReelDetailCard(
                                reel = reel,
                                maxReelDwellMs = maxReelDwellMs
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SessionHeaderCard(
    detail: SessionDetailData,
    longestReelMs: Long,
    isLateNight: Boolean,
    modifier: Modifier = Modifier
) {
    val session = detail.session
    val monogram = remember(session.displayName) {
        session.displayName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "S"
    }

    MindScrollCard(
        modifier = modifier,
        elevated = true,
        shape = RoundedCornerShape(MindScrollRadii.xxl)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier.size(44.dp),
                    shape = CircleShape,
                    color = if (isLateNight) MindScrollCoralContainer else MindScrollLimeContainer
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = monogram,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isLateNight) MindScrollOnCoralContainer else MindScrollOnLimeContainer
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = session.displayName,
                        style = MaterialTheme.typography.titleLarge,
                        color = MindScrollTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${formatConsumerClock(session.startTime)} → ${formatConsumerClock(session.endTime)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MindScrollTextSecondary
                    )
                }
            }

            if (isLateNight) {
                Surface(
                    shape = RoundedCornerShape(MindScrollRadii.pill),
                    color = MindScrollCoralContainer
                ) {
                    Text(
                        text = "Late",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MindScrollOnCoralContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(MindScrollSpacing.md))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)
        ) {
            DetailMetricBox(
                label = "Time",
                value = TimeFormat.formatDuration(session.durationMs),
                accent = MindScrollAmber,
                modifier = Modifier.weight(1f)
            )
            DetailMetricBox(
                label = "Reels",
                value = detail.reels.size.toString(),
                accent = MindScrollLime,
                modifier = Modifier.weight(1f)
            )
            DetailMetricBox(
                label = "Scrolls",
                value = detail.scrollCount.toString(),
                accent = MindScrollTextPrimary,
                modifier = Modifier.weight(1f)
            )
            DetailMetricBox(
                label = "Longest",
                value = TimeFormat.formatDuration(longestReelMs),
                accent = MindScrollCoral,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun ReelDetailCard(
    reel: ReelView,
    maxReelDwellMs: Long
) {
    val dwellColor = when (reel.dwellClass) {
        DwellClasses.SKIP -> MindScrollCoral
        DwellClasses.GLANCE -> MindScrollAmber
        DwellClasses.ENGAGED, DwellClasses.LINGER -> MindScrollLime
        else -> MindScrollTextPrimary
    }
    val dwellRatio = (reel.dwellMs.toFloat() / maxReelDwellMs.toFloat()).coerceIn(0.05f, 1f)

    MindScrollCard(
        shape = RoundedCornerShape(MindScrollRadii.xl),
        contentPadding = PaddingValues(MindScrollSpacing.md)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = MindScrollSpacing.sm)
            ) {
                Text(
                    text = if (reel.author.isNotBlank()) "@${reel.author}" else "Reel #${reel.reelId}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MindScrollTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${formatConsumerClock(reel.startEpoch)} · ${reel.direction.lowercase()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MindScrollTextSecondary
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (reel.commentsOpen) {
                    Surface(
                        shape = RoundedCornerShape(MindScrollRadii.pill),
                        color = MindScrollLimeContainer
                    ) {
                        Text(
                            text = "Comments",
                            style = MaterialTheme.typography.labelSmall,
                            color = MindScrollOnLimeContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(MindScrollRadii.pill),
                    color = MindScrollSurfaceElevated,
                    border = BorderStroke(1.dp, dwellColor.copy(alpha = 0.55f))
                ) {
                    Text(
                        text = "${reel.dwellClass} · ${TimeFormat.formatDuration(reel.dwellMs)}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = dwellColor,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(MindScrollSpacing.xs))

        MindScrollProgressBar(
            progress = dwellRatio,
            accentColor = dwellColor,
            trackColor = MindScrollBackground,
            height = 6.dp
        )
    }
}

@Composable
private fun DetailMetricBox(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(MindScrollRadii.md),
        color = MindScrollBackground,
        border = BorderStroke(1.dp, MindScrollBorderSubtle)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = MindScrollSpacing.xs, vertical = MindScrollSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = accent,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MindScrollTextSecondary,
                maxLines = 1
            )
        }
    }
}

private val consumerClockFmt = DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())

private fun formatConsumerClock(epochMs: Long): String =
    Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault()).format(consumerClockFmt)
