package com.dynobyte.mindscroll.ui.screens

import android.content.Intent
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
import androidx.compose.material.icons.filled.Close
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
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dynobyte.mindscroll.BuildConfig
import com.dynobyte.mindscroll.data.AppUsageSummary
import com.dynobyte.mindscroll.data.WatchedApps
import com.dynobyte.mindscroll.debug.Exporter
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
import com.dynobyte.mindscroll.ui.designsystem.MindyMascot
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
import com.dynobyte.mindscroll.ui.theme.MindScrollErrorContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollLime
import com.dynobyte.mindscroll.ui.theme.MindScrollLimeContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollOnAmber
import com.dynobyte.mindscroll.ui.theme.MindScrollOnAmberContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollOnCoral
import com.dynobyte.mindscroll.ui.theme.MindScrollOnCoralContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollOnErrorContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollOnLime
import com.dynobyte.mindscroll.ui.theme.MindScrollOnLimeContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollRadii
import com.dynobyte.mindscroll.ui.theme.MindScrollSpacing
import com.dynobyte.mindscroll.ui.theme.MindScrollSurface
import com.dynobyte.mindscroll.ui.theme.MindScrollSurfaceElevated
import com.dynobyte.mindscroll.ui.theme.MindScrollSurfaceHighest
import com.dynobyte.mindscroll.ui.theme.MindScrollTextPrimary
import com.dynobyte.mindscroll.ui.theme.MindScrollTextSecondary
import com.dynobyte.mindscroll.util.PackageLabels
import com.dynobyte.mindscroll.util.TimeFormat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private val ProfilePersonalityOptions = listOf("Supportive", "Sarcastic", "Minimal")
private val ProfileFrequencyOptions = listOf("Gentle", "Balanced", "Proactive")
private val ProfileLanguageOptions = listOf(
    "English",
    "English + Hinglish",
    "Hindi",
    "Telugu",
    "Tamil"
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
        title = "Export & Data",
        description = "Discovery Mode, JSON/CSV export & clear data",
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
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val reducedMotion = rememberReducedMotion()

    val readiness by viewModel.captureReadiness.collectAsStateWithLifecycle()
    val displayName by viewModel.userDisplayName.collectAsStateWithLifecycle()
    val language by viewModel.preferredLanguage.collectAsStateWithLifecycle()
    val personality by viewModel.reminderPersonality.collectAsStateWithLifecycle()
    val frequency by viewModel.reminderFrequency.collectAsStateWithLifecycle()
    val humorEnabled by viewModel.humorEnabled.collectAsStateWithLifecycle()
    val watchedEnabled by viewModel.watchedEnabled.collectAsStateWithLifecycle()
    val customPackages by viewModel.customPackages.collectAsStateWithLifecycle()
    val overlayEnabled by viewModel.overlayEnabled.collectAsStateWithLifecycle()
    val takeHomeOnBreak by viewModel.takeHomeOnBreakStart.collectAsStateWithLifecycle()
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

    var busyExportKind by remember { mutableStateOf<String?>(null) }
    var exportToast by remember { mutableStateOf<String?>(null) }
    var exportIsError by remember { mutableStateOf(false) }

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
        AlertDialog(
            onDismissRequest = { showMoodSheet = false },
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
                TextButton(onClick = { showMoodSheet = false }) {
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

    fun launchShare(files: List<java.io.File>, mimeType: String, title: String) {
        val intent = Exporter.shareIntent(context, files, mimeType)
        context.startActivity(Intent.createChooser(intent, title))
    }

    val trackedPreview = remember(watchedEnabled) {
        if (watchedEnabled.isEmpty()) {
            "None enabled"
        } else {
            watchedEnabled.take(4).joinToString(", ") { PackageLabels.label(it) }
        }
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

                        TextButton(onClick = { editingNickname = !editingNickname }) {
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
                        }
                    }

                    ProfileTrackedAppsButtonCard(
                        watchedEnabled = watchedEnabled,
                        customPackages = customPackages,
                        trackedPreview = trackedPreview,
                        appBreakdowns = dashboard.appBreakdowns,
                        onToggleWatched = viewModel::toggleWatched,
                        onAddCustomPackage = viewModel::addCustomPackage,
                        onRemoveCustomPackage = viewModel::removeCustomPackage
                    )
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
                                onClick = onOpenPrivacyCenter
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
                            TextButton(onClick = { privacyExpanded = !privacyExpanded }) {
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

                    // 3D Tactile Export Pair
                    val busy = busyExportKind != null
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.sm)
                    ) {
                        MindScrollPrimaryButton(
                            text = "Export JSON",
                            onClick = {
                                scope.launch {
                                    busyExportKind = "json"
                                    exportToast = null
                                    exportIsError = false
                                    try {
                                        val file = viewModel.exportJson()
                                        launchShare(listOf(file), "application/json", "Share MindScroll JSON")
                                        exportToast = "Prepared ${file.name} locally on your device."
                                    } catch (t: Throwable) {
                                        if (t is CancellationException) throw t
                                        exportIsError = true
                                        exportToast = "JSON export failed: ${t.message ?: "unknown error"}"
                                    } finally {
                                        busyExportKind = null
                                    }
                                }
                            },
                            enabled = !busy,
                            loading = busyExportKind == "json",
                            modifier = Modifier.weight(1f)
                        )
                        MindScrollSecondaryButton(
                            text = if (busyExportKind == "csv") "Exporting..." else "Export CSV",
                            onClick = {
                                scope.launch {
                                    busyExportKind = "csv"
                                    exportToast = null
                                    exportIsError = false
                                    try {
                                        val files = viewModel.exportCsv()
                                        launchShare(files, "text/csv", "Share MindScroll CSV")
                                        exportToast = "Prepared ${files.size} CSV file(s) locally on your device."
                                    } catch (t: Throwable) {
                                        if (t is CancellationException) throw t
                                        exportIsError = true
                                        exportToast = "CSV export failed: ${t.message ?: "unknown error"}"
                                    } finally {
                                        busyExportKind = null
                                    }
                                }
                            },
                            enabled = !busy,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (exportToast != null) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(MindScrollRadii.xl),
                            color = if (exportIsError) MindScrollErrorContainer else MindScrollLimeContainer,
                            border = BorderStroke(1.dp, MindScrollBorder)
                        ) {
                            Text(
                                text = exportToast.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (exportIsError) MindScrollOnErrorContainer else MindScrollOnLimeContainer,
                                modifier = Modifier.padding(
                                    horizontal = MindScrollSpacing.lg,
                                    vertical = MindScrollSpacing.sm
                                )
                            )
                        }
                    }

                    // Demoted outlined Log Out CTA -> triggers 2-step Mindy persuasion popup
                    MindScrollSecondaryButton(
                        text = if (logoutBusy) "Clearing local data..." else "Log out",
                        onClick = { logoutDialogStage = 1 },
                        enabled = !logoutBusy,
                        borderColor = MindScrollCoral.copy(alpha = 0.7f),
                        contentColor = MindScrollCoral,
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
                    modifier = Modifier.fillMaxWidth()
                )
                MindScrollSecondaryButton(
                    text = "Yes, I will go back to my doomscrolling addiction",
                    onClick = onGoBackToDoomscroll,
                    borderColor = MindScrollCoral.copy(alpha = 0.6f),
                    contentColor = MindScrollCoral,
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
                    modifier = Modifier.fillMaxWidth()
                )
                MindScrollSecondaryButton(
                    text = "Yes, I hate my life & don't want to be productive",
                    onClick = onConfirmAbandon,
                    borderColor = MindScrollCoral,
                    contentColor = MindScrollCoral,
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
            onCheckedChange = onCheckedChange,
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
private fun ProfileTrackedAppsButtonCard(
    watchedEnabled: Set<String>,
    customPackages: Set<String>,
    trackedPreview: String,
    appBreakdowns: List<AppUsageSummary>,
    onToggleWatched: (String) -> Unit,
    onAddCustomPackage: (String) -> String?,
    onRemoveCustomPackage: (String) -> Unit
) {
    val allPackages = remember(customPackages) {
        (WatchedApps.DEFAULT_PACKAGES + customPackages).toList()
    }
    val usageByPkg = remember(appBreakdowns) {
        appBreakdowns.associateBy { it.packageName }
    }
    var expanded by remember { mutableStateOf(false) }
    var showAddPackage by remember { mutableStateOf(false) }
    var pkgInput by remember { mutableStateOf("") }
    var pkgError by remember { mutableStateOf<String?>(null) }
    val reducedMotion = rememberReducedMotion()

    MindScrollCard(
        shape = RoundedCornerShape(MindScrollRadii.xl),
        contentPadding = PaddingValues(MindScrollSpacing.md)
    ) {
        val toggleExpanded = {
            val next = !expanded
            expanded = next
            if (!next) {
                showAddPackage = false
                pkgError = null
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(MindScrollRadii.md))
                .clickable(role = Role.Button, onClick = toggleExpanded)
                .padding(vertical = MindScrollSpacing.xxs),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = MindScrollSpacing.sm),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Tracked apps",
                        style = MaterialTheme.typography.titleSmall,
                        color = MindScrollTextPrimary
                    )
                    Surface(
                        shape = RoundedCornerShape(MindScrollRadii.pill),
                        color = MindScrollSurfaceElevated
                    ) {
                        Text(
                            text = "${watchedEnabled.size} on",
                            style = MaterialTheme.typography.labelSmall,
                            color = MindScrollAmber,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                Text(
                    text = trackedPreview,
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
                    text = if (expanded) "Hide" else "Manage",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MindScrollOnAmberContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }

        AnimatedVisibility(
            visible = expanded,
            enter = if (reducedMotion) fadeIn(tween(0)) else expandVertically(tween(220)) + fadeIn(tween(180)),
            exit = if (reducedMotion) fadeOut(tween(0)) else shrinkVertically(tween(180)) + fadeOut(tween(120))
        ) {
            Column(modifier = Modifier.padding(top = MindScrollSpacing.sm)) {
                HorizontalDivider(color = MindScrollBorderSubtle, thickness = 1.dp)
                Spacer(Modifier.height(MindScrollSpacing.sm))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Select apps or add a package",
                        style = MaterialTheme.typography.labelMedium,
                        color = MindScrollTextSecondary
                    )
                    Surface(
                        shape = RoundedCornerShape(MindScrollRadii.pill),
                        color = MindScrollSurfaceElevated,
                        modifier = Modifier
                            .clip(RoundedCornerShape(MindScrollRadii.pill))
                            .clickable(role = Role.Button) { showAddPackage = !showAddPackage }
                    ) {
                        Text(
                            text = if (showAddPackage) "Close" else "+ Package",
                            style = MaterialTheme.typography.labelSmall,
                            color = MindScrollLime,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }

                Spacer(Modifier.height(MindScrollSpacing.xs))

                allPackages.forEachIndexed { index, pkg ->
                    if (index > 0) {
                        HorizontalDivider(color = MindScrollBorderSubtle, thickness = 1.dp)
                    }
                    val isSelected = watchedEnabled.contains(pkg)
                    val isCustom = !WatchedApps.isDefaultPackage(pkg)
                    val usedToday = usageByPkg[pkg]?.effectiveDurationMs ?: 0L
                    val label = PackageLabels.label(pkg)
                    val monogram = label.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "A"

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = MindScrollSpacing.xs),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = MindScrollSpacing.sm),
                            horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.sm),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                modifier = Modifier.size(34.dp),
                                shape = CircleShape,
                                color = if (isSelected) MindScrollAmberContainer else MindScrollSurfaceElevated
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = monogram,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSelected) MindScrollOnAmberContainer else MindScrollTextSecondary
                                    )
                                }
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MindScrollTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (usedToday > 0L) {
                                        "${TimeFormat.formatDuration(usedToday)} today"
                                    } else {
                                        pkg
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MindScrollTextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xxs)
                        ) {
                            if (isCustom) {
                                IconButton(onClick = { onRemoveCustomPackage(pkg) }) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Remove $pkg",
                                        tint = MindScrollCoral
                                    )
                                }
                            }
                            Switch(
                                checked = isSelected,
                                onCheckedChange = { onToggleWatched(pkg) },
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

                AnimatedVisibility(
                    visible = showAddPackage,
                    enter = if (reducedMotion) fadeIn(tween(0)) else expandVertically(tween(220)) + fadeIn(tween(180)),
                    exit = if (reducedMotion) fadeOut(tween(0)) else shrinkVertically(tween(180)) + fadeOut(tween(120))
                ) {
                    Column(modifier = Modifier.padding(top = MindScrollSpacing.sm)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = pkgInput,
                                onValueChange = {
                                    pkgInput = it
                                    pkgError = null
                                },
                                singleLine = true,
                                placeholder = { Text("com.example.app") },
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
                                text = "Add",
                                onClick = {
                                    val error = onAddCustomPackage(pkgInput)
                                    if (error == null) {
                                        pkgInput = ""
                                        showAddPackage = false
                                    } else {
                                        pkgError = error
                                    }
                                }
                            )
                        }
                        if (pkgError != null) {
                            Spacer(Modifier.height(MindScrollSpacing.xxs))
                            Text(
                                text = pkgError.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MindScrollCoral
                            )
                        }
                    }
                }
            }
        }
    }
}
