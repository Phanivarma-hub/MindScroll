package com.dynobyte.mindscroll.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dynobyte.mindscroll.data.ReelView
import com.dynobyte.mindscroll.data.SessionDetailData
import com.dynobyte.mindscroll.reels.DwellClasses
import com.dynobyte.mindscroll.ui.MindScrollViewModel
import com.dynobyte.mindscroll.ui.designsystem.MindScrollCard
import com.dynobyte.mindscroll.ui.designsystem.MindScrollChip
import com.dynobyte.mindscroll.ui.designsystem.MindScrollStateCard
import com.dynobyte.mindscroll.ui.designsystem.MindScrollStateKind
import com.dynobyte.mindscroll.ui.designsystem.MindyExpression
import com.dynobyte.mindscroll.ui.theme.MindScrollAmber
import com.dynobyte.mindscroll.ui.theme.MindScrollBackground
import com.dynobyte.mindscroll.ui.theme.MindScrollCoral
import com.dynobyte.mindscroll.ui.theme.MindScrollLime
import com.dynobyte.mindscroll.ui.theme.MindScrollRadii
import com.dynobyte.mindscroll.ui.theme.MindScrollSpacing
import com.dynobyte.mindscroll.ui.theme.MindScrollSurfaceElevated
import com.dynobyte.mindscroll.ui.theme.MindScrollTextPrimary
import com.dynobyte.mindscroll.ui.theme.MindScrollTextSecondary
import com.dynobyte.mindscroll.util.TimeFormat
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

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MindScrollBackground),
        contentPadding = PaddingValues(
            horizontal = MindScrollSpacing.md,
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
                    onClick = onBack
                )
                Text(
                    text = "Session detail",
                    style = MaterialTheme.typography.titleLarge,
                    color = MindScrollTextPrimary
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
                            message = "This session may have been cleared or purged after the 24-hour retention window.",
                            kind = MindScrollStateKind.EMPTY,
                            expression = MindyExpression.CURIOUS,
                            actionLabel = "Back to Trends",
                            onAction = onBack
                        )
                    }
                } else {
                    item { SessionHeaderCard(detail = detail) }

                    item {
                        Text(
                            text = "Reels inside session (${detail.reels.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = MindScrollTextPrimary
                        )
                    }

                    if (detail.reels.isEmpty()) {
                        item {
                            MindScrollStateCard(
                                title = "No individual reels logged",
                                message = "Per-reel tracking currently applies to Instagram Reels. Standard feed/YouTube sessions record time, scrolls, and clicks only.",
                                kind = MindScrollStateKind.EMPTY,
                                expression = MindyExpression.CURIOUS
                            )
                        }
                    } else {
                        items(detail.reels, key = { it.id }) { reel ->
                            ReelDetailCard(reel = reel)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SessionHeaderCard(detail: SessionDetailData) {
    val session = detail.session
    MindScrollCard(elevated = true) {
        Text(
            text = session.displayName,
            style = MaterialTheme.typography.headlineSmall,
            color = MindScrollTextPrimary
        )
        Text(
            text = session.packageName,
            style = MaterialTheme.typography.bodySmall,
            color = MindScrollTextSecondary
        )
        Spacer(Modifier.height(MindScrollSpacing.sm))
        Text(
            text = "${TimeFormat.formatDateTime(session.startTime)} → ${TimeFormat.formatDateTime(session.endTime)}",
            style = MaterialTheme.typography.bodyMedium,
            color = MindScrollTextPrimary
        )
        Spacer(Modifier.height(MindScrollSpacing.md))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.sm)
        ) {
            DetailMetricBox(
                label = "Duration",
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
                label = "Clicks",
                value = detail.engagementClickCount.toString(),
                accent = MindScrollCoral,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun ReelDetailCard(reel: ReelView) {
    val dwellColor = when (reel.dwellClass) {
        DwellClasses.SKIP -> MindScrollCoral
        DwellClasses.GLANCE -> MindScrollAmber
        DwellClasses.ENGAGED, DwellClasses.LINGER -> MindScrollLime
        else -> MindScrollTextPrimary
    }

    MindScrollCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (reel.author.isNotBlank()) "@${reel.author}" else "Reel #${reel.reelId}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MindScrollTextPrimary
                )
                Text(
                    text = "${TimeFormat.formatClock(reel.startEpoch)} · ${reel.direction.lowercase()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MindScrollTextSecondary
                )
            }
            Surface(
                shape = RoundedCornerShape(MindScrollRadii.pill),
                color = MindScrollSurfaceElevated,
                border = BorderStroke(1.dp, dwellColor.copy(alpha = 0.55f))
            ) {
                Text(
                    text = "${reel.dwellClass} · ${TimeFormat.formatDuration(reel.dwellMs)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = dwellColor,
                    modifier = Modifier.padding(
                        horizontal = MindScrollSpacing.xs,
                        vertical = MindScrollSpacing.xxs
                    )
                )
            }
        }
        if (reel.engaged || reel.commentsOpen) {
            Spacer(Modifier.height(MindScrollSpacing.xxs))
            val tags = buildList {
                if (reel.engaged) add("Engaged")
                if (reel.commentsOpen) add("Comments opened")
            }
            Text(
                text = tags.joinToString(" · "),
                style = MaterialTheme.typography.labelSmall,
                color = MindScrollLime
            )
        }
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
        shape = MaterialTheme.shapes.small,
        color = MindScrollBackground
    ) {
        Column(
            modifier = Modifier.padding(MindScrollSpacing.xs),
            verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xxs)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = accent
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MindScrollTextSecondary
            )
        }
    }
}
