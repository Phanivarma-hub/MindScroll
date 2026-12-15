package com.dynobyte.mindscroll.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dynobyte.mindscroll.BuildConfig
import com.dynobyte.mindscroll.data.WatchedApps
import com.dynobyte.mindscroll.ui.MindScrollViewModel
import com.dynobyte.mindscroll.ui.designsystem.ConfettiBurstOverlay
import com.dynobyte.mindscroll.ui.designsystem.MindScrollCard
import com.dynobyte.mindscroll.ui.designsystem.MindScrollChip
import com.dynobyte.mindscroll.ui.designsystem.MindScrollDurations
import com.dynobyte.mindscroll.ui.designsystem.MindScrollEasings
import com.dynobyte.mindscroll.ui.designsystem.MindScrollNudgeShowcase
import com.dynobyte.mindscroll.ui.designsystem.MindScrollPrimaryButton
import com.dynobyte.mindscroll.ui.designsystem.SleepScheduleEditor
import com.dynobyte.mindscroll.ui.designsystem.formatScheduleClock
import com.dynobyte.mindscroll.ui.designsystem.MindScrollProgressBar
import com.dynobyte.mindscroll.ui.designsystem.MindScrollRiveArtboards
import com.dynobyte.mindscroll.ui.designsystem.MindScrollRiveStage
import com.dynobyte.mindscroll.ui.designsystem.MindScrollSecondaryButton
import com.dynobyte.mindscroll.ui.designsystem.MindyExpression
import com.dynobyte.mindscroll.ui.designsystem.MindyMascot
import com.dynobyte.mindscroll.ui.designsystem.rememberReducedMotion
import com.dynobyte.mindscroll.ui.theme.MindScrollAmber
import com.dynobyte.mindscroll.ui.theme.MindScrollAmberContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollBackground
import com.dynobyte.mindscroll.ui.theme.MindScrollBorder
import com.dynobyte.mindscroll.ui.theme.MindScrollCoral
import com.dynobyte.mindscroll.ui.theme.MindScrollLime
import com.dynobyte.mindscroll.ui.theme.MindScrollLimeContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollOnAmber
import com.dynobyte.mindscroll.ui.theme.MindScrollOnAmberContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollOnCoral
import com.dynobyte.mindscroll.ui.theme.MindScrollOnLimeContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollRadii
import com.dynobyte.mindscroll.ui.theme.MindScrollSpacing
import com.dynobyte.mindscroll.ui.theme.MindScrollSurface
import com.dynobyte.mindscroll.ui.theme.MindScrollSurfaceElevated
import com.dynobyte.mindscroll.ui.theme.MindScrollTextPrimary
import com.dynobyte.mindscroll.ui.theme.MindScrollTextSecondary
import com.dynobyte.mindscroll.util.PackageLabels
import com.dynobyte.mindscroll.util.Permissions

private const val TOTAL_ONBOARDING_STEPS = 11

private val DailyHabitOptions = listOf(
    Triple("Under 1 hr", "Light", MindScrollLime),
    Triple("1–2 hrs", "Balanced", MindScrollAmber),
    Triple("2–4 hrs", "Heavy", MindScrollAmber),
    Triple("4+ hrs", "Marathon", MindScrollCoral)
)

private val InterestOptions = listOf(
    "Tech & Coding",
    "Comedy & Memes",
    "Fitness",
    "Music",
    "Gaming",
    "News & World",
    "Study & Career",
    "Art & Design"
)

private val ScrollTimeOptions = listOf(
    "Morning",
    "Afternoon",
    "Evening",
    "Late night"
)

private val AlternativeOptions = listOf(
    "5-min walk",
    "Water & stretch",
    "Read a few pages",
    "Listen to music",
    "Quick journal",
    "Message a friend"
)

private val PersonalityOptions = listOf(
    Triple("Supportive", "Warm nudges, zero guilt.", MindScrollLime),
    Triple("Sarcastic", "Sharp roasts, friendly heart.", MindScrollAmber),
    Triple("Minimal", "Crisp stats, quiet alerts.", MindScrollTextSecondary)
)

private val FrequencyOptions = listOf("Gentle", "Balanced", "Proactive")

private val LanguageOptions = listOf(
    "English",
    "English + Hinglish",
    "Hindi",
    "Telugu",
    "Tamil"
)

@Composable
fun OnboardingScreen(
    viewModel: MindScrollViewModel,
    onAccept: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val step by viewModel.onboardingStep.collectAsStateWithLifecycle()
    val displayName by viewModel.userDisplayName.collectAsStateWithLifecycle()
    val dailyHabit by viewModel.selfReportedDailyHabit.collectAsStateWithLifecycle()
    val watchedEnabled by viewModel.watchedEnabled.collectAsStateWithLifecycle()
    val customPackages by viewModel.customPackages.collectAsStateWithLifecycle()
    val interests by viewModel.contentInterests.collectAsStateWithLifecycle()
    val scrollTimes by viewModel.typicalScrollTimes.collectAsStateWithLifecycle()
    val bedtimeMinutes by viewModel.bedtimeMinutes.collectAsStateWithLifecycle()
    val wakeupMinutes by viewModel.wakeupMinutes.collectAsStateWithLifecycle()
    val alternatives by viewModel.alternativeActivities.collectAsStateWithLifecycle()
    val personality by viewModel.reminderPersonality.collectAsStateWithLifecycle()
    val frequency by viewModel.reminderFrequency.collectAsStateWithLifecycle()
    val language by viewModel.preferredLanguage.collectAsStateWithLifecycle()

    var nameDraft by remember(displayName) { mutableStateOf(displayName) }
    var understoodPrivacy by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }

    var accessibilityOk by remember { mutableStateOf(Permissions.accessibilityEnabled(context)) }
    var usageOk by remember { mutableStateOf(Permissions.usageAccessGranted(context)) }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                accessibilityOk = Permissions.accessibilityEnabled(context)
                usageOk = Permissions.usageAccessGranted(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    if (showPrivacyDialog) {
        LocalPrivacyDialog(onDismiss = { showPrivacyDialog = false })
    }

    val reducedMotion = rememberReducedMotion()
    val isOptionalStep = step in setOf(1, 2, 4, 5, 6, 8)
    val canAdvance = when (step) {
        9 -> understoodPrivacy
        else -> true
    }

    fun goToStep(target: Int) {
        if (step == 1) {
            viewModel.setUserDisplayName(nameDraft)
        }
        viewModel.setOnboardingStep(target)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MindScrollBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = MindScrollSpacing.xl, vertical = MindScrollSpacing.md)
    ) {
        OnboardingTopBar(
            step = step,
            totalSteps = TOTAL_ONBOARDING_STEPS,
            isOptional = isOptionalStep,
            onBack = { goToStep(step - 1) },
            onSkip = { goToStep(step + 1) }
        )

        Spacer(Modifier.height(MindScrollSpacing.md))

        AnimatedContent(
            targetState = step,
            modifier = Modifier.weight(1f),
            transitionSpec = {
                if (reducedMotion) {
                    EnterTransition.None togetherWith ExitTransition.None
                } else {
                    val forward = targetState >= initialState
                    val slideIn = slideInHorizontally(
                        animationSpec = tween(
                            durationMillis = MindScrollDurations.SURFACE_ENTER_MS,
                            easing = MindScrollEasings.SurfaceEnter
                        )
                    ) { width -> if (forward) width / 3 else -width / 3 }
                    val slideOut = slideOutHorizontally(
                        animationSpec = tween(
                            durationMillis = MindScrollDurations.SURFACE_ENTER_MS,
                            easing = MindScrollEasings.SurfaceEnter
                        )
                    ) { width -> if (forward) -width / 3 else width / 3 }
                    (fadeIn(tween(MindScrollDurations.SURFACE_ENTER_MS)) + slideIn) togetherWith
                        (fadeOut(tween(MindScrollDurations.TAP_FEEDBACK_MS)) + slideOut)
                }
            },
            label = "onboardingStepContent"
        ) { currentStep ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.md)
            ) {
                when (currentStep) {
                    0 -> StitchWelcomeStep()
                    1 -> ProfileNameStep(
                        name = nameDraft,
                        onNameChange = { nameDraft = it.take(32) }
                    )
                    2 -> DailyHabitStep(
                        selected = dailyHabit,
                        onSelect = viewModel::setSelfReportedDailyHabit
                    )
                    3 -> WatchedAppsStep(
                        watchedEnabled = watchedEnabled,
                        customPackages = customPackages,
                        onToggle = viewModel::toggleWatched,
                        onAddCustom = viewModel::addCustomPackage
                    )
                    4 -> InterestsStep(
                        selected = interests,
                        onToggle = viewModel::toggleContentInterest
                    )
                    5 -> ScrollTimesAndBedtimeStep(
                        selectedTimes = scrollTimes,
                        bedtimeMinutes = bedtimeMinutes,
                        wakeupMinutes = wakeupMinutes,
                        onToggleTime = viewModel::toggleScrollTime,
                        onUpdateBedtime = viewModel::setBedtimeMinutes,
                        onUpdateWakeup = viewModel::setWakeupMinutes
                    )
                    6 -> AlternativesStep(
                        selected = alternatives,
                        onToggle = viewModel::toggleAlternativeActivity
                    )
                    7 -> PersonalityStep(
                        personality = personality,
                        frequency = frequency,
                        onSelectPersonality = viewModel::setReminderPersonality,
                        onSelectFrequency = viewModel::setReminderFrequency
                    )
                    8 -> LanguageStep(
                        selected = language,
                        onSelect = viewModel::setPreferredLanguage
                    )
                    9 -> PrivacyAndPermissionsStep(
                        accessibilityOk = accessibilityOk,
                        usageOk = usageOk,
                        understood = understoodPrivacy,
                        onUnderstoodChange = { understoodPrivacy = it },
                        onOpenAccessibility = {
                            Permissions.safeStart(context, Permissions.accessibilitySettingsIntent())
                        },
                        onOpenUsageAccess = {
                            Permissions.safeStart(context, Permissions.usageAccessSettingsIntent(context))
                        }
                    )
                    else -> CompletionStep(
                        displayName = nameDraft,
                        watchedCount = watchedEnabled.size,
                        personality = personality,
                        sleepScheduleLabel = "${formatScheduleClock(bedtimeMinutes)} – ${
                            formatScheduleClock(wakeupMinutes)
                        }"
                    )
                }
            }
        }

        Spacer(Modifier.height(MindScrollSpacing.md))

        val primaryLabel = when (step) {
            0 -> "Meet Mindy  →"
            9 -> "Continue  →"
            10 -> "Enter MindScroll  →"
            else -> "Next  →"
        }
        MindScrollPrimaryButton(
            text = primaryLabel,
            enabled = canAdvance,
            onClick = {
                if (step >= TOTAL_ONBOARDING_STEPS - 1) {
                    viewModel.setUserDisplayName(nameDraft)
                    onAccept()
                } else {
                    goToStep(step + 1)
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
        )

        if (step == 0) {
            Spacer(Modifier.height(MindScrollSpacing.xs))
            TextButton(
                onClick = { showPrivacyDialog = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 44.dp)
            ) {
                Text(
                    text = "How local-first privacy works",
                    style = MaterialTheme.typography.labelMedium,
                    color = MindScrollTextSecondary
                )
            }
        }
    }
}

@Composable
private fun OnboardingTopBar(
    step: Int,
    totalSteps: Int,
    isOptional: Boolean,
    onBack: () -> Unit,
    onSkip: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (step == 0) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(MindScrollCoral),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "M",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = MindScrollOnCoral
                        )
                    }
                    Text(
                        text = "MindScroll",
                        style = MaterialTheme.typography.titleLarge,
                        color = MindScrollTextPrimary
                    )
                }
            } else {
                TextButton(
                    onClick = onBack,
                    contentPadding = PaddingValues(horizontal = MindScrollSpacing.xs)
                ) {
                    Text(
                        text = "← Back",
                        color = MindScrollTextSecondary,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)
            ) {
                if (isOptional) {
                    TextButton(
                        onClick = onSkip,
                        contentPadding = PaddingValues(horizontal = MindScrollSpacing.xs)
                    ) {
                        Text(
                            text = "Skip",
                            color = MindScrollAmber,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(MindScrollRadii.pill),
                    color = MindScrollSurfaceElevated
                ) {
                    Text(
                        text = "${step + 1}/$totalSteps",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MindScrollAmber,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }

        if (step > 0) {
            MindScrollProgressBar(
                progress = ((step + 1).toFloat() / totalSteps.toFloat()).coerceIn(0f, 1f),
                accentColor = if (step == totalSteps - 1) MindScrollLime else MindScrollAmber,
                trackColor = MindScrollSurfaceElevated,
                height = 8.dp
            )
        }
    }
}

@Composable
private fun OnboardingMindyStage(
    expression: MindyExpression,
    caption: String,
    reactionTick: Int = 0
) {
    val reducedMotion = rememberReducedMotion()
    var localPoke by remember { mutableIntStateOf(0) }
    val accent = expression.accentColor()

    MindScrollCard(
        elevated = true,
        shape = RoundedCornerShape(MindScrollRadii.xxl),
        borderColor = accent.copy(alpha = 0.45f),
        contentPadding = PaddingValues(MindScrollSpacing.md)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.md),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MindyMascot(
                expression = expression,
                size = 94.dp,
                showAccentRing = true,
                ambientFloat = true,
                interactive = true,
                reactionTick = reactionTick + localPoke,
                onTap = { localPoke++ }
            )
            Surface(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(
                    topStart = MindScrollRadii.sm,
                    topEnd = MindScrollRadii.lg,
                    bottomEnd = MindScrollRadii.lg,
                    bottomStart = MindScrollRadii.lg
                ),
                color = MindScrollBackground,
                border = BorderStroke(1.dp, MindScrollBorder)
            ) {
                AnimatedContent(
                    targetState = caption,
                    transitionSpec = {
                        if (reducedMotion) {
                            fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                        } else {
                            fadeIn(tween(160)) togetherWith fadeOut(tween(100))
                        }
                    },
                    label = "onboardingMindyCaption"
                ) { text ->
                    Text(
                        text = text,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = MindScrollTextPrimary,
                        modifier = Modifier.padding(MindScrollSpacing.sm)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StitchWelcomeStep() {
    var pokeTick by remember { mutableIntStateOf(0) }
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.lg)
    ) {
        MindScrollCard(
            shape = RoundedCornerShape(MindScrollRadii.xxl),
            borderColor = MindScrollBorder,
            contentPadding = PaddingValues(MindScrollSpacing.lg)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(MindScrollRadii.pill),
                    color = MindScrollLimeContainer
                ) {
                    Row(
                        modifier = Modifier.padding(
                            horizontal = MindScrollSpacing.sm,
                            vertical = MindScrollSpacing.xxs
                        ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xxs)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            tint = MindScrollOnLimeContainer,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "100% Local-First",
                            style = MaterialTheme.typography.labelSmall,
                            color = MindScrollOnLimeContainer
                        )
                    }
                }
                Text(
                    text = "v${BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MindScrollTextSecondary
                )
            }

            Spacer(Modifier.height(MindScrollSpacing.md))

            // Mindy Character Stage (Rive PeekABoo with static mascot fallback)
            MindScrollRiveStage(
                artboardName = MindScrollRiveArtboards.PEEK_A_BOO,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp),
                fallbackContent = {
                    MindyMascot(
                        expression = MindyExpression.EXCITED,
                        size = 188.dp,
                        showAccentRing = true,
                        ambientFloat = true,
                        interactive = true,
                        reactionTick = pokeTick,
                        onTap = { pokeTick++ }
                    )
                }
            )

            Spacer(Modifier.height(MindScrollSpacing.md))

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(MindScrollRadii.xl),
                color = MindScrollSurfaceElevated,
                border = BorderStroke(1.dp, MindScrollBorder)
            ) {
                val bubbleText = buildAnnotatedString {
                    append("\"Hey! I'm ")
                    withStyle(SpanStyle(color = MindScrollAmber, fontWeight = FontWeight.Bold)) {
                        append("Mindy")
                    }
                    append(". I live on your phone, spot scroll spirals, and nudge you back to life.\"")
                }
                Text(
                    text = bubbleText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MindScrollTextPrimary,
                    modifier = Modifier.padding(
                        horizontal = MindScrollSpacing.md,
                        vertical = MindScrollSpacing.sm
                    )
                )
            }
        }

        Text(
            text = "Your brain called. It wants its attention back.",
            style = MaterialTheme.typography.displaySmall,
            color = MindScrollTextPrimary
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs),
            verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)
        ) {
            PromisePill(label = "Mindless Scroll Score", dotColor = MindScrollAmber)
            PromisePill(label = "EN · Hinglish · HI · TE · TA", dotColor = MindScrollCoral)
            PromisePill(label = "JSON & CSV Export", dotColor = MindScrollLime)
        }
    }
}

@Composable
private fun PromisePill(label: String, dotColor: Color) {
    Surface(
        shape = RoundedCornerShape(MindScrollRadii.pill),
        color = MindScrollSurface,
        border = BorderStroke(1.dp, MindScrollBorder)
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = MindScrollSpacing.sm,
                vertical = MindScrollSpacing.xs
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MindScrollTextPrimary
            )
        }
    }
}

@Composable
private fun LocalPrivacyDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MindScrollSurfaceElevated,
        titleContentColor = MindScrollTextPrimary,
        textContentColor = MindScrollTextSecondary,
        title = {
            Text("How local-first privacy works", style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)) {
                BulletLine("No AD_ID in AndroidManifest; raw tracking stays on device and network is used only for activity suggestions.")
                BulletLine("Password fields, keyboard apps, and MindScroll itself are skipped.")
                BulletLine("Raw events delete automatically after 24 hours (daily rollups keep counts only).")
                BulletLine("Tracking arms automatically on setup and sleeps outside watched apps.")
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = "Got it",
                    color = MindScrollAmber,
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    )
}

@Composable
private fun ProfileNameStep(
    name: String,
    onNameChange: (String) -> Unit
) {
    val mood = if (name.isNotBlank()) MindyExpression.HAPPY else MindyExpression.CURIOUS
    val reaction = if (name.isNotBlank()) {
        "Nice to meet you, ${name.trim()}! Stored locally on this phone only."
    } else {
        "What should I call you? Optional — skip anytime."
    }

    StepHeader("Who's scrolling?")
    OnboardingMindyStage(expression = mood, caption = reaction)
    OutlinedTextField(
        value = name,
        onValueChange = onNameChange,
        singleLine = true,
        label = { Text("Nickname") },
        placeholder = { Text("e.g. Alex") },
        colors = onboardingTextFieldColors(),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun DailyHabitStep(
    selected: String,
    onSelect: (String) -> Unit
) {
    var tick by remember { mutableIntStateOf(0) }
    val (mood, reaction) = when (selected) {
        "Under 1 hr" -> MindyExpression.PROUD to "Light scroller already. Let's keep it sharp."
        "1–2 hrs" -> MindyExpression.HAPPY to "Balanced pace — I'll watch for late spirals."
        "2–4 hrs" -> MindyExpression.CURIOUS to "No judgment. Let's spot which sessions count."
        "4+ hrs" -> MindyExpression.SHOCKED to "Thumb marathon status! One small nudge at a time."
        else -> MindyExpression.CURIOUS to "Roughly how long do short feeds steal each day?"
    }

    StepHeader("Daily scroll estimate?")
    OnboardingMindyStage(expression = mood, caption = reaction, reactionTick = tick)

    Column(verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)) {
        DailyHabitOptions.forEach { (option, tag, accent) ->
            val isSelected = selected == option
            VisualOptionCard(
                title = option,
                badge = tag,
                selected = isSelected,
                accentColor = accent,
                onClick = {
                    onSelect(option)
                    tick++
                }
            )
        }
    }
}

@Composable
private fun WatchedAppsStep(
    watchedEnabled: Set<String>,
    customPackages: Set<String>,
    onToggle: (String) -> Unit,
    onAddCustom: (String) -> String?
) {
    var customInput by remember { mutableStateOf("") }
    var customError by remember { mutableStateOf<String?>(null) }
    var showCustom by remember { mutableStateOf(false) }
    var tick by remember { mutableIntStateOf(0) }
    val reducedMotion = rememberReducedMotion()

    val mood = if (watchedEnabled.isEmpty()) MindyExpression.UNIMPRESSED else MindyExpression.EXCITED
    val message = if (watchedEnabled.isEmpty()) {
        "Pick at least one app so I know where to watch."
    } else {
        "Locked onto ${watchedEnabled.size} app(s). Instagram tracks per-reel dwell too."
    }

    StepHeader("Which apps should I watch?")
    OnboardingMindyStage(expression = mood, caption = message, reactionTick = tick)

    val allApps = (WatchedApps.DEFAULT_PACKAGES + customPackages).toList()
    allApps.forEach { pkg ->
        val selected = watchedEnabled.contains(pkg)
        val label = PackageLabels.label(pkg)
        val monogram = label.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "A"
        MindScrollCard(
            elevated = selected,
            borderColor = if (selected) MindScrollAmber else MindScrollBorder,
            onClick = {
                onToggle(pkg)
                tick++
            },
            contentPadding = PaddingValues(MindScrollSpacing.md)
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
                        modifier = Modifier.size(36.dp),
                        shape = CircleShape,
                        color = if (selected) MindScrollAmberContainer else MindScrollSurfaceElevated
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = monogram,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) MindScrollOnAmberContainer else MindScrollTextSecondary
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
                            text = pkg,
                            style = MaterialTheme.typography.labelSmall,
                            color = MindScrollTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(MindScrollRadii.pill),
                    color = if (selected) MindScrollLimeContainer else MindScrollSurfaceElevated
                ) {
                    Text(
                        text = if (selected) "ON" else "OFF",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (selected) MindScrollOnLimeContainer else MindScrollTextSecondary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }

    MindScrollSecondaryButton(
        text = if (showCustom) "Hide custom package" else "+ Add custom package",
        onClick = { showCustom = !showCustom },
        modifier = Modifier.fillMaxWidth()
    )

    AnimatedVisibility(
        visible = showCustom,
        enter = if (reducedMotion) fadeIn(tween(0)) else expandVertically(tween(220)) + fadeIn(tween(180)),
        exit = if (reducedMotion) fadeOut(tween(0)) else shrinkVertically(tween(180)) + fadeOut(tween(120))
    ) {
        MindScrollCard(contentPadding = PaddingValues(MindScrollSpacing.md)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = customInput,
                    onValueChange = {
                        customInput = it
                        customError = null
                    },
                    singleLine = true,
                    placeholder = { Text("com.example.app") },
                    colors = onboardingTextFieldColors(),
                    modifier = Modifier.weight(1f)
                )
                MindScrollSecondaryButton(
                    text = "Add",
                    onClick = {
                        val error = onAddCustom(customInput)
                        if (error == null) {
                            customInput = ""
                            showCustom = false
                        } else {
                            customError = error
                        }
                    }
                )
            }
            if (customError != null) {
                Spacer(Modifier.height(MindScrollSpacing.xxs))
                Text(
                    text = customError.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MindScrollCoral
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InterestsStep(
    selected: Set<String>,
    onToggle: (String) -> Unit
) {
    var tick by remember { mutableIntStateOf(0) }
    val mood = if (selected.isEmpty()) MindyExpression.CURIOUS else MindyExpression.EXCITED
    val message = if (selected.isEmpty()) {
        "What topics usually pull you into the rabbit hole?"
    } else {
        "${selected.size} topic(s) tagged for smarter break ideas."
    }

    StepHeader("What hooks your feed?")
    OnboardingMindyStage(expression = mood, caption = message, reactionTick = tick)
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs),
        verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)
    ) {
        InterestOptions.forEach { item ->
            MindScrollChip(
                label = item,
                selected = selected.contains(item),
                onClick = {
                    onToggle(item)
                    tick++
                }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScrollTimesAndBedtimeStep(
    selectedTimes: Set<String>,
    bedtimeMinutes: Int,
    wakeupMinutes: Int,
    onToggleTime: (String) -> Unit,
    onUpdateBedtime: (Int) -> Unit,
    onUpdateWakeup: (Int) -> Unit
) {
    var tick by remember { mutableIntStateOf(0) }
    val bedtimeHour = bedtimeMinutes / 60
    val lateNight = selectedTimes.contains("Late night") || bedtimeHour in listOf(0, 1, 2)
    val mood = if (lateNight) MindyExpression.SAD else MindyExpression.HAPPY
    val message = if (lateNight) {
        "Late-night scrolling hits sleep hard — I'll track your sleep window."
    } else {
        "Pick your danger hours and sleep schedule."
    }

    StepHeader("When do you scroll & sleep?")
    OnboardingMindyStage(expression = mood, caption = message, reactionTick = tick)

    Text(
        text = "Peak scroll windows",
        style = MaterialTheme.typography.titleSmall,
        color = MindScrollTextPrimary
    )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs),
        verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)
    ) {
        ScrollTimeOptions.forEach { slot ->
            MindScrollChip(
                label = slot,
                selected = selectedTimes.contains(slot),
                onClick = {
                    onToggleTime(slot)
                    tick++
                }
            )
        }
    }

    SleepScheduleEditor(
        bedtimeMinutes = bedtimeMinutes,
        wakeupMinutes = wakeupMinutes,
        onUpdateBedtime = {
            onUpdateBedtime(it)
            tick++
        },
        onUpdateWakeup = {
            onUpdateWakeup(it)
            tick++
        },
        bedtimeAccent = MindScrollLime,
        wakeupAccent = MindScrollAmber,
        pillContainerColor = MindScrollLimeContainer,
        pillContentColor = MindScrollOnLimeContainer
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AlternativesStep(
    selected: Set<String>,
    onToggle: (String) -> Unit
) {
    var tick by remember { mutableIntStateOf(0) }
    val mood = if (selected.isEmpty()) MindyExpression.CURIOUS else MindyExpression.PROUD
    val message = if (selected.isEmpty()) {
        "Pick a few offline resets you actually enjoy."
    } else {
        "${selected.size} swap(s) queued for future break nudges!"
    }

    StepHeader("Pick your offline resets")
    OnboardingMindyStage(expression = mood, caption = message, reactionTick = tick)
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs),
        verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)
    ) {
        AlternativeOptions.forEach { item ->
            MindScrollChip(
                label = item,
                selected = selected.contains(item),
                accentColor = MindScrollLime,
                onClick = {
                    onToggle(item)
                    tick++
                }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PersonalityStep(
    personality: String,
    frequency: String,
    onSelectPersonality: (String) -> Unit,
    onSelectFrequency: (String) -> Unit
) {
    var tick by remember { mutableIntStateOf(0) }
    val (mood, preview) = when (personality) {
        "Sarcastic" -> MindyExpression.UNIMPRESSED to "\"17 reels in 4 minutes? Your thumb deserves overtime pay.\""
        "Minimal" -> MindyExpression.SLEEPY to "\"15m logged. Ready to pause?\""
        else -> MindyExpression.HAPPY to "\"Quick breather? You've got cooler things waiting.\""
    }

    StepHeader("How should Mindy talk?")
    OnboardingMindyStage(expression = mood, caption = preview, reactionTick = tick)
    MindScrollNudgeShowcase(modifier = Modifier.fillMaxWidth())

    Column(verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)) {
        PersonalityOptions.forEach { (option, description, accent) ->
            VisualOptionCard(
                title = option,
                badge = description,
                selected = personality == option,
                accentColor = accent,
                onClick = {
                    onSelectPersonality(option)
                    tick++
                }
            )
        }
    }

    Text(
        text = "Nudge pace",
        style = MaterialTheme.typography.titleSmall,
        color = MindScrollTextPrimary
    )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs),
        verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)
    ) {
        FrequencyOptions.forEach { option ->
            MindScrollChip(
                label = option,
                selected = frequency == option,
                onClick = { onSelectFrequency(option) }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LanguageStep(
    selected: String,
    onSelect: (String) -> Unit
) {
    var tick by remember { mutableIntStateOf(0) }
    StepHeader("Preferred language")
    OnboardingMindyStage(
        expression = MindyExpression.EXCITED,
        caption = "$selected locked in — saved locally on this device.",
        reactionTick = tick
    )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs),
        verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)
    ) {
        LanguageOptions.forEach { lang ->
            MindScrollChip(
                label = lang,
                selected = selected == lang,
                accentColor = MindScrollLime,
                onClick = {
                    onSelect(lang)
                    tick++
                }
            )
        }
    }
}

@Composable
private fun PrivacyAndPermissionsStep(
    accessibilityOk: Boolean,
    usageOk: Boolean,
    understood: Boolean,
    onUnderstoodChange: (Boolean) -> Unit,
    onOpenAccessibility: () -> Unit,
    onOpenUsageAccess: () -> Unit
) {
    val grantedCount = (if (accessibilityOk) 1 else 0) + (if (usageOk) 1 else 0)
    val mood = when (grantedCount) {
        2 -> MindyExpression.PROUD
        1 -> MindyExpression.HAPPY
        else -> MindyExpression.CURIOUS
    }

    StepHeader("Permissions & local promise")
    OnboardingMindyStage(
        expression = mood,
        caption = when (grantedCount) {
            2 -> "Both permissions ready! Confirm below to finish."
            1 -> "1 of 2 permissions ready — grant the second or finish anytime."
            else -> "Grant Accessibility & Usage Access so I can observe watched apps locally."
        }
    )

    // Visual 2-step readiness bar
    MindScrollProgressBar(
        progress = grantedCount / 2f,
        accentColor = if (grantedCount == 2) MindScrollLime else MindScrollAmber,
        height = 8.dp
    )

    PermissionExplainCard(
        title = "Accessibility service",
        why = "Detects watched-app scrolling and Instagram Reels.",
        granted = accessibilityOk,
        onOpenSettings = onOpenAccessibility
    )
    PermissionExplainCard(
        title = "Usage access",
        why = "Measures session durations and today's totals.",
        granted = usageOk,
        onOpenSettings = onOpenUsageAccess
    )

    MindScrollCard(contentPadding = PaddingValues(MindScrollSpacing.md)) {
        Text(
            text = "Local-first guardrails",
            style = MaterialTheme.typography.titleSmall,
            color = MindScrollTextPrimary
        )
        Spacer(Modifier.height(MindScrollSpacing.xxs))
        BulletLine("No AD_ID; backups disabled. Network is used only for activity suggestions.")
        BulletLine("Password fields, keyboards, and MindScroll itself are skipped.")
        BulletLine("Raw logs purge after 24 hours; pause anytime in Profile.")
    }

    MindScrollCard(
        elevated = true,
        borderColor = if (understood) MindScrollLime else MindScrollAmber,
        contentPadding = PaddingValues(MindScrollSpacing.sm)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(MindScrollRadii.md))
                .clickable { onUnderstoodChange(!understood) }
                .padding(MindScrollSpacing.xxs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = understood,
                onCheckedChange = onUnderstoodChange,
                colors = CheckboxDefaults.colors(
                    checkedColor = MindScrollAmber,
                    checkmarkColor = MindScrollOnAmber,
                    uncheckedColor = MindScrollTextSecondary
                )
            )
            Text(
                text = "I understand how MindScroll handles data on this device.",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MindScrollTextPrimary
            )
        }
    }
}

@Composable
private fun CompletionStep(
    displayName: String,
    watchedCount: Int,
    personality: String,
    sleepScheduleLabel: String
) {
    val greeting = if (displayName.isNotBlank()) "You're in, $displayName!" else "You're all set!"
    var celebrateTick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { celebrateTick = 1 }

    Box(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.md)
        ) {
            Spacer(Modifier.height(MindScrollSpacing.sm))
            MindyMascot(
                expression = MindyExpression.EXCITED,
                size = 152.dp,
                showAccentRing = true,
                ambientFloat = true,
                interactive = true,
                reactionTick = celebrateTick,
                onTap = { celebrateTick++ }
            )
            Text(
                text = greeting,
                style = MaterialTheme.typography.displaySmall,
                color = MindScrollTextPrimary,
                textAlign = TextAlign.Center
            )
            MindScrollCard(
                elevated = true,
                borderColor = MindScrollLime.copy(alpha = 0.45f)
            ) {
                SummaryRow("Watched apps", "$watchedCount selected")
                SummaryRow("Mindy tone", personality)
                SummaryRow("Sleep schedule", sleepScheduleLabel)
                SummaryRow("Capture state", "Armed (toggle anytime)")
            }
        }

        ConfettiBurstOverlay(
            trigger = celebrateTick,
            modifier = Modifier
                .fillMaxWidth()
                .height(260.dp)
        )
    }
}

@Composable
private fun VisualOptionCard(
    title: String,
    badge: String,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit
) {
    MindScrollCard(
        elevated = selected,
        borderColor = if (selected) accentColor else MindScrollBorder,
        onClick = onClick,
        contentPadding = PaddingValues(MindScrollSpacing.md)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (selected) accentColor else MindScrollTextPrimary
                )
                Text(
                    text = badge,
                    style = MaterialTheme.typography.bodySmall,
                    color = MindScrollTextSecondary
                )
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = "Selected",
                    tint = accentColor
                )
            }
        }
    }
}

@Composable
private fun StepHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.headlineMedium,
        color = MindScrollTextPrimary
    )
}

@Composable
private fun PermissionExplainCard(
    title: String,
    why: String,
    granted: Boolean,
    onOpenSettings: () -> Unit
) {
    MindScrollCard(
        borderColor = if (granted) MindScrollLime.copy(alpha = 0.65f) else MindScrollBorder,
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
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MindScrollTextPrimary
                )
                Text(
                    text = why,
                    style = MaterialTheme.typography.bodySmall,
                    color = MindScrollTextSecondary
                )
            }
            if (granted) {
                Surface(
                    shape = RoundedCornerShape(MindScrollRadii.pill),
                    color = MindScrollLimeContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = "Granted",
                            tint = MindScrollOnLimeContainer,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Ready",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MindScrollOnLimeContainer
                        )
                    }
                }
            } else {
                MindScrollSecondaryButton(
                    text = "Grant",
                    onClick = onOpenSettings
                )
            }
        }
    }
}

@Composable
private fun BulletLine(text: String) {
    Row(verticalAlignment = Alignment.Top) {
        Text(
            text = "•",
            style = MaterialTheme.typography.bodyLarge,
            color = MindScrollLime,
            modifier = Modifier.padding(end = MindScrollSpacing.xs)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MindScrollTextSecondary
        )
    }
}

@Composable
private fun SummaryRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = MindScrollSpacing.xxs),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MindScrollTextSecondary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            color = MindScrollTextPrimary
        )
    }
}

@Composable
private fun onboardingTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = MindScrollAmber,
    unfocusedBorderColor = MindScrollBorder,
    focusedLabelColor = MindScrollAmber,
    unfocusedLabelColor = MindScrollTextSecondary,
    focusedTextColor = MindScrollTextPrimary,
    unfocusedTextColor = MindScrollTextPrimary
)
