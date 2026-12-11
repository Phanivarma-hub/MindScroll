package com.dynobyte.mindscroll.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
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
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dynobyte.mindscroll.BuildConfig
import com.dynobyte.mindscroll.data.WatchedApps
import com.dynobyte.mindscroll.ui.MindScrollViewModel
import com.dynobyte.mindscroll.ui.designsystem.MindScrollCard
import com.dynobyte.mindscroll.ui.designsystem.MindScrollChip
import com.dynobyte.mindscroll.ui.designsystem.MindScrollDurations
import com.dynobyte.mindscroll.ui.designsystem.MindScrollEasings
import com.dynobyte.mindscroll.ui.designsystem.MindScrollPrimaryButton
import com.dynobyte.mindscroll.ui.designsystem.MindScrollSecondaryButton
import com.dynobyte.mindscroll.ui.designsystem.MindyExpression
import com.dynobyte.mindscroll.ui.designsystem.MindyMascot
import com.dynobyte.mindscroll.ui.designsystem.MindyMessageCard
import com.dynobyte.mindscroll.ui.designsystem.rememberReducedMotion
import com.dynobyte.mindscroll.ui.theme.MindScrollAmber
import com.dynobyte.mindscroll.ui.theme.MindScrollBackground
import com.dynobyte.mindscroll.ui.theme.MindScrollBorder
import com.dynobyte.mindscroll.ui.theme.MindScrollCoral
import com.dynobyte.mindscroll.ui.theme.MindScrollLime
import com.dynobyte.mindscroll.ui.theme.MindScrollLimeContainer
import com.dynobyte.mindscroll.ui.theme.MindScrollOnAmber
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
    "Under 1 hr",
    "1–2 hrs",
    "2–4 hrs",
    "4+ hrs"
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

private val BedtimeOptions = listOf(
    22 to "10:00 PM",
    23 to "11:00 PM",
    0 to "12:00 AM",
    1 to "1:00 AM"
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
    "Supportive" to "Warm encouragement without guilt trips.",
    "Sarcastic" to "Playful reality checks with zero shaming.",
    "Minimal" to "Short, quiet nudges only when needed."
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
    val bedtimeHour by viewModel.bedtimeHour.collectAsStateWithLifecycle()
    val alternatives by viewModel.alternativeActivities.collectAsStateWithLifecycle()
    val personality by viewModel.reminderPersonality.collectAsStateWithLifecycle()
    val frequency by viewModel.reminderFrequency.collectAsStateWithLifecycle()
    val language by viewModel.preferredLanguage.collectAsStateWithLifecycle()

    var nameDraft by remember(displayName) { mutableStateOf(displayName) }
    var understoodPrivacy by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }

    var accessibilityOk by remember { mutableStateOf(Permissions.accessibilityEnabled(context)) }
    var usageOk by remember { mutableStateOf(Permissions.usageAccessGranted(context)) }
    var notificationsOk by remember { mutableStateOf(Permissions.notificationsGranted(context)) }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                accessibilityOk = Permissions.accessibilityEnabled(context)
                usageOk = Permissions.usageAccessGranted(context)
                notificationsOk = Permissions.notificationsGranted(context)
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
            .padding(horizontal = MindScrollSpacing.xl, vertical = MindScrollSpacing.lg)
    ) {
        // Stitch Top Editorial Bar & Progress Dots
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
                verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.lg)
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
                        bedtimeHour = bedtimeHour,
                        onToggleTime = viewModel::toggleScrollTime,
                        onSelectBedtime = viewModel::setBedtimeHour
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
                        notificationsOk = notificationsOk,
                        understood = understoodPrivacy,
                        onUnderstoodChange = { understoodPrivacy = it },
                        onOpenAccessibility = {
                            Permissions.safeStart(context, Permissions.accessibilitySettingsIntent())
                        },
                        onOpenUsageAccess = {
                            Permissions.safeStart(context, Permissions.usageAccessSettingsIntent(context))
                        },
                        onOpenNotifications = {
                            Permissions.safeStart(
                                context,
                                Permissions.notificationSettingsIntent(context)
                            )
                        }
                    )
                    else -> CompletionStep(
                        displayName = nameDraft,
                        watchedCount = watchedEnabled.size,
                        personality = personality,
                        bedtimeLabel = BedtimeOptions.firstOrNull { it.first == bedtimeHour }?.second
                            ?: "11:00 PM"
                    )
                }
            }
        }

        Spacer(Modifier.height(MindScrollSpacing.md))

        // Thumb-friendly bottom actions matching Stitch pill CTA
        val primaryLabel = when (step) {
            0 -> "Meet Mindy & set up profile  →"
            9 -> "Continue to finish  →"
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
            StitchProgressDots(currentStep = step, totalSteps = totalSteps)
        }
    }
}

@Composable
private fun StitchProgressDots(currentStep: Int, totalSteps: Int) {
    // Group 11 steps into 4 clean Stitch indicator dots on step 0, or show exact 4-segment dots.
    val activeSegment = ((currentStep * 4) / totalSteps).coerceIn(0, 3)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xxs)
    ) {
        for (idx in 0 until 4) {
            val active = idx == activeSegment
            val completed = idx < activeSegment
            Box(
                modifier = Modifier
                    .width(if (active) 24.dp else 8.dp)
                    .height(8.dp)
                    .clip(RoundedCornerShape(MindScrollRadii.pill))
                    .background(
                        when {
                            active -> MindScrollAmber
                            completed -> MindScrollLime.copy(alpha = 0.7f)
                            else -> MindScrollBorder
                        }
                    )
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StitchWelcomeStep() {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.lg)
    ) {
        // Asymmetric Hero Stage Card (rounded-2xl = 32.dp, surface #191A17, outline #36372F)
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
                    text = "v${BuildConfig.VERSION_NAME} · ANDROID",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = MindScrollTextSecondary
                )
            }

            Spacer(Modifier.height(MindScrollSpacing.md))

            // Mindy Character Stage (192.dp circle with animated mascot_overexcited.png)
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                MindyMascot(
                    expression = MindyExpression.EXCITED,
                    size = 192.dp,
                    showAccentRing = true,
                    ambientFloat = true
                )
            }

            Spacer(Modifier.height(MindScrollSpacing.md))

            // Stitch Speech Bubble
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(MindScrollRadii.xl),
                color = MindScrollSurfaceElevated,
                border = BorderStroke(1.dp, MindScrollBorder)
            ) {
                val bubbleText = buildAnnotatedString {
                    append("\"Hey! I'm ")
                    withStyle(
                        SpanStyle(
                            color = MindScrollAmber,
                            fontWeight = FontWeight.Bold
                        )
                    ) {
                        append("Mindy")
                    }
                    append(". I live in your phone, track the doomscroll spirals, and roast you gently when you leave Reels.\"")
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

        // Editorial Headline & Body
        Column(verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.sm)) {
            Text(
                text = "Your brain called. It wants its attention back.",
                style = MaterialTheme.typography.displaySmall,
                color = MindScrollTextPrimary
            )
            Text(
                text = "Spot mindless scroll loops, set chill daily boundaries, and get regional-language Exit Moments instead of guilt trips.",
                style = MaterialTheme.typography.bodyLarge,
                color = MindScrollTextSecondary
            )
        }

        // Core Promises Pill Row
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs),
            verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)
        ) {
            PromisePill(label = "Mindless Scroll Score", dotColor = MindScrollAmber)
            PromisePill(label = "Telugu · Hindi · Tamil · EN", dotColor = MindScrollCoral)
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
        "Nice to meet you, ${name.trim()}! Everything stays stored only on this phone."
    } else {
        "What should I call you? Totally optional — you can skip anytime."
    }

    StepHeader("Who's scrolling?", "Saved locally for greetings only.")
    MindyMessageCard(expression = mood, message = reaction)
    OutlinedTextField(
        value = name,
        onValueChange = onNameChange,
        singleLine = true,
        label = { Text("Nickname (optional)") },
        placeholder = { Text("e.g. Alex") },
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MindScrollAmber,
            unfocusedBorderColor = MindScrollBorder,
            focusedLabelColor = MindScrollAmber,
            unfocusedLabelColor = MindScrollTextSecondary,
            focusedTextColor = MindScrollTextPrimary,
            unfocusedTextColor = MindScrollTextPrimary
        ),
        modifier = Modifier.fillMaxWidth()
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DailyHabitStep(
    selected: String,
    onSelect: (String) -> Unit
) {
    val (mood, reaction) = when (selected) {
        "Under 1 hr" -> MindyExpression.PROUD to "Light scroller already. Let's keep it intentional."
        "1–2 hrs" -> MindyExpression.HAPPY to "Pretty balanced — I'll help spot when feeds pull you in."
        "2–4 hrs" -> MindyExpression.CURIOUS to "No judgment. Let's see which sessions actually feel worth it."
        "4+ hrs" -> MindyExpression.SHOCKED to "Thumb marathon status! We'll take it one small nudge at a time."
        else -> MindyExpression.CURIOUS to "Roughly how much time goes into short-form feeds each day?"
    }

    StepHeader("Daily scrolling habits", "Your rough estimate helps calibrate initial insights.")
    MindyMessageCard(expression = mood, message = reaction)
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs),
        verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)
    ) {
        DailyHabitOptions.forEach { option ->
            MindScrollChip(
                label = option,
                selected = selected == option,
                onClick = { onSelect(option) }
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

    val mood = if (watchedEnabled.isEmpty()) MindyExpression.UNIMPRESSED else MindyExpression.EXCITED
    val message = if (watchedEnabled.isEmpty()) {
        "Pick at least one app if you want MindScroll to watch sessions later."
    } else {
        "Watching ${watchedEnabled.size} app(s). Instagram supports per-reel tracking; YouTube tracks sessions and fallback OCR."
    }

    StepHeader("Frequently used apps", "Choose which apps MindScroll observes when collection is ON.")
    MindyMessageCard(expression = mood, message = message)

    val allApps = (WatchedApps.DEFAULT_PACKAGES + customPackages).toList()
    allApps.forEach { pkg ->
        val selected = watchedEnabled.contains(pkg)
        MindScrollCard(
            elevated = selected,
            borderColor = if (selected) MindScrollAmber else MindScrollBorder,
            onClick = { onToggle(pkg) }
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = PackageLabels.label(pkg),
                        style = MaterialTheme.typography.titleSmall,
                        color = MindScrollTextPrimary
                    )
                    Text(
                        text = pkg,
                        style = MaterialTheme.typography.bodySmall,
                        color = MindScrollTextSecondary
                    )
                }
                Text(
                    text = if (selected) "Selected" else "Off",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (selected) MindScrollLime else MindScrollTextSecondary
                )
            }
        }
    }

    MindScrollCard {
        Text(
            text = "Add another Android package (optional)",
            style = MaterialTheme.typography.titleSmall,
            color = MindScrollTextPrimary
        )
        Spacer(Modifier.height(MindScrollSpacing.xs))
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
                modifier = Modifier.weight(1f)
            )
            MindScrollSecondaryButton(
                text = "Add",
                onClick = {
                    val error = onAddCustom(customInput)
                    if (error == null) {
                        customInput = ""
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InterestsStep(
    selected: Set<String>,
    onToggle: (String) -> Unit
) {
    val mood = if (selected.isEmpty()) MindyExpression.CURIOUS else MindyExpression.EXCITED
    val message = if (selected.isEmpty()) {
        "What topics usually pull you into the feed?"
    } else {
        "Got it — ${selected.size} topic(s) noted for future Exit Moments and insights."
    }

    StepHeader("Content interests", "Pick any topics that show up in your feed.")
    MindyMessageCard(expression = mood, message = message)
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs),
        verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)
    ) {
        InterestOptions.forEach { item ->
            MindScrollChip(
                label = item,
                selected = selected.contains(item),
                onClick = { onToggle(item) }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScrollTimesAndBedtimeStep(
    selectedTimes: Set<String>,
    bedtimeHour: Int,
    onToggleTime: (String) -> Unit,
    onSelectBedtime: (Int) -> Unit
) {
    val lateNight = selectedTimes.contains("Late night") || bedtimeHour in listOf(0, 1)
    val mood = if (lateNight) MindyExpression.SAD else MindyExpression.HAPPY
    val message = if (lateNight) {
        "Late-night scrolling hits sleep hard — we'll highlight bedtime overlap once data flows."
    } else {
        "Knowing your wind-down window helps spot late-night loops gently."
    }

    StepHeader("Scroll times & bedtime", "When do feeds usually tempt you, and when do you aim to sleep?")
    MindyMessageCard(expression = mood, message = message)

    Text(
        text = "Typical times",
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
                onClick = { onToggleTime(slot) }
            )
        }
    }

    Text(
        text = "Target bedtime",
        style = MaterialTheme.typography.titleSmall,
        color = MindScrollTextPrimary
    )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs),
        verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)
    ) {
        BedtimeOptions.forEach { (hour, label) ->
            MindScrollChip(
                label = label,
                selected = bedtimeHour == hour,
                accentColor = MindScrollLime,
                onClick = { onSelectBedtime(hour) }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AlternativesStep(
    selected: Set<String>,
    onToggle: (String) -> Unit
) {
    val mood = if (selected.isEmpty()) MindyExpression.CURIOUS else MindyExpression.PROUD
    val message = if (selected.isEmpty()) {
        "What's something easy you'd rather do when taking a break?"
    } else {
        "Solid picks — Exit Moments & nudges will draw from your ${selected.size} choice(s)."
    }

    StepHeader("Preferred redirections", "Pick offline resets you actually enjoy.")
    MindyMessageCard(expression = mood, message = message)
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs),
        verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)
    ) {
        AlternativeOptions.forEach { item ->
            MindScrollChip(
                label = item,
                selected = selected.contains(item),
                accentColor = MindScrollLime,
                onClick = { onToggle(item) }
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
    val (mood, preview) = when (personality) {
        "Sarcastic" -> MindyExpression.UNIMPRESSED to "\"17 reels in 4 minutes? Your thumb deserves overtime pay.\""
        "Minimal" -> MindyExpression.CURIOUS to "\"15m session complete. Ready for a pause?\""
        else -> MindyExpression.HAPPY to "\"Quick breather? You've got better things waiting.\""
    }

    StepHeader("Mindy's vibe & nudges", "Choose how reminders sound and how often they appear.")
    MindyMessageCard(
        expression = mood,
        message = preview,
        subtitle = "Tone: $personality · Frequency: $frequency"
    )

    PersonalityOptions.forEach { (option, description) ->
        val selected = personality == option
        MindScrollCard(
            elevated = selected,
            borderColor = if (selected) MindScrollAmber else MindScrollBorder,
            onClick = { onSelectPersonality(option) }
        ) {
            Text(
                text = option,
                style = MaterialTheme.typography.titleSmall,
                color = if (selected) MindScrollAmber else MindScrollTextPrimary
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MindScrollTextSecondary
            )
        }
    }

    Text(
        text = "Nudge frequency",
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
    StepHeader("Language preference", "Used for Exit Moment memes, quotes, and messages.")
    MindyMessageCard(
        expression = MindyExpression.EXCITED,
        message = "Selected: $selected. All Exit Moments run offline with bundled local content."
    )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs),
        verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)
    ) {
        LanguageOptions.forEach { lang ->
            MindScrollChip(
                label = lang,
                selected = selected == lang,
                onClick = { onSelect(lang) }
            )
        }
    }
}

@Composable
private fun PrivacyAndPermissionsStep(
    accessibilityOk: Boolean,
    usageOk: Boolean,
    notificationsOk: Boolean,
    understood: Boolean,
    onUnderstoodChange: (Boolean) -> Unit,
    onOpenAccessibility: () -> Unit,
    onOpenUsageAccess: () -> Unit,
    onOpenNotifications: () -> Unit
) {
    StepHeader(
        "Privacy & Android permissions",
        "Permissions are explained before opening Android Settings. You can also configure them later in Status."
    )

    MindScrollCard {
        Text(
            text = "Local-only guardrails",
            style = MaterialTheme.typography.titleSmall,
            color = MindScrollTextPrimary
        )
        Spacer(Modifier.height(MindScrollSpacing.xxs))
        BulletLine("No AD_ID; backups disabled. Raw tracking stays on device; network is used only for activity suggestions.")
        BulletLine("Password fields, keyboards, and MindScroll itself are skipped.")
        BulletLine("Raw tables automatically delete after 24 hours; pause anytime in Profile or Status.")
    }

    PermissionExplainCard(
        title = "Accessibility service",
        why = "Detects watched-app scrolling, engagement taps, and Instagram Reels boundaries.",
        granted = accessibilityOk,
        onOpenSettings = onOpenAccessibility
    )
    PermissionExplainCard(
        title = "Usage access",
        why = "Measures foreground session lengths and today's per-app screen totals.",
        granted = usageOk,
        onOpenSettings = onOpenUsageAccess
    )
    PermissionExplainCard(
        title = "Notifications",
        why = "Shows the required persistent status bar indicator while collection is active.",
        granted = notificationsOk,
        onOpenSettings = onOpenNotifications
    )

    MindScrollCard(
        elevated = true,
        borderColor = if (understood) MindScrollLime else MindScrollAmber
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onUnderstoodChange(!understood) },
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
                text = "I understand how MindScroll collects and stores data locally on this device.",
                style = MaterialTheme.typography.bodyMedium,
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
    bedtimeLabel: String
) {
    val greeting = if (displayName.isNotBlank()) "You're all set, $displayName!" else "You're all set!"
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.md)
    ) {
        Spacer(Modifier.height(MindScrollSpacing.sm))
        MindyMascot(
            expression = MindyExpression.PROUD,
            size = 136.dp,
            showAccentRing = true,
            ambientFloat = true
        )
        Text(
            text = greeting,
            style = MaterialTheme.typography.headlineLarge,
            color = MindScrollTextPrimary
        )
        MindScrollCard(elevated = true) {
            SummaryRow("Watched apps", "$watchedCount selected")
            SummaryRow("Mindy tone", personality)
            SummaryRow("Target bedtime", bedtimeLabel)
            SummaryRow("Collection state", "Armed (toggle in Profile/Status)")
        }
    }
}

@Composable
private fun StepHeader(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(MindScrollSpacing.xxs)) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            color = MindScrollTextPrimary
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MindScrollTextSecondary
        )
    }
}

@Composable
private fun PermissionExplainCard(
    title: String,
    why: String,
    granted: Boolean,
    onOpenSettings: () -> Unit
) {
    MindScrollCard(
        borderColor = if (granted) MindScrollLime.copy(alpha = 0.6f) else MindScrollBorder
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
                Text(
                    text = "Granted",
                    style = MaterialTheme.typography.labelMedium,
                    color = MindScrollLime
                )
            } else {
                MindScrollSecondaryButton(
                    text = "Open",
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
            style = MaterialTheme.typography.bodyMedium,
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
