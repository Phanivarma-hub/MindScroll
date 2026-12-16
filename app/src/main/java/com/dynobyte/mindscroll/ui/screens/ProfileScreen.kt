package com.dynobyte.mindscroll.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dynobyte.mindscroll.BuildConfig
import com.dynobyte.mindscroll.ui.MindScrollViewModel
import com.dynobyte.mindscroll.ui.designsystem.ConfettiBurstOverlay
import com.dynobyte.mindscroll.ui.designsystem.MindScrollCard
import com.dynobyte.mindscroll.ui.designsystem.MindScrollChip
import com.dynobyte.mindscroll.ui.designsystem.MindScrollConfirmDialog
import com.dynobyte.mindscroll.ui.designsystem.MindScrollPrimaryButton
import com.dynobyte.mindscroll.ui.designsystem.MindScrollProgressBar
import com.dynobyte.mindscroll.ui.designsystem.MindScrollSecondaryButton
import com.dynobyte.mindscroll.ui.designsystem.MindScrollSegmentedPill
import com.dynobyte.mindscroll.ui.designsystem.MindyCoreView
import com.dynobyte.mindscroll.ui.designsystem.MindyExpression
import com.dynobyte.mindscroll.ui.designsystem.MindyLogo
import com.dynobyte.mindscroll.ui.designsystem.MindyMascot
import com.dynobyte.mindscroll.ui.designsystem.MindyMoodBand
import com.dynobyte.mindscroll.ui.designsystem.MindyReactions
import com.dynobyte.mindscroll.ui.designsystem.MindyStrings
import com.dynobyte.mindscroll.ui.designsystem.isMinimalTone
import com.dynobyte.mindscroll.ui.designsystem.mindScrollPressScale
import com.dynobyte.mindscroll.ui.designsystem.mindScrollStaggerEnter
import com.dynobyte.mindscroll.ui.designsystem.personaCodeFor
import com.dynobyte.mindscroll.ui.designsystem.pickMascotExpressionForState
import com.dynobyte.mindscroll.ui.designsystem.rememberReducedMotion
import kotlinx.coroutines.delay
import com.dynobyte.mindscroll.ui.theme.MindScrollAmber
import com.dynobyte.mindscroll.ui.theme.MindScrollAmberContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollBackground
import com.dynobyte.mindscroll.ui.theme.MindScrollBorder
import com.dynobyte.mindscroll.ui.theme.MindScrollBorderSubtle
import com.dynobyte.mindscroll.ui.theme.MindScrollCoral
import com.dynobyte.mindscroll.ui.theme.MindScrollCoralContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollCoralLip
import com.dynobyte.mindscroll.ui.theme.MindScrollLime
import com.dynobyte.mindscroll.ui.theme.MindScrollLimeContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollOnAmber
import com.dynobyte.mindscroll.ui.theme.MindScrollOnAmberContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollOnCoral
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
import com.dynobyte.mindscroll.util.SoundCue
import com.dynobyte.mindscroll.util.SoundEffects

private val ProfilePersonalityOptions = listOf("Supportive", "Sarcastic", "Minimal")
private val ProfileFrequencyOptions = listOf("Gentle", "Balanced", "Proactive")
private val ProfileLanguageOptions = listOf(
    "English",
    "English + Hinglish",
    "Hindi",
    "Telugu"
)

data class DevScreenEntry(
    val route: String,
    val title: String,
    val description: String,
    val icon: ImageVector
)

val DevDiagnosticEntries: List<DevScreenEntry> = listOf(
    DevScreenEntry(
        route = "dev/status",
        title = "Status",
        description = "Master switch, Android permissions, watched apps, OCR & overlay controls",
        icon = Icons.Filled.Info
    ),
    DevScreenEntry(
        route = "dev/reels",
        title = "Reels",
        description = "Live reel session counter, dwell metrics, mood & ground truth",
        icon = Icons.Filled.PlayArrow
    ),
    DevScreenEntry(
        route = "dev/feed",
        title = "Live Feed",
        description = "Real-time scroll, text, OCR & reel stream",
        icon = Icons.Filled.List
    ),
    DevScreenEntry(
        route = "dev/text",
        title = "Text Inspector",
        description = "Latest accessibility & ML Kit OCR snapshots per watched app",
        icon = Icons.Filled.Search
    ),
    DevScreenEntry(
        route = "dev/sessions",
        title = "Sessions",
        description = "UsageStats totals and captured foreground sessions",
        icon = Icons.Filled.DateRange
    ),
    DevScreenEntry(
        route = "dev/matrix",
        title = "Test Matrix",
        description = "24-hour event coverage matrix and manual verification checklist",
        icon = Icons.Filled.CheckCircle
    ),
    DevScreenEntry(
        route = "dev/logs",
        title = "Data & Replay",
        description = "Discovery Mode, replay & clear local data",
        icon = Icons.Filled.Menu
    )
)

@Composable
fun ProfileScreen(
    viewModel: MindScrollViewModel,
    onOpenGoals: () -> Unit,
    onOpenPrivacyCenter: () -> Unit = {},
    onOpenDevRoute: (String) -> Unit
) {
    val reducedMotion = rememberReducedMotion()

    val readiness by viewModel.captureReadiness.collectAsStateWithLifecycle()
    val displayName by viewModel.userDisplayName.collectAsStateWithLifecycle()
    val language by viewModel.preferredLanguage.collectAsStateWithLifecycle()
    val personality by viewModel.reminderPersonality.collectAsStateWithLifecycle()
    val frequency by viewModel.reminderFrequency.collectAsStateWithLifecycle()
    val humorEnabled by viewModel.humorEnabled.collectAsStateWithLifecycle()
    val overlayEnabled by viewModel.overlayEnabled.collectAsStateWithLifecycle()
    val takeHomeOnBreak by viewModel.takeHomeOnBreakStart.collectAsStateWithLifecycle()
    val soundEffectsEnabled by viewModel.soundEffectsEnabled.collectAsStateWithLifecycle()
    val dynamicIconEnabled by viewModel.dynamicIconEnabled.collectAsStateWithLifecycle()
    val dynamicIconBand by viewModel.dynamicIconBand.collectAsStateWithLifecycle()
    val personalBaseline by viewModel.personalBaseline.collectAsStateWithLifecycle()
    val logoutBusy by viewModel.logoutInProgress.collectAsStateWithLifecycle()
    val dashboard by viewModel.todayDashboard.collectAsStateWithLifecycle()
    val lateNight by viewModel.lateNightSummary.collectAsStateWithLifecycle()
    val multiDayTrends by viewModel.multiDayTrends.collectAsStateWithLifecycle()
    val mindlessScore by viewModel.mindlessScore.collectAsStateWithLifecycle()
    val dailyTargetMinutes by viewModel.dailyUsageTargetMinutes.collectAsStateWithLifecycle()
    val sparkStreak by viewModel.sparkStreakSummary.collectAsStateWithLifecycle()

    var editingNickname by remember { mutableStateOf(false) }
    var nameDraft by remember(displayName) { mutableStateOf(displayName) }
    var nameSavedMessage by remember { mutableStateOf<String?>(null) }
    var showMoodSheet by remember { mutableStateOf(false) }
    var privacyExpanded by remember { mutableStateOf(false) }
    var showDevTools by remember { mutableStateOf(false) }
    var stayConfettiTick by remember { mutableIntStateOf(0) }

    // 0 = closed, 1 = "Are you sure to logout?", 2 = Mindy scolds & begs user to stay
    var logoutDialogStage by remember { mutableIntStateOf(0) }
    var showResetBaselineDialog by remember { mutableStateOf(false) }
    var showDeleteAllUsageDialog by remember { mutableStateOf(false) }

    val hasAnyTodayData = dashboard.effectiveTotalDurationMs > 0L ||
        dashboard.reelCount > 0 ||
        dashboard.scrollCount > 0 ||
        dashboard.sessionCount > 0

    val yesterdayMs = remember(multiDayTrends.last7Days) {
        val days = multiDayTrends.last7Days
        if (days.size >= 2) days[days.size - 2].durationMs else 0L
    }
    val deltaVsYesterdayPct = remember(yesterdayMs, dashboard.effectiveTotalDurationMs) {
        if (yesterdayMs > 0L && dashboard.effectiveTotalDurationMs > 0L) {
            (((dashboard.effectiveTotalDurationMs - yesterdayMs).toDouble() / yesterdayMs.toDouble()) * 100.0).toInt()
        } else {
            null
        }
    }

    val liveMindyMood = remember(
        mindlessScore.score,
        mindlessScore.band,
        readiness.collectionEnabled,
        hasAnyTodayData,
        lateNight.durationMs,
        dashboard.quickSkipCount,
        dashboard.effectiveTotalDurationMs,
        dailyTargetMinutes,
        deltaVsYesterdayPct
    ) {
        pickMascotExpressionForState(
            mssScore = mindlessScore.score,
            mssBand = mindlessScore.band,
            collectionEnabled = readiness.collectionEnabled,
            hasAnyTodayData = hasAnyTodayData,
            lateNightDurationMs = lateNight.durationMs,
            quickSkipCount = dashboard.quickSkipCount,
            usedDurationMs = dashboard.effectiveTotalDurationMs,
            dailyTargetMinutes = dailyTargetMinutes,
            deltaVsYesterdayPct = deltaVsYesterdayPct
        )
    }

    val moodReasonText = remember(
        liveMindyMood,
        mindlessScore.score,
        lateNight.durationMs,
        dashboard.quickSkipCount,
        dashboard.effectiveTotalDurationMs,
        dailyTargetMinutes,
        readiness.collectionEnabled
    ) {
        MindyReactions.profileMoodReason(
            expression = liveMindyMood,
            mssScore = mindlessScore.score,
            lateNightMinutes = (lateNight.durationMs / 60_000L).toInt(),
            quickSkipCount = dashboard.quickSkipCount,
            usedMinutes = (dashboard.effectiveTotalDurationMs / 60_000L).toInt(),
            targetMinutes = dailyTargetMinutes,
            collectionEnabled = readiness.collectionEnabled
        )
    }

    if (showMoodSheet) {
        LaunchedEffect(Unit) { SoundEffects.play(SoundCue.SHEET_OPEN) }
        AlertDialog(
            onDismissRequest = {
                SoundEffects.play(SoundCue.BACK)
                showMoodSheet = false
            },
            containerColor = MindScrollSurfaceElevated,
            titleContentColor = MindScrollTextPrimary,
            textContentColor = MindScrollTextSecondary,
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.sm)
                ) {
                    MindyMascot(expression = liveMindyMood, size = 56.dp, showAccentRing = true)
                    Text("Why this face?", style = MaterialTheme.typography.titleLarge)
                }
            },
            text = {
                Text(moodReasonText, style = MaterialTheme.typography.bodyMedium)
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        SoundEffects.play(SoundCue.BACK)
                        showMoodSheet = false
                    }
                ) {
                    Text("Got it", color = MindScrollAmber, style = MaterialTheme.typography.labelLarge)
                }
            }
        )
    }

    if (showResetBaselineDialog) {
        MindScrollConfirmDialog(
            title = "Reset personal baseline?",
            message = "Clears your learned baseline calibration and restarts observation from right now without deleting your logged sessions.",
            confirmLabel = "Reset baseline",
            onConfirm = {
                showResetBaselineDialog = false
                viewModel.resetPersonalBaseline()
            },
            onDismiss = { showResetBaselineDialog = false }
        )
    }

    if (showDeleteAllUsageDialog) {
        MindScrollConfirmDialog(
            title = "Delete baseline and all usage data?",
            message = "Permanently deletes all local sessions, reels, scrolls, OCR snapshots, daily summaries, and your personal baseline while keeping your preferences.",
            confirmLabel = "Delete data",
            destructive = true,
            onConfirm = {
                showDeleteAllUsageDialog = false
                viewModel.deleteBaselineAndUsageData()
            },
            onDismiss = { showDeleteAllUsageDialog = false }
        )
    }

    if (logoutDialogStage == 1) {
        MindyLogoutStepOneDialog(
            onStayWithMindy = {
                logoutDialogStage = 0
                stayConfettiTick++
            },
            onGoBackToDoomscroll = {
                logoutDialogStage = 2
            },
            onDismiss = { logoutDialogStage = 0 }
        )
    } else if (logoutDialogStage == 2) {
        MindyLogoutScoldDialog(
            onRegretAndStay = {
                logoutDialogStage = 0
                stayConfettiTick++
            },
            onConfirmAbandon = {
                logoutDialogStage = 0
                viewModel.logoutAndClearLocalData()
            },
            onDismiss = { logoutDialogStage = 0 }
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MindScrollBackground),
            contentPadding = PaddingValues(
                horizontal = MindScrollSpacing.lg,
                vertical = MindScrollSpacing.md
            ),
            verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.md)
        ) {
            // 1. Live Dynamic Mindy Identity Hero (tap Mindy for "Why this face?")
            item {
                MindScrollCard(
                    modifier = Modifier.mindScrollStaggerEnter(0, reducedMotion),
                    shape = RoundedCornerShape(MindScrollRadii.xxl),
                    contentPadding = PaddingValues(MindScrollSpacing.lg)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.md),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MindyMascot(
                                expression = liveMindyMood,
                                size = 68.dp,
                                showAccentRing = true,
                                ambientFloat = true,
                                interactive = true,
                                reactionTick = stayConfettiTick,
                                onTap = { showMoodSheet = true }
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = displayName.ifBlank { "Local Profile" },
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MindScrollTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "$language · Tap Mindy for mood",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MindScrollTextSecondary
                                )
                            }
                        }

                        TextButton(
                            onClick = {
                                SoundEffects.play(SoundCue.TAP_SOFT)
                                editingNickname = !editingNickname
                            }
                        ) {
                            Text(
                                text = if (editingNickname) "Done" else "Edit",
                                style = MaterialTheme.typography.labelMedium,
                                color = MindScrollAmber
                            )
                        }
                    }

                    AnimatedVisibility(visible = editingNickname) {
                        Column(modifier = Modifier.padding(top = MindScrollSpacing.md)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = nameDraft,
                                    onValueChange = {
                                        nameDraft = it.take(32)
                                        nameSavedMessage = null
                                    },
                                    singleLine = true,
                                    label = { Text("Nickname") },
                                    placeholder = { Text("Optional") },
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = MindScrollAmber,
                                        unfocusedBorderColor = MindScrollBorder,
                                        focusedLabelColor = MindScrollAmber,
                                        unfocusedLabelColor = MindScrollTextSecondary,
                                        focusedTextColor = MindScrollTextPrimary,
                                        unfocusedTextColor = MindScrollTextPrimary
                                    ),
                                    modifier = Modifier.weight(1f)
                                )
                                MindScrollSecondaryButton(
                                    text = "Save",
                                    soundCue = SoundCue.CONFIRM,
                                    onClick = {
                                        viewModel.setUserDisplayName(nameDraft)
                                        nameSavedMessage = "Saved locally"
                                        editingNickname = false
                                    }
                                )
                            }
                        }
                    }

                    if (nameSavedMessage != null) {
                        Spacer(Modifier.height(MindScrollSpacing.xxs))
                        Text(
                            text = nameSavedMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MindScrollLime
                        )
                    }
                }
            }

            // 2. Mindy Style Customization + Goals Shortcut
            item {
                Column(
                    modifier = Modifier.mindScrollStaggerEnter(1, reducedMotion),
                    verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.sm)
                ) {
                    Text(
                        text = "Mindy style",
                        style = MaterialTheme.typography.titleMedium,
                        color = MindScrollTextPrimary
                    )

                    ProfileMindyStyleCard(
                        personality = personality,
                        frequency = frequency,
                        language = language,
                        humorEnabled = humorEnabled,
                        targetMinutes = dailyTargetMinutes,
                        nightcapUnlocked = sparkStreak.clearEveningsCount >= 7,
                        onSelectPersonality = viewModel::setReminderPersonality,
                        onSelectFrequency = viewModel::setReminderFrequency,
                        onSelectLanguage = viewModel::setPreferredLanguage,
                        onToggleHumor = viewModel::setHumorEnabled
                    )

                    MindScrollCard(
                        onClick = onOpenGoals,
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
                                    .padding(end = MindScrollSpacing.sm),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                val targetHours = dailyTargetMinutes / 60
                                val targetRemainder = dailyTargetMinutes % 60
                                val targetLabel = if (targetHours > 0) {
                                    "${targetHours}h ${targetRemainder.toString().padStart(2, '0')}m"
                                } else {
                                    "${targetRemainder}m"
                                }
                                Text(
                                    text = "Daily target & bedtime",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MindScrollTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "$targetLabel limit · Sleep schedule & break swaps",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MindScrollTextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(MindScrollRadii.pill),
                                color = MindScrollAmberContainer
                            ) {
                                Text(
                                    text = "Goals ›",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MindScrollOnAmberContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 3. App Behavior Switches
            item {
                Column(
                    modifier = Modifier.mindScrollStaggerEnter(2, reducedMotion),
                    verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)
                ) {
                    Text(
                        text = "App behavior",
                        style = MaterialTheme.typography.titleMedium,
                        color = MindScrollTextPrimary
                    )
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(MindScrollRadii.xl),
                        color = MindScrollSurface,
                        border = BorderStroke(1.dp, MindScrollBorder)
                    ) {
                        Column {
                            ProfileSwitchRow(
                                title = "Local capture enabled",
                                subtitle = if (readiness.accessibilityConnected && readiness.collectionEnabled) {
                                    "Scoped accessibility active on-device"
                                } else if (readiness.collectionEnabled) {
                                    "Waiting for Accessibility service permission"
                                } else {
                                    "Collector paused · turn ON to track usage"
                                },
                                checked = readiness.collectionEnabled,
                                onCheckedChange = viewModel::setCollectionEnabled
                            )
                            HorizontalDivider(color = MindScrollBorderSubtle, thickness = 1.dp)
                            ProfileSwitchRow(
                                title = "Reel count pill",
                                subtitle = "Show Mindy & reel count over Reels",
                                checked = overlayEnabled,
                                onCheckedChange = viewModel::setOverlayEnabled
                            )
                            HorizontalDivider(color = MindScrollBorderSubtle, thickness = 1.dp)
                            ProfileSwitchRow(
                                title = "Take me home on break",
                                subtitle = "Return to your phone home screen when you start a break",
                                checked = takeHomeOnBreak,
                                onCheckedChange = viewModel::setTakeHomeOnBreakStart
                            )
                            HorizontalDivider(color = MindScrollBorderSubtle, thickness = 1.dp)
                            ProfileSwitchRow(
                                title = "Sound effects",
                                subtitle = "Play tactile sounds for taps, nudges & rewards",
                                checked = soundEffectsEnabled,
                                playDefaultCue = false,
                                onCheckedChange = { enabled ->
                                    if (!enabled) SoundEffects.playSoundSettingChanged(false)
                                    viewModel.setSoundEffectsEnabled(enabled)
                                    if (enabled) SoundEffects.playSoundSettingChanged(true)
                                }
                            )
                            HorizontalDivider(color = MindScrollBorderSubtle, thickness = 1.dp)
                            ProfileSwitchRow(
                                title = stringResource(MindyStrings.dynamicIconTitleRes(language)),
                                subtitle = stringResource(MindyStrings.dynamicIconHelperRes(language)),
                                checked = dynamicIconEnabled,
                                onCheckedChange = viewModel::setDynamicIconEnabled
                            )
                            DynamicIconPreviewRow(
                                activeBand = if (dynamicIconEnabled) dynamicIconBand else MindyMoodBand.CHILL,
                                dynamicEnabled = dynamicIconEnabled,
                                language = language
                            )
                        }
                    }
                }
            }

            // 4. Privacy Center, Baseline, Export & Mindy Logout Button
            item {
                val readyCount = listOf(
                    readiness.accessibilityEnabled,
                    readiness.usageAccessEnabled,
                    readiness.overlayEnabled,
                    readiness.batteryUnrestricted
                ).count { it }

                Column(
                    modifier = Modifier.mindScrollStaggerEnter(3, reducedMotion),
                    verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.sm)
                ) {
                    Text(
                        text = "Privacy & data",
                        style = MaterialTheme.typography.titleMedium,
                        color = MindScrollTextPrimary
                    )

                    val privacyInteraction = remember { MutableInteractionSource() }
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .mindScrollPressScale(privacyInteraction, reducedMotion = reducedMotion)
                            .clip(RoundedCornerShape(MindScrollRadii.xl))
                            .clickable(
                                interactionSource = privacyInteraction,
                                indication = null,
                                role = Role.Button,
                                onClick = {
                                    SoundEffects.play(SoundCue.TAP_SOFT)
                                    onOpenPrivacyCenter()
                                }
                            ),
                        shape = RoundedCornerShape(MindScrollRadii.xl),
                        color = MindScrollLimeContainer,
                        border = BorderStroke(1.dp, MindScrollLime.copy(alpha = 0.4f))
                    ) {
                        Column(
                            modifier = Modifier.padding(MindScrollSpacing.md),
                            verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)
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
                                    Icon(
                                        imageVector = Icons.Filled.Lock,
                                        contentDescription = null,
                                        tint = MindScrollLime
                                    )
                                    Column {
                                        Text(
                                            text = "Privacy Center",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MindScrollOnLimeContainer
                                        )
                                        Text(
                                            text = "$readyCount / 4 permissions ready",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MindScrollOnLimeContainer.copy(alpha = 0.88f)
                                        )
                                    }
                                }
                                Text(
                                    text = "›",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MindScrollOnLimeContainer
                                )
                            }
                            MindScrollProgressBar(
                                progress = readyCount / 4f,
                                accentColor = MindScrollLime,
                                trackColor = MindScrollBackground.copy(alpha = 0.45f),
                                height = 6.dp
                            )
                        }
                    }

                    MindScrollCard(shape = RoundedCornerShape(MindScrollRadii.xl)) {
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
                                    text = "Baseline & Onboarding",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MindScrollTextPrimary
                                )
                                Text(
                                    text = "${personalBaseline.status.label} · ${personalBaseline.observationDays}/${personalBaseline.requiredDays}d · ${personalBaseline.totalSessionsObserved} sessions",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MindScrollTextSecondary
                                )
                            }
                            TextButton(
                                onClick = {
                                    SoundEffects.play(if (privacyExpanded) SoundCue.TOGGLE_OFF else SoundCue.TOGGLE_ON)
                                    privacyExpanded = !privacyExpanded
                                }
                            ) {
                                Text(
                                    text = if (privacyExpanded) "Less" else "Manage",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MindScrollAmber
                                )
                            }
                        }

                        AnimatedVisibility(
                            visible = privacyExpanded,
                            enter = if (reducedMotion) fadeIn(tween(0)) else expandVertically(tween(220)) + fadeIn(tween(180)),
                            exit = if (reducedMotion) fadeOut(tween(0)) else shrinkVertically(tween(180)) + fadeOut(tween(120))
                        ) {
                            Column(
                                modifier = Modifier.padding(top = MindScrollSpacing.sm),
                                verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)
                                ) {
                                    MindScrollSecondaryButton(
                                        text = "Reset baseline",
                                        onClick = { showResetBaselineDialog = true },
                                        modifier = Modifier.weight(1f)
                                    )
                                    MindScrollSecondaryButton(
                                        text = "Delete usage",
                                        borderColor = MindScrollCoral,
                                        contentColor = MindScrollCoral,
                                        onClick = { showDeleteAllUsageDialog = true },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                MindScrollSecondaryButton(
                                    text = "Replay Onboarding",
                                    onClick = viewModel::replayOnboarding,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }

                    // Demoted outlined Log Out CTA -> triggers 2-step Mindy persuasion popup
                    MindScrollSecondaryButton(
                        text = if (logoutBusy) "Clearing local data..." else "Log out",
                        onClick = { logoutDialogStage = 1 },
                        enabled = !logoutBusy,
                        borderColor = MindScrollCoral.copy(alpha = 0.7f),
                        contentColor = MindScrollCoral,
                        soundCue = SoundCue.ALERT_SOFT,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text(
                        text = "MindScroll v${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MindScrollTextSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // 5. Developer Diagnostics Toggle + All 7 Preserved Tools
            item {
                MindScrollCard(
                    modifier = Modifier.mindScrollStaggerEnter(4, reducedMotion),
                    shape = RoundedCornerShape(MindScrollRadii.xl),
                    onClick = { showDevTools = !showDevTools }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Developer Diagnostics",
                                style = MaterialTheme.typography.titleMedium,
                                color = MindScrollTextPrimary
                            )
                            Text(
                                text = "7 capture, OCR, session & export tools",
                                style = MaterialTheme.typography.bodySmall,
                                color = MindScrollTextSecondary
                            )
                        }
                        Text(
                            text = if (showDevTools) "Hide" else "Show",
                            style = MaterialTheme.typography.labelMedium,
                            color = MindScrollAmber
                        )
                    }
                }
            }

            if (showDevTools) {
                items(DevDiagnosticEntries, key = { it.route }) { entry ->
                    MindScrollCard(
                        elevated = true,
                        shape = RoundedCornerShape(MindScrollRadii.xl),
                        onClick = { onOpenDevRoute(entry.route) }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.sm)
                        ) {
                            Icon(
                                imageVector = entry.icon,
                                contentDescription = entry.title,
                                tint = MindScrollAmber
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entry.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MindScrollTextPrimary
                                )
                                Text(
                                    text = entry.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MindScrollTextSecondary
                                )
                            }
                        }
                    }
                }
            }
        }

        ConfettiBurstOverlay(
            trigger = stayConfettiTick,
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
private fun MindyLogoutStepOneDialog(
    onStayWithMindy: () -> Unit,
    onGoBackToDoomscroll: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MindScrollSurfaceElevated,
        titleContentColor = MindScrollTextPrimary,
        textContentColor = MindScrollTextSecondary,
        title = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.sm)
            ) {
                MindyMascot(
                    expression = MindyExpression.SAD,
                    size = 104.dp,
                    showAccentRing = true,
                    ambientFloat = true
                )
                Text(
                    text = "Are you sure to logout?",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MindScrollTextPrimary,
                    textAlign = TextAlign.Center
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.sm)
            ) {
                Text(
                    text = "We were literally just getting your scroll habits under control. Don't leave me hanging here!",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MindScrollTextSecondary,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(MindScrollSpacing.xxs))
                MindScrollPrimaryButton(
                    text = "No, I'll stay with Mindy & crush my goals",
                    onClick = onStayWithMindy,
                    containerColor = MindScrollLime,
                    contentColor = MindScrollOnLime,
                    soundCue = SoundCue.CELEBRATE,
                    modifier = Modifier.fillMaxWidth()
                )
                MindScrollSecondaryButton(
                    text = "Yes, I will go back to my doomscrolling addiction",
                    onClick = onGoBackToDoomscroll,
                    borderColor = MindScrollCoral.copy(alpha = 0.6f),
                    contentColor = MindScrollCoral,
                    soundCue = SoundCue.ALERT_SOFT,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {}
    )
}

@Composable
private fun MindyLogoutScoldDialog(
    onRegretAndStay: () -> Unit,
    onConfirmAbandon: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MindScrollSurfaceElevated,
        titleContentColor = MindScrollTextPrimary,
        textContentColor = MindScrollTextSecondary,
        title = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.sm)
            ) {
                MindyMascot(
                    expression = MindyExpression.VERY_SAD,
                    size = 112.dp,
                    showAccentRing = true,
                    ambientFloat = true
                )
                Text(
                    text = "Seriously?! After everything we built?!",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MindScrollCoral,
                    textAlign = TextAlign.Center
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.sm)
            ) {
                Surface(
                    shape = RoundedCornerShape(MindScrollRadii.md),
                    color = MindScrollCoralContainer,
                    border = BorderStroke(1.dp, MindScrollCoral.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = "\"Go ahead, trade your sleep and real goals for 300 pointless 6-second clips. Nobody on your For You page cares about your focus like I do — you're going to regret this tonight.\"",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MindScrollOnCoralContainer,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(MindScrollSpacing.md)
                    )
                }
                MindScrollPrimaryButton(
                    text = "No, I regret my decision — I'll stay with you, Mindy",
                    onClick = onRegretAndStay,
                    containerColor = MindScrollAmber,
                    contentColor = MindScrollOnAmber,
                    soundCue = SoundCue.CELEBRATE,
                    modifier = Modifier.fillMaxWidth()
                )
                MindScrollSecondaryButton(
                    text = "Yes, I hate my life & don't want to be productive",
                    onClick = onConfirmAbandon,
                    borderColor = MindScrollCoral,
                    contentColor = MindScrollCoral,
                    soundCue = SoundCue.ALERT_SOFT,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {}
    )
}

@Composable
private fun ProfileMindyStyleCard(
    personality: String,
    frequency: String,
    language: String,
    humorEnabled: Boolean,
    targetMinutes: Int,
    nightcapUnlocked: Boolean,
    onSelectPersonality: (String) -> Unit,
    onSelectFrequency: (String) -> Unit,
    onSelectLanguage: (String) -> Unit,
    onToggleHumor: (Boolean) -> Unit
) {
    val reducedMotion = rememberReducedMotion()
    var previewTick by remember { mutableIntStateOf(0) }

    val previewExpression = remember(personality, humorEnabled) {
        when {
            !humorEnabled -> MindyExpression.CURIOUS
            personality.equals("Sarcastic", ignoreCase = true) -> MindyExpression.UNIMPRESSED
            personality.equals("Minimal", ignoreCase = true) -> MindyExpression.SLEEPY
            else -> MindyExpression.HAPPY
        }
    }
    val sampleLine = remember(personality, language, humorEnabled) {
        if (!humorEnabled) {
            MindyStrings.tonePreviewSample(language, "Minimal")
        } else {
            MindyStrings.tonePreviewSample(language, personality)
        }
    }
    val calmPreview = reducedMotion || isMinimalTone(personality)
    var typedLength by remember(sampleLine, calmPreview) {
        mutableIntStateOf(if (calmPreview) sampleLine.length else 0)
    }
    LaunchedEffect(sampleLine, calmPreview) {
        if (calmPreview) {
            typedLength = sampleLine.length
        } else {
            typedLength = 0
            for (len in 1..sampleLine.length) {
                delay(25L)
                typedLength = len
            }
        }
    }
    val displayedSample = sampleLine.take(typedLength.coerceIn(0, sampleLine.length))

    MindScrollCard(
        elevated = true,
        shape = RoundedCornerShape(MindScrollRadii.xxl),
        contentPadding = PaddingValues(MindScrollSpacing.lg)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MindyCoreView(
                mood = if (isMinimalTone(personality)) 12f else 18f,
                size = 64.dp,
                persona = personaCodeFor(personality),
                nightcap = nightcapUnlocked,
                giggleTick = previewTick,
                useAvatarFrame = true,
                onTap = { previewTick++ }
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Live tone preview",
                    style = MaterialTheme.typography.titleSmall,
                    color = MindScrollTextPrimary
                )
                Surface(
                    shape = RoundedCornerShape(MindScrollRadii.md),
                    color = MindScrollBackground,
                    border = BorderStroke(1.dp, previewExpression.accentColor().copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                ) {
                    Text(
                        text = "\"$displayedSample\"",
                        style = MaterialTheme.typography.bodySmall,
                        color = previewExpression.accentColor(),
                        minLines = 2,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(MindScrollSpacing.md))

        Text(
            text = "Tone",
            style = MaterialTheme.typography.labelMedium,
            color = MindScrollTextSecondary
        )
        Spacer(Modifier.height(MindScrollSpacing.xxs))
        MindScrollSegmentedPill(
            options = ProfilePersonalityOptions,
            selectedIndex = ProfilePersonalityOptions.indexOf(personality).coerceAtLeast(0),
            onSelect = { idx ->
                onSelectPersonality(ProfilePersonalityOptions[idx])
                previewTick++
            }
        )

        Spacer(Modifier.height(MindScrollSpacing.sm))

        Text(
            text = "Nudge pace",
            style = MaterialTheme.typography.labelMedium,
            color = MindScrollTextSecondary
        )
        Spacer(Modifier.height(MindScrollSpacing.xxs))
        MindScrollSegmentedPill(
            options = ProfileFrequencyOptions,
            selectedIndex = ProfileFrequencyOptions.indexOf(frequency).coerceAtLeast(0),
            accentColor = MindScrollLime,
            activeContentColor = MindScrollOnLime,
            onSelect = { idx -> onSelectFrequency(ProfileFrequencyOptions[idx]) }
        )

        Spacer(Modifier.height(MindScrollSpacing.sm))

        Text(
            text = "Language",
            style = MaterialTheme.typography.labelMedium,
            color = MindScrollTextSecondary
        )
        Spacer(Modifier.height(MindScrollSpacing.xxs))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)) {
            items(ProfileLanguageOptions, key = { it }) { option ->
                MindScrollChip(
                    label = option,
                    selected = language == option,
                    accentColor = MindScrollLime,
                    onClick = { onSelectLanguage(option) }
                )
            }
        }

        Spacer(Modifier.height(MindScrollSpacing.sm))
        HorizontalDivider(color = MindScrollBorderSubtle, thickness = 1.dp)
        Spacer(Modifier.height(MindScrollSpacing.xs))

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
                    text = "Playful humor",
                    style = MaterialTheme.typography.titleSmall,
                    color = MindScrollTextPrimary
                )
                Text(
                    text = "Roasts & light banter (never guilt).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MindScrollTextSecondary
                )
            }
            Switch(
                checked = humorEnabled,
                onCheckedChange = { enabled ->
                    SoundEffects.play(if (enabled) SoundCue.TOGGLE_ON else SoundCue.TOGGLE_OFF)
                    onToggleHumor(enabled)
                    previewTick++
                },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = MindScrollOnAmber,
                    checkedTrackColor = MindScrollAmber,
                    uncheckedThumbColor = MindScrollTextSecondary,
                    uncheckedTrackColor = MindScrollSurfaceHighest,
                    uncheckedBorderColor = MindScrollBorder
                )
            )
        }
    }
}

@Composable
private fun ProfileSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    playDefaultCue: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(MindScrollSpacing.md),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = MindScrollSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MindScrollTextPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MindScrollTextSecondary
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = { next ->
                if (playDefaultCue) {
                    SoundEffects.play(if (next) SoundCue.TOGGLE_ON else SoundCue.TOGGLE_OFF)
                }
                onCheckedChange(next)
            },
            colors = SwitchDefaults.colors(
                checkedThumbColor = MindScrollOnAmber,
                checkedTrackColor = MindScrollAmber,
                uncheckedThumbColor = MindScrollTextSecondary,
                uncheckedTrackColor = MindScrollSurfaceHighest,
                uncheckedBorderColor = MindScrollBorder
            )
        )
    }
}

@Composable
private fun DynamicIconPreviewRow(
    activeBand: MindyMoodBand,
    dynamicEnabled: Boolean,
    language: String
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = MindScrollSpacing.md,
                end = MindScrollSpacing.md,
                bottom = MindScrollSpacing.md
            ),
        verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)
    ) {
        Text(
            text = stringResource(MindyStrings.dynamicIconPreviewTitleRes(language)),
            style = MaterialTheme.typography.labelSmall,
            color = MindScrollTextSecondary
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            MindyMoodBand.entries.forEach { band ->
                val isSelected = band == activeBand
                val accent = when (band) {
                    MindyMoodBand.CHILL -> MindScrollLime
                    MindyMoodBand.AWARE -> MindScrollAmber
                    MindyMoodBand.WOBBLY -> Color(0xFFF2A283)
                    MindyMoodBand.TIRED -> MindScrollTextSecondary
                    MindyMoodBand.OVERWHELMED -> MindScrollCoral
                }
                val label = stringResource(MindyStrings.dynamicIconMoodLabelRes(band, language))
                val tileAlpha = if (dynamicEnabled || band == MindyMoodBand.CHILL) 1f else 0.55f
                Surface(
                    shape = RoundedCornerShape(MindScrollRadii.md),
                    color = if (isSelected) accent.copy(alpha = 0.14f) else MindScrollSurfaceElevated,
                    border = BorderStroke(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) accent else MindScrollBorderSubtle
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .alpha(tileAlpha)
                        .semantics(mergeDescendants = true) {
                            selected = isSelected
                            contentDescription = if (isSelected) "$label, active" else label
                        }
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(MindScrollBackground),
                            contentAlignment = Alignment.Center
                        ) {
                            MindyLogo(
                                band = band,
                                size = 30.dp,
                                contentDescription = null
                            )
                        }
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 10.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) MindScrollTextPrimary else MindScrollTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}
