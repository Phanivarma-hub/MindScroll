package com.dynobyte.mindscroll.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dynobyte.mindscroll.ui.MetricChip
import com.dynobyte.mindscroll.ui.MindScrollViewModel
import com.dynobyte.mindscroll.ui.ScreenScaffold
import com.dynobyte.mindscroll.ui.SectionCard
import com.dynobyte.mindscroll.util.PackageLabels
import com.dynobyte.mindscroll.util.Permissions
import com.dynobyte.mindscroll.util.TimeFormat

@Composable
fun SessionsScreen(viewModel: MindScrollViewModel) {
    val context = LocalContext.current
    val collectionEnabled by viewModel.collectionEnabled.collectAsStateWithLifecycle()
    val sessions by viewModel.todaySessions.collectAsStateWithLifecycle()
    val scrolls by viewModel.todayScrolls.collectAsStateWithLifecycle()
    val engagementClicks by viewModel.todayEngagementClicks.collectAsStateWithLifecycle()
    val watched by viewModel.watchedEnabled.collectAsStateWithLifecycle()

    var refreshKey by remember { mutableIntStateOf(0) }
    var usageTotals by remember { mutableStateOf<Map<String, Long>>(emptyMap()) }
    val usageAccess = remember(refreshKey) { Permissions.usageAccessGranted(context) }

    LaunchedEffect(refreshKey, collectionEnabled) {
        usageTotals = viewModel.usageTotals()
    }

    val sessionDurations = remember(sessions) {
        sessions.groupBy { it.packageName }
            .mapValues { entry -> entry.value.sumOf { it.durationMs } }
    }
    val sessionCounts = remember(sessions) {
        sessions.groupingBy { it.packageName }.eachCount()
    }
    val scrollCounts = remember(scrolls) {
        scrolls.groupingBy { it.packageName }.eachCount()
    }
    val engagementCounts = remember(engagementClicks) {
        engagementClicks.groupingBy { it.packageName }.eachCount()
    }

    val packages = remember(watched) {
        watched.sortedBy { PackageLabels.label(it) }
    }

    ScreenScaffold(title = "Sessions", tracking = collectionEnabled) {
        LazyColumn(
            modifier = Modifier
                .padding(it)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                SectionCard("Today's foreground time") {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MetricChip(
                            "UsageStats total",
                            TimeFormat.formatDuration(usageTotals.values.sum())
                        )
                        MetricChip(
                            "sessions",
                            sessions.size.toString()
                        )
                        MetricChip(
                            "scrolls",
                            scrolls.size.toString()
                        )
                        TextButton(onClick = { refreshKey++ }) {
                            Text("Refresh")
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (usageAccess) {
                            "UsageStats totals come from Android and cover today. " +
                                "Session rows below are this app's own captures."
                        } else {
                            "Usage Access is not granted, so Android totals are unavailable. " +
                                "Session rows below still show what this app captured."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                SectionCard("Per watched app") {
                    if (packages.isEmpty()) {
                        Text(
                            "No watched apps yet. Add one on the Status screen.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    } else {
                        packages.forEachIndexed { index, packageName ->
                            if (index > 0) {
                                HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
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
                                Column {
                                    Text(
                                        TimeFormat.formatDuration(
                                            usageTotals[packageName]
                                                ?: sessionDurations[packageName]
                                                ?: 0L
                                        ),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        "${sessionCounts[packageName] ?: 0} sessions · " +
                                            "${scrollCounts[packageName] ?: 0} scrolls · " +
                                            "${engagementCounts[packageName] ?: 0} engage",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    "Captured sessions today (${sessions.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            if (sessions.isEmpty()) {
                item {
                    Text(
                        "No watched-app sessions captured yet. Turn collection ON, open a " +
                            "watched app for a few seconds, then come back.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(sessions, key = { it.id }) { session ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                PackageLabels.label(session.packageName),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                "${TimeFormat.formatDateTime(session.startTime)} → " +
                                    TimeFormat.formatClock(session.endTime),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            TimeFormat.formatDuration(session.durationMs),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}
