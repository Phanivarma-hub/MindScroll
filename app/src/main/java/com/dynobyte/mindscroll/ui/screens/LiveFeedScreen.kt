package com.dynobyte.mindscroll.ui.screens

import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dynobyte.mindscroll.data.ReelView
import com.dynobyte.mindscroll.ui.CodeText
import com.dynobyte.mindscroll.ui.EmptyState
import com.dynobyte.mindscroll.ui.FeedItem
import com.dynobyte.mindscroll.ui.FeedType
import com.dynobyte.mindscroll.ui.MindScrollViewModel
import com.dynobyte.mindscroll.ui.ScreenScaffold
import com.dynobyte.mindscroll.ui.TypeBadge
import com.dynobyte.mindscroll.util.PackageLabels
import com.dynobyte.mindscroll.util.TimeFormat

@Composable
fun LiveFeedScreen(viewModel: MindScrollViewModel) {
    val feed by viewModel.liveFeed.collectAsStateWithLifecycle()
    val collectionEnabled by viewModel.collectionEnabled.collectAsStateWithLifecycle()
    val groupByReel by viewModel.groupByReel.collectAsStateWithLifecycle()

    var filter by remember { mutableStateOf<FeedType?>(null) }
    var expandedId by remember { mutableStateOf<String?>(null) }

    val filtered = remember(feed, filter) {
        if (filter == null) feed else feed.filter { it.type == filter }
    }

    // Group by reel: collect REEL items and their associated events
    val groupedFeed = remember(filtered, groupByReel) {
        if (!groupByReel) {
            filtered
        } else {
            buildList {
                val reels = filtered.filter { it.type == FeedType.REEL }.toList()
                val otherEvents = filtered.filter { it.type != FeedType.REEL }.toMutableList()

                // For each reel, find associated events (same package, timestamp within reel window)
                reels.forEach { reelItem ->
                    add(reelItem)
                    val reelId = reelItem.detail
                        .lineSequence()
                        .find { it.startsWith("reelId=") }
                        ?.substringAfter("reelId=")
                        ?.takeIf { it != "-" }
                    val reelStart = reelItem.timestamp
                    val reelEnd = reelItem.detail
                        .lineSequence()
                        .find { it.startsWith("end=") }
                        ?.substringAfter("end=")
                        ?.toLongOrNull() ?: (reelStart + 3600_000)

                    val associated = otherEvents.filter { event ->
                        event.packageName == reelItem.packageName &&
                            event.timestamp >= reelStart &&
                            event.timestamp <= reelEnd
                    }.sortedBy { it.timestamp }

                    associated.forEach { add(it) }
                    otherEvents.removeAll(associated)
                }

                // Add remaining unassociated events
                otherEvents.forEach { add(it) }
            }
        }
    }

    ScreenScaffold(title = "Live Feed", tracking = collectionEnabled) {
        Column(
            modifier = Modifier
                .padding(it)
                .fillMaxSize()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = filter == null,
                    onClick = { filter = null },
                    label = { Text("All") }
                )
                FeedType.values().forEach { type ->
                    FilterChip(
                        selected = filter == type,
                        onClick = { filter = type },
                        label = { Text(type.name) }
                    )
                }
                FilterChip(
                    selected = groupByReel,
                    onClick = { viewModel.toggleGroupByReel() },
                    label = { Text(if (groupByReel) "Group by reel" else "Flat") }
                )
            }

            if (groupedFeed.isEmpty()) {
                EmptyState(
                    if (collectionEnabled) {
                        "No events match this filter yet. Use a watched app, or tap " +
                            "Simulate event on the Status screen."
                    } else {
                        "Collection is OFF. Turn it on from the Status screen."
                    }
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(groupedFeed, key = { it.id }) { item ->
                        FeedCard(
                            item = item,
                            expanded = expandedId == item.id,
                            onToggle = {
                                expandedId = if (expandedId == item.id) null else item.id
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FeedCard(
    item: FeedItem,
    expanded: Boolean,
    onToggle: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
        )
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TypeBadge(item.type)
                Spacer(Modifier.width(8.dp))
                Text(
                    TimeFormat.formatClock(item.timestamp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.weight(1f))
                if (item.packageName.isNotBlank()) {
                    Text(
                        PackageLabels.label(item.packageName),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                item.summary,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
            if (expanded) {
                Spacer(Modifier.height(8.dp))
                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                CodeText(item.detail)
            }
        }
    }
}
