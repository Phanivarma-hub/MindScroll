package com.dynobyte.mindscroll.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dynobyte.mindscroll.data.ExitMomentItem
import com.dynobyte.mindscroll.data.ExitMomentMood
import com.dynobyte.mindscroll.data.ExitMomentSelector
import com.dynobyte.mindscroll.ui.MindScrollViewModel
import com.dynobyte.mindscroll.ui.designsystem.MindScrollCard
import com.dynobyte.mindscroll.ui.designsystem.MindScrollChip
import com.dynobyte.mindscroll.ui.designsystem.MindScrollDurations
import com.dynobyte.mindscroll.ui.designsystem.MindScrollSecondaryButton
import com.dynobyte.mindscroll.ui.designsystem.MindyExpression
import com.dynobyte.mindscroll.ui.designsystem.MindyMascot
import com.dynobyte.mindscroll.ui.designsystem.mindScrollPressScale
import com.dynobyte.mindscroll.ui.designsystem.rememberReducedMotion
import com.dynobyte.mindscroll.ui.theme.MindScrollAmber
import com.dynobyte.mindscroll.ui.theme.MindScrollBackground
import com.dynobyte.mindscroll.ui.theme.MindScrollBorder
import com.dynobyte.mindscroll.ui.theme.MindScrollBorderSubtle
import com.dynobyte.mindscroll.ui.theme.MindScrollCoral
import com.dynobyte.mindscroll.ui.theme.MindScrollCoralContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollLime
import com.dynobyte.mindscroll.ui.theme.MindScrollLimeContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollOnAmber
import com.dynobyte.mindscroll.ui.theme.MindScrollOnCoralContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollOnLime
import com.dynobyte.mindscroll.ui.theme.MindScrollOnLimeContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollRadii
import com.dynobyte.mindscroll.ui.theme.MindScrollSpacing
import com.dynobyte.mindscroll.ui.theme.MindScrollSurface
import com.dynobyte.mindscroll.ui.theme.MindScrollSurfaceElevated
import com.dynobyte.mindscroll.ui.theme.MindScrollSurfaceHighest
import com.dynobyte.mindscroll.ui.theme.MindScrollTextPrimary
import com.dynobyte.mindscroll.ui.theme.MindScrollTextSecondary
import com.dynobyte.mindscroll.util.TimeFormat
import java.util.Locale

private val ExitFrequencyOptions = listOf("Every break", "Balanced", "Occasional")

private val LanguageDisplayLabels = mapOf(
    "English" to "English",
    "English + Hinglish" to "Hinglish",
    "Telugu" to "తెలుగు",
    "Hindi" to "हिंदी",
    "Tamil" to "தமிழ்"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExitMomentsScreen(
    viewModel: MindScrollViewModel,
    onBack: () -> Unit
) {
    val language by viewModel.preferredLanguage.collectAsStateWithLifecycle()
    val personality by viewModel.reminderPersonality.collectAsStateWithLifecycle()
    val humorEnabled by viewModel.humorEnabled.collectAsStateWithLifecycle()
    val alternatives by viewModel.alternativeActivities.collectAsStateWithLifecycle()
    val exitEnabled by viewModel.exitMomentsEnabled.collectAsStateWithLifecycle()
    val exitFrequency by viewModel.exitMomentFrequency.collectAsStateWithLifecycle()
    val mutedUntilMs by viewModel.exitMomentsMutedUntilMs.collectAsStateWithLifecycle()
    val dismissedCount by viewModel.exitMomentsDismissedCount.collectAsStateWithLifecycle()
    val readiness by viewModel.captureReadiness.collectAsStateWithLifecycle()
    val dashboard by viewModel.todayDashboard.collectAsStateWithLifecycle()

    val reducedMotion = rememberReducedMotion()
    var currentCard by remember {
        mutableStateOf(
            ExitMomentSelector.pickNext(
                preferredLanguage = language,
                personality = personality,
                humorEnabled = humorEnabled,
                alternatives = alternatives
            )
        )
    }

    LaunchedEffect(language, personality, humorEnabled, alternatives) {
        currentCard = ExitMomentSelector.pickNext(
            preferredLanguage = language,
            personality = personality,
            humorEnabled = humorEnabled,
            alternatives = alternatives,
            excludeId = null
        )
    }

    val isMutedNow = mutedUntilMs > System.currentTimeMillis()
    val popupActive = exitEnabled && !isMutedNow && readiness.accessibilityEnabled && readiness.collectionEnabled
    val primaryActionLabel = alternatives.firstOrNull()?.let { "Back to $it" } ?: "Back to Real Life"
    val closeInteraction = remember { MutableInteractionSource() }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MindScrollBackground)
            .statusBarsPadding(),
        contentPadding = PaddingValues(
            horizontal = MindScrollSpacing.lg,
            vertical = MindScrollSpacing.lg
        ),
        verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.lg)
    ) {
        // 1. Top Exit Moment Header & Dismiss
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(MindScrollRadii.pill),
                    color = if (humorEnabled) MindScrollCoralContainer else MindScrollLimeContainer
                ) {
                    Row(
                        modifier = Modifier.padding(
                            horizontal = MindScrollSpacing.md,
                            vertical = MindScrollSpacing.xs
                        ),
                        horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Star,
                            contentDescription = null,
                            tint = if (humorEnabled) MindScrollOnCoralContainer else MindScrollOnLimeContainer,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Exit Moment · $dismissedCount logged",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (humorEnabled) MindScrollOnCoralContainer else MindScrollOnLimeContainer
                        )
                    }
                }

                Surface(
                    modifier = Modifier
                        .size(44.dp)
                        .mindScrollPressScale(closeInteraction, reducedMotion = reducedMotion)
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = closeInteraction,
                            indication = null,
                            role = Role.Button,
                            onClickLabel = "Dismiss Exit Moment",
                            onClick = onBack
                        ),
                    shape = CircleShape,
                    color = MindScrollSurface,
                    border = BorderStroke(1.dp, MindScrollBorder)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close",
                            tint = MindScrollTextPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        // 2. Regional Language Pill Selector
        item {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)
            ) {
                ExitMomentSelector.supportedLanguages.forEach { lang ->
                    val selected = language == lang
                    val interaction = remember { MutableInteractionSource() }
                    val shape = RoundedCornerShape(MindScrollRadii.pill)
                    Surface(
                        modifier = Modifier
                            .heightIn(min = 38.dp)
                            .mindScrollPressScale(interaction, reducedMotion = reducedMotion)
                            .clip(shape)
                            .clickable(
                                interactionSource = interaction,
                                indication = null,
                                role = Role.Tab,
                                onClick = { viewModel.setPreferredLanguage(lang) }
                            ),
                        shape = shape,
                        color = if (selected) MindScrollAmber else MindScrollSurface,
                        border = if (selected) null else BorderStroke(1.dp, MindScrollBorder)
                    ) {
                        Box(
                            modifier = Modifier.padding(
                                horizontal = MindScrollSpacing.md,
                                vertical = MindScrollSpacing.xs
                            ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = LanguageDisplayLabels[lang] ?: lang,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                color = if (selected) MindScrollOnAmber else MindScrollTextSecondary
                            )
                        }
                    }
                }
            }
        }

        // 3. Bold Roast Poster Card with Expressive Mindy
        item {
            AnimatedContent(
                targetState = currentCard,
                transitionSpec = {
                    if (reducedMotion) {
                        EnterTransition.None togetherWith ExitTransition.None
                    } else {
                        (fadeIn(tween(MindScrollDurations.STANDARD_MS)) +
                            slideInVertically(tween(MindScrollDurations.STANDARD_MS)) { it / 10 }) togetherWith
                            fadeOut(tween(MindScrollDurations.FAST_MS))
                    }
                },
                label = "stitchExitPoster"
            ) { card ->
                StitchExitPosterCard(
                    item = card,
                    todayDurationMs = dashboard.effectiveTotalDurationMs,
                    onNextCard = {
                        currentCard = ExitMomentSelector.pickNext(
                            preferredLanguage = language,
                            personality = personality,
                            humorEnabled = humorEnabled,
                            alternatives = alternatives,
                            excludeId = card.id
                        )
                    }
                )
            }
        }

        // 4. Primary Return to Real Life Actions
        item {
            Column(verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)) {
                Button(
                    onClick = {
                        viewModel.recordExitMomentCompleted()
                        onBack()
                    },
                    shape = RoundedCornerShape(MindScrollRadii.pill),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MindScrollLime,
                        contentColor = MindScrollOnLime
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 54.dp)
                ) {
                    Text(
                        text = primaryActionLabel,
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                TextButton(
                    onClick = onBack,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 44.dp)
                ) {
                    Text(
                        text = "Dismiss to Home",
                        style = MaterialTheme.typography.labelMedium,
                        color = MindScrollTextSecondary
                    )
                }
            }
        }

        // 5. Home-Screen Popup Status + Preferences Card
        item {
            MindScrollCard(shape = RoundedCornerShape(MindScrollRadii.xxl)) {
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
                            text = "Home-screen Exit Popup",
                            style = MaterialTheme.typography.titleMedium,
                            color = MindScrollTextPrimary
                        )
                        Text(
                            text = when {
                                popupActive ->
                                    "Active: closing MindScroll or watched apps to your Home screen triggers this popup."
                                !readiness.accessibilityEnabled ->
                                    "Enable Accessibility Service in Profile → Status to show popups on your Home screen."
                                !readiness.collectionEnabled ->
                                    "Turn Collection ON to enable Home-screen popups."
                                isMutedNow ->
                                    "Muted until ${TimeFormat.formatDateTime(mutedUntilMs)}."
                                else ->
                                    "Home-screen popup paused."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (popupActive) MindScrollLime else MindScrollTextSecondary
                        )
                    }
                    Switch(
                        checked = exitEnabled,
                        onCheckedChange = viewModel::setExitMomentsEnabled,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MindScrollOnAmber,
                            checkedTrackColor = MindScrollAmber,
                            uncheckedThumbColor = MindScrollTextSecondary,
                            uncheckedTrackColor = MindScrollSurfaceHighest,
                            uncheckedBorderColor = MindScrollBorder
                        )
                    )
                }

                Spacer(Modifier.height(MindScrollSpacing.md))
                Text(
                    text = "Popup frequency (watched apps)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MindScrollTextSecondary
                )
                Spacer(Modifier.height(MindScrollSpacing.xxs))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs),
                    verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)
                ) {
                    ExitFrequencyOptions.forEach { freq ->
                        MindScrollChip(
                            label = freq,
                            selected = exitFrequency == freq,
                            onClick = { viewModel.setExitMomentFrequency(freq) }
                        )
                    }
                }

                Spacer(Modifier.height(MindScrollSpacing.md))
                if (isMutedNow) {
                    Text(
                        text = "Paused until ${TimeFormat.formatDateTime(mutedUntilMs)}.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MindScrollAmber
                    )
                    Spacer(Modifier.height(MindScrollSpacing.xs))
                    MindScrollSecondaryButton(
                        text = "Resume Exit Moments",
                        onClick = viewModel::unmuteExitMoments,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    MindScrollSecondaryButton(
                        text = "Mute for 24 hours",
                        onClick = viewModel::muteExitMomentsFor24Hours,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun StitchExitPosterCard(
    item: ExitMomentItem,
    todayDurationMs: Long,
    onNextCard: () -> Unit
) {
    val expression = item.mood.toMindyExpression()
    val eyebrowText = remember(item, todayDurationMs) {
        val base = item.kind.label.uppercase(Locale.getDefault())
        if (todayDurationMs > 0L) {
            "$base · ${TimeFormat.formatDuration(todayDurationMs)} TODAY"
        } else {
            "$base · REALITY CHECK"
        }
    }

    MindScrollCard(
        shape = RoundedCornerShape(MindScrollRadii.xxl),
        contentPadding = PaddingValues(MindScrollSpacing.xl)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.lg)
        ) {
            Surface(
                modifier = Modifier.size(148.dp),
                shape = CircleShape,
                color = MindScrollBackground,
                border = BorderStroke(1.dp, MindScrollBorderSubtle)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    MindyMascot(
                        expression = expression,
                        size = 124.dp,
                        ambientFloat = true
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.sm)
            ) {
                Text(
                    text = eyebrowText,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                    color = if (item.isHumorous) MindScrollCoral else MindScrollAmber,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = item.headline,
                    style = MaterialTheme.typography.headlineLarge,
                    color = MindScrollTextPrimary,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = item.body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MindScrollTextSecondary,
                    textAlign = TextAlign.Center
                )
                if (item.translationOrNote != null) {
                    Text(
                        text = item.translationOrNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MindScrollTextSecondary.copy(alpha = 0.8f),
                        textAlign = TextAlign.Center
                    )
                }
            }

            OutlinedButton(
                onClick = onNextCard,
                shape = RoundedCornerShape(MindScrollRadii.pill),
                border = BorderStroke(1.dp, MindScrollBorder),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = MindScrollSurfaceElevated,
                    contentColor = MindScrollTextPrimary
                ),
                contentPadding = PaddingValues(
                    horizontal = MindScrollSpacing.lg,
                    vertical = MindScrollSpacing.xs
                ),
                modifier = Modifier.heightIn(min = 42.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.size(MindScrollSpacing.xs))
                Text(
                    text = if (item.isHumorous) "Roast me again" else "Another one",
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }
    }
}

private fun ExitMomentMood.toMindyExpression(): MindyExpression = when (this) {
    ExitMomentMood.HAPPY -> MindyExpression.HAPPY
    ExitMomentMood.PROUD -> MindyExpression.PROUD
    ExitMomentMood.CURIOUS -> MindyExpression.CURIOUS
    ExitMomentMood.UNIMPRESSED -> MindyExpression.UNIMPRESSED
    ExitMomentMood.SLEEPY -> MindyExpression.SLEEPY
    ExitMomentMood.EXCITED -> MindyExpression.EXCITED
    ExitMomentMood.ROAST -> MindyExpression.EXCITED
    ExitMomentMood.DISAPPOINTED -> MindyExpression.VERY_SAD
}
