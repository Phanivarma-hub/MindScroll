package com.dynobyte.mindscroll.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.dynobyte.mindscroll.intelligence.WeeklyRecapData
import com.dynobyte.mindscroll.ui.designsystem.MindScrollCard
import com.dynobyte.mindscroll.ui.designsystem.MindScrollPrimaryButton
import com.dynobyte.mindscroll.ui.designsystem.MindScrollSecondaryButton
import com.dynobyte.mindscroll.ui.designsystem.MindyCoreView
import com.dynobyte.mindscroll.ui.designsystem.MindyStrings
import com.dynobyte.mindscroll.ui.designsystem.personaCodeFor
import com.dynobyte.mindscroll.ui.theme.MindScrollAmber
import com.dynobyte.mindscroll.ui.theme.MindScrollAmberContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollBackground
import com.dynobyte.mindscroll.ui.theme.MindScrollBorder
import com.dynobyte.mindscroll.ui.theme.MindScrollCoral
import com.dynobyte.mindscroll.ui.theme.MindScrollLime
import com.dynobyte.mindscroll.ui.theme.MindScrollLimeContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollOnAmberContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollOnLimeContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollRadii
import com.dynobyte.mindscroll.ui.theme.MindScrollSpacing
import com.dynobyte.mindscroll.ui.theme.MindScrollTextPrimary
import com.dynobyte.mindscroll.ui.theme.MindScrollTextSecondary
import com.dynobyte.mindscroll.util.SoundCue
import com.dynobyte.mindscroll.util.SoundEffects
import kotlinx.coroutines.launch

/**
 * Sunday-evening 3-card swipeable Weekly Recap story shown once per week on app open.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WeeklyRecapSheet(
    recap: WeeklyRecapData,
    nightcapUnlocked: Boolean,
    personality: String,
    language: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pagerState = rememberPagerState(pageCount = { 3 })
    val scope = rememberCoroutineScope()
    val personaCode = personaCodeFor(personality)

    LaunchedEffect(Unit) {
        SoundEffects.play(SoundCue.SHEET_OPEN)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MindScrollBackground.copy(alpha = 0.94f))
            .safeDrawingPadding()
            .padding(horizontal = MindScrollSpacing.lg, vertical = MindScrollSpacing.md),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.md)
        ) {
            // Story step indicator bars
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)
            ) {
                repeat(3) { idx ->
                    val active = idx <= pagerState.currentPage
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(4.dp)
                            .clip(RoundedCornerShape(MindScrollRadii.pill))
                            .background(if (active) MindScrollAmber else MindScrollBorder)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Weekly recap · ${recap.weekKey}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MindScrollAmber,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Skip",
                    style = MaterialTheme.typography.labelMedium,
                    color = MindScrollTextSecondary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(MindScrollRadii.pill))
                        .clickable {
                            SoundEffects.play(SoundCue.BACK)
                            onDismiss()
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) { page ->
                MindScrollCard(
                    elevated = true,
                    shape = RoundedCornerShape(MindScrollRadii.xxl),
                    borderColor = when (page) {
                        0 -> MindScrollAmber.copy(alpha = 0.4f)
                        1 -> MindScrollLime.copy(alpha = 0.4f)
                        else -> MindScrollAmber.copy(alpha = 0.55f)
                    },
                    modifier = Modifier.fillMaxSize()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(MindScrollSpacing.md),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        when (page) {
                            0 -> {
                                MindyCoreView(
                                    mood = 18f,
                                    size = 112.dp,
                                    persona = personaCode,
                                    nightcap = nightcapUnlocked,
                                    useAvatarFrame = true
                                )
                                Spacer(Modifier.height(MindScrollSpacing.md))
                                Text(
                                    text = "vs Last Week",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MindScrollAmber
                                )
                                Text(
                                    text = "${recap.thisWeekMinutes} min",
                                    style = MaterialTheme.typography.displayMedium,
                                    color = MindScrollTextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                val deltaText = recap.deltaPercent?.let { d ->
                                    if (d <= 0) "$d% less than last week (${recap.lastWeekMinutes}m)"
                                    else "+$d% vs last week (${recap.lastWeekMinutes}m)"
                                } ?: "First full week baseline logged"
                                Spacer(Modifier.height(MindScrollSpacing.xs))
                                Surface(
                                    shape = RoundedCornerShape(MindScrollRadii.pill),
                                    color = if ((recap.deltaPercent ?: 0) <= 0) MindScrollLimeContainer else MindScrollAmberContainer
                                ) {
                                    Text(
                                        text = deltaText,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if ((recap.deltaPercent ?: 0) <= 0) MindScrollOnLimeContainer else MindScrollOnAmberContainer,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }
                            1 -> {
                                MindyCoreView(
                                    mood = 8f,
                                    size = 112.dp,
                                    persona = personaCode,
                                    pose = 1,
                                    nightcap = nightcapUnlocked,
                                    useAvatarFrame = true
                                )
                                Spacer(Modifier.height(MindScrollSpacing.md))
                                Text(
                                    text = "Lightest day",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MindScrollLime
                                )
                                Text(
                                    text = recap.bestDayLabel,
                                    style = MaterialTheme.typography.displayMedium,
                                    color = MindScrollTextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(MindScrollSpacing.xs))
                                Text(
                                    text = "${recap.bestDayMinutes} min of short video all day.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MindScrollTextSecondary,
                                    textAlign = TextAlign.Center
                                )
                            }
                            else -> {
                                MindyCoreView(
                                    mood = 4f,
                                    size = 112.dp,
                                    persona = personaCode,
                                    pose = 1,
                                    nightcap = nightcapUnlocked,
                                    giggleTick = 1,
                                    useAvatarFrame = true
                                )
                                Spacer(Modifier.height(MindScrollSpacing.md))
                                Text(
                                    text = "Minutes reclaimed",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MindScrollAmber
                                )
                                Text(
                                    text = "+${recap.minutesReclaimed} min",
                                    style = MaterialTheme.typography.displayMedium,
                                    color = MindScrollLime,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(MindScrollSpacing.xs))
                                Text(
                                    text = "Time stepped back from endless scroll this week.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MindScrollTextSecondary,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.sm)
            ) {
                if (pagerState.currentPage > 0) {
                    MindScrollSecondaryButton(
                        text = "Back",
                        soundCue = SoundCue.BACK,
                        onClick = { scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) } },
                        modifier = Modifier.weight(1f)
                    )
                }
                MindScrollPrimaryButton(
                    text = if (pagerState.currentPage < 2) "Next" else MindyStrings.rewardContinue(language),
                    soundCue = if (pagerState.currentPage < 2) SoundCue.TAB_SELECT else SoundCue.CONFIRM,
                    onClick = {
                        if (pagerState.currentPage < 2) {
                            scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                        } else {
                            onDismiss()
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
