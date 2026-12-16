package com.dynobyte.mindscroll.ui

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.dynobyte.mindscroll.ui.designsystem.MindScrollChip
import com.dynobyte.mindscroll.ui.designsystem.MindScrollDurations
import com.dynobyte.mindscroll.ui.designsystem.MindScrollEasings
import com.dynobyte.mindscroll.ui.designsystem.MindScrollRiveArtboards
import com.dynobyte.mindscroll.ui.designsystem.MindScrollRiveAsset
import com.dynobyte.mindscroll.ui.designsystem.MindScrollRiveStage
import com.dynobyte.mindscroll.ui.designsystem.MindScrollSprings
import com.dynobyte.mindscroll.ui.designsystem.UiCheckPopFallback
import com.dynobyte.mindscroll.ui.designsystem.mindScrollPressScale
import com.dynobyte.mindscroll.ui.designsystem.rememberReducedMotion
import com.dynobyte.mindscroll.ui.screens.DevDiagnosticEntries
import com.dynobyte.mindscroll.ui.screens.GoalsScreen
import com.dynobyte.mindscroll.ui.screens.HomeScreen
import com.dynobyte.mindscroll.ui.screens.LiveFeedScreen
import com.dynobyte.mindscroll.ui.screens.LogsExportScreen
import com.dynobyte.mindscroll.ui.screens.OnboardingScreen
import com.dynobyte.mindscroll.ui.screens.PersonalBaselineDetailScreen
import com.dynobyte.mindscroll.ui.screens.PrivacyCenterScreen
import com.dynobyte.mindscroll.ui.screens.ProfileScreen
import com.dynobyte.mindscroll.ui.screens.ReelsScreen
import com.dynobyte.mindscroll.ui.screens.RewardScreen
import com.dynobyte.mindscroll.ui.screens.SessionDetailScreen
import com.dynobyte.mindscroll.ui.screens.SessionsScreen
import com.dynobyte.mindscroll.ui.screens.StatusScreen
import com.dynobyte.mindscroll.ui.screens.TestMatrixScreen
import com.dynobyte.mindscroll.ui.screens.TextInspectorScreen
import com.dynobyte.mindscroll.ui.screens.TrendsScreen
import com.dynobyte.mindscroll.ui.screens.WeeklyRecapSheet
import com.dynobyte.mindscroll.ui.theme.MindScrollAmber
import com.dynobyte.mindscroll.ui.theme.MindScrollAmberLip
import com.dynobyte.mindscroll.ui.theme.MindScrollBackground
import com.dynobyte.mindscroll.ui.theme.MindScrollBorder
import com.dynobyte.mindscroll.ui.theme.MindScrollBorderSubtle
import com.dynobyte.mindscroll.ui.theme.MindScrollLime
import com.dynobyte.mindscroll.ui.theme.MindScrollOnAmber
import com.dynobyte.mindscroll.ui.theme.MindScrollRadii
import com.dynobyte.mindscroll.ui.theme.MindScrollSpacing
import com.dynobyte.mindscroll.ui.theme.MindScrollSurface
import com.dynobyte.mindscroll.ui.theme.MindScrollSurfaceElevated
import com.dynobyte.mindscroll.ui.theme.MindScrollSurfaceElevatedLip
import com.dynobyte.mindscroll.ui.theme.MindScrollTextSecondary
import com.dynobyte.mindscroll.util.SoundCue
import com.dynobyte.mindscroll.util.SoundEffects

private data class MainDestination(
    val route: String,
    val label: String,
    val icon: ImageVector
)

private val mainDestinations = listOf(
    MainDestination("home", "Home", Icons.Filled.Home),
    MainDestination("trends", "Trends", Icons.Filled.DateRange),
    MainDestination("goals", "Goals", Icons.Filled.CheckCircle),
    MainDestination("profile", "Profile", Icons.Filled.Person)
)

@Composable
fun MindScrollRoot(
    viewModel: MindScrollViewModel = viewModel(),
    onSplashFirstFrameReady: () -> Unit = {}
) {
    var showSplash by rememberSaveable { mutableStateOf(true) }
    if (showSplash) {
        MindScrollRiveStage(
            artboardName = MindScrollRiveArtboards.SPLASH,
            modifier = Modifier
                .fillMaxSize()
                .background(MindScrollBackground),
            fallbackTimeoutMs = 2600L,
            onFirstFrameReady = onSplashFirstFrameReady,
            onFinished = { showSplash = false },
            fallbackContent = {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MindScrollBackground)
                )
            }
        )
        return
    }

    val consentGiven by viewModel.consentGiven.collectAsStateWithLifecycle()
    if (!consentGiven) {
        OnboardingScreen(
            viewModel = viewModel,
            onAccept = viewModel::giveConsent
        )
        return
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: "home"
    val isDevRoute = currentRoute.startsWith("dev/")
    val isFullFocusRoute = currentRoute.startsWith("session_detail/") || currentRoute == "baseline_detail"
    val lifecycleOwner = LocalLifecycleOwner.current
    val reducedMotion = rememberReducedMotion()
    val tabIndices = remember {
        mapOf("home" to 0, "trends" to 1, "goals" to 2, "profile" to 3)
    }

    LaunchedEffect(currentRoute) {
        viewModel.refreshConsumerSignals()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshConsumerSignals()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun navigateMainTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun openDevRoute(route: String) {
        if (isDevRoute) {
            navController.navigate(route) {
                popUpTo(currentRoute) { inclusive = true }
                launchSingleTop = true
            }
        } else {
            navController.navigate(route) {
                launchSingleTop = true
            }
        }
    }

    fun returnToProfile() {
        val popped = navController.popBackStack("profile", inclusive = false)
        if (!popped) {
            navigateMainTab("profile")
        }
    }

    val activeReward by viewModel.activeReward.collectAsStateWithLifecycle()
    val weeklyRecap by viewModel.weeklyRecap.collectAsStateWithLifecycle()
    val preferredLanguage by viewModel.preferredLanguage.collectAsStateWithLifecycle()
    val reminderPersonality by viewModel.reminderPersonality.collectAsStateWithLifecycle()
    val sparkStreak by viewModel.sparkStreakSummary.collectAsStateWithLifecycle()

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = MindScrollBackground,
            bottomBar = {
                when {
                    isDevRoute -> {
                        DevDiagnosticsBar(
                            currentRoute = currentRoute,
                            onBackToProfile = ::returnToProfile,
                            onSelectDevRoute = ::openDevRoute
                        )
                    }
                    isFullFocusRoute -> Unit
                    else -> {
                        MainNavigationBar(
                            currentRoute = currentRoute,
                            todayGoalMet = sparkStreak.todayMet,
                            onSelectRoute = ::navigateMainTab
                        )
                    }
                }
            }
        ) { padding ->
        NavHost(
            navController = navController,
            startDestination = "home",
            modifier = Modifier
                .padding(padding)
                .consumeWindowInsets(padding),
            enterTransition = {
                if (reducedMotion) {
                    EnterTransition.None
                } else {
                    val fromIdx = tabIndices[initialState.destination.route]
                    val toIdx = tabIndices[targetState.destination.route]
                    if (fromIdx != null && toIdx != null && fromIdx != toIdx) {
                        val dir = if (toIdx > fromIdx) 1 else -1
                        slideInHorizontally(
                            animationSpec = tween(220, easing = MindScrollEasings.SurfaceEnter),
                            initialOffsetX = { (it * 0.18f * dir).toInt() }
                        ) + fadeIn(tween(180))
                    } else {
                        slideInHorizontally(
                            animationSpec = tween(260, easing = MindScrollEasings.SurfaceEnter),
                            initialOffsetX = { (it * 0.25f).toInt() }
                        ) + fadeIn(tween(200))
                    }
                }
            },
            exitTransition = {
                if (reducedMotion) {
                    ExitTransition.None
                } else {
                    val fromIdx = tabIndices[initialState.destination.route]
                    val toIdx = tabIndices[targetState.destination.route]
                    if (fromIdx != null && toIdx != null && fromIdx != toIdx) {
                        val dir = if (toIdx > fromIdx) -1 else 1
                        slideOutHorizontally(
                            animationSpec = tween(200, easing = MindScrollEasings.SurfaceEnter),
                            targetOffsetX = { (it * 0.14f * dir).toInt() }
                        ) + fadeOut(tween(150))
                    } else {
                        fadeOut(tween(160))
                    }
                }
            },
            popEnterTransition = {
                if (reducedMotion) {
                    EnterTransition.None
                } else {
                    slideInHorizontally(
                        animationSpec = tween(240, easing = MindScrollEasings.SurfaceEnter),
                        initialOffsetX = { -(it * 0.16f).toInt() }
                    ) + fadeIn(tween(180))
                }
            },
            popExitTransition = {
                if (reducedMotion) {
                    ExitTransition.None
                } else {
                    slideOutHorizontally(
                        animationSpec = tween(220, easing = MindScrollEasings.SurfaceEnter),
                        targetOffsetX = { (it * 0.25f).toInt() }
                    ) + fadeOut(tween(160))
                }
            }
        ) {
            composable("home") {
                HomeScreen(
                    viewModel = viewModel,
                    onOpenStatusDiagnostics = { openDevRoute("dev/status") },
                    onOpenTrends = { navigateMainTab("trends") }
                )
            }
            composable("trends") {
                TrendsScreen(
                    viewModel = viewModel,
                    onOpenSessionDetail = { sessionId ->
                        navController.navigate("session_detail/$sessionId") {
                            launchSingleTop = true
                        }
                    }
                )
            }
            composable(
                route = "session_detail/{sessionId}",
                arguments = listOf(navArgument("sessionId") { type = NavType.LongType })
            ) { entry ->
                val sessionId = entry.arguments?.getLong("sessionId") ?: -1L
                SessionDetailScreen(
                    sessionId = sessionId,
                    viewModel = viewModel,
                    onBack = {
                        if (navController.currentBackStackEntry?.destination?.route?.startsWith("session_detail/") == true) {
                            navController.popBackStack()
                        }
                    }
                )
            }
            composable("goals") {
                GoalsScreen(
                    viewModel = viewModel,
                    onOpenBaselineDetail = {
                        navController.navigate("baseline_detail") {
                            launchSingleTop = true
                        }
                    }
                )
            }
            composable("baseline_detail") {
                PersonalBaselineDetailScreen(
                    viewModel = viewModel,
                    onBack = {
                        if (navController.currentBackStackEntry?.destination?.route == "baseline_detail") {
                            navController.popBackStack()
                        }
                    }
                )
            }
            composable("profile") {
                ProfileScreen(
                    viewModel = viewModel,
                    onOpenGoals = { navigateMainTab("goals") },
                    onOpenPrivacyCenter = {
                        navController.navigate("privacy_center") {
                            launchSingleTop = true
                        }
                    },
                    onOpenDevRoute = ::openDevRoute
                )
            }
            composable("privacy_center") {
                PrivacyCenterScreen(
                    viewModel = viewModel,
                    onBack = {
                        if (navController.currentBackStackEntry?.destination?.route == "privacy_center") {
                            navController.popBackStack()
                        }
                    }
                )
            }

            // Existing prototype diagnostic screens preserved intact under dev/*
            composable("dev/status") { StatusScreen(viewModel) }
            composable("dev/reels") { ReelsScreen(viewModel) }
            composable("dev/feed") { LiveFeedScreen(viewModel) }
            composable("dev/text") { TextInspectorScreen(viewModel) }
            composable("dev/sessions") { SessionsScreen(viewModel) }
            composable("dev/matrix") { TestMatrixScreen(viewModel) }
            composable("dev/logs") { LogsExportScreen(viewModel) }
        }
    }

        activeReward?.let { rewardEntry ->
            RewardScreen(
                reward = rewardEntry,
                language = preferredLanguage,
                tone = reminderPersonality,
                onDismiss = viewModel::dismissActiveReward
            )
        } ?: weeklyRecap?.let { recapData ->
            WeeklyRecapSheet(
                recap = recapData,
                nightcapUnlocked = sparkStreak.clearEveningsCount >= 7,
                personality = reminderPersonality,
                language = preferredLanguage,
                onDismiss = viewModel::dismissWeeklyRecap
            )
        }
    }
}

@Composable
private fun MainNavigationBar(
    currentRoute: String,
    todayGoalMet: Boolean,
    onSelectRoute: (String) -> Unit
) {
    val reducedMotion = rememberReducedMotion()
    val pillShape = RoundedCornerShape(MindScrollRadii.pill)
    val selectedIndex = mainDestinations.indexOfFirst { destination ->
        currentRoute == destination.route ||
            (destination.route == "profile" && currentRoute == "privacy_center")
    }.coerceAtLeast(0)

    val stretchProgress = remember { Animatable(0f) }
    var previousIndex by remember { mutableStateOf(selectedIndex) }
    LaunchedEffect(selectedIndex, reducedMotion) {
        if (selectedIndex != previousIndex && !reducedMotion) {
            previousIndex = selectedIndex
            stretchProgress.snapTo(1f)
            stretchProgress.animateTo(0f, spring(dampingRatio = 0.65f, stiffness = 360f))
        } else {
            previousIndex = selectedIndex
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = MindScrollSpacing.lg, vertical = MindScrollSpacing.md),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 396.dp),
            shape = pillShape,
            color = MindScrollSurfaceElevatedLip,
            border = BorderStroke(1.dp, MindScrollBorder)
        ) {
            Box(modifier = Modifier.padding(bottom = 3.dp)) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = pillShape,
                    color = MindScrollSurfaceElevated
                ) {
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(MindScrollSpacing.xxs)
                            .height(50.dp)
                    ) {
                        val slotWidth = maxWidth / mainDestinations.size
                        val indicatorOffset by animateDpAsState(
                            targetValue = slotWidth * selectedIndex,
                            animationSpec = if (reducedMotion) {
                                tween(0)
                            } else {
                                spring(
                                    dampingRatio = 0.78f,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                            },
                            label = "dockPillSlide"
                        )

                        // Sliding Amber 3D active pill indicator with horizontal stretch during motion
                        val extraStretch = (12f * stretchProgress.value).dp
                        val indicatorWidth = slotWidth + extraStretch
                        val centeredOffset = (indicatorOffset - extraStretch / 2)
                            .coerceIn(0.dp, (maxWidth - indicatorWidth).coerceAtLeast(0.dp))
                        Box(
                            modifier = Modifier
                                .offset(x = centeredOffset)
                                .width(indicatorWidth)
                                .fillMaxHeight()
                                .clip(pillShape)
                                .background(MindScrollAmberLip)
                                .padding(bottom = 2.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(pillShape)
                                    .background(MindScrollAmber)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxSize(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            mainDestinations.forEachIndexed { index, destination ->
                                val selected = index == selectedIndex
                                val interactionSource = remember { MutableInteractionSource() }
                                val contentColor by animateColorAsState(
                                    targetValue = if (selected) MindScrollOnAmber else MindScrollTextSecondary,
                                    animationSpec = tween(
                                        durationMillis = if (reducedMotion) 0 else MindScrollDurations.FAST_MS
                                    ),
                                    label = "dockContentColor"
                                )
                                val iconScale by animateFloatAsState(
                                    targetValue = if (selected && !reducedMotion) 1.14f else 1f,
                                    animationSpec = if (reducedMotion) tween(0) else MindScrollSprings.MascotBounce,
                                    label = "dockIconPop"
                                )

                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .heightIn(min = 48.dp)
                                        .mindScrollPressScale(interactionSource, reducedMotion = reducedMotion)
                                        .clip(pillShape)
                                        .clickable(
                                            interactionSource = interactionSource,
                                            indication = null,
                                            role = Role.Tab,
                                            onClick = {
                                                if (!selected) SoundEffects.play(SoundCue.TAB_SELECT)
                                                onSelectRoute(destination.route)
                                            }
                                        )
                                        .padding(horizontal = MindScrollSpacing.xs),
                                    horizontalArrangement = Arrangement.spacedBy(
                                        MindScrollSpacing.xxs,
                                        Alignment.CenterHorizontally
                                    ),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (destination.route == "goals" && todayGoalMet) {
                                        MindScrollRiveAsset(
                                            rawResName = "mindy_ui",
                                            artboardName = MindScrollRiveArtboards.UI_CHECK_POP,
                                            viewModelName = "UiIconsVM",
                                            playing = !reducedMotion,
                                            replayKey = 1,
                                            modifier = Modifier
                                                .size(20.dp)
                                                .graphicsLayer {
                                                    scaleX = iconScale
                                                    scaleY = iconScale
                                                },
                                            bindContent = { vmi ->
                                                LaunchedEffect(vmi, todayGoalMet, reducedMotion) {
                                                    vmi.setBoolean("checked", true)
                                                    vmi.setBoolean("reducedMotion", reducedMotion)
                                                    vmi.fireTrigger("check")
                                                }
                                            },
                                            fallbackContent = {
                                                UiCheckPopFallback(checked = true, size = 18.dp)
                                            }
                                        )
                                    } else {
                                        Icon(
                                            imageVector = destination.icon,
                                            contentDescription = destination.label,
                                            tint = contentColor,
                                            modifier = Modifier
                                                .size(18.dp)
                                                .graphicsLayer {
                                                    scaleX = iconScale
                                                    scaleY = iconScale
                                                }
                                        )
                                    }
                                    Text(
                                        text = destination.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                        color = contentColor,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DevDiagnosticsBar(
    currentRoute: String,
    onBackToProfile: () -> Unit,
    onSelectDevRoute: (String) -> Unit
) {
    Surface(color = MindScrollSurface) {
        Column(modifier = Modifier.navigationBarsPadding()) {
            HorizontalDivider(color = MindScrollBorderSubtle, thickness = 1.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = MindScrollSpacing.sm, vertical = MindScrollSpacing.xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xs)
            ) {
                MindScrollChip(
                    label = "← Profile",
                    selected = false,
                    accentColor = MindScrollLime,
                    soundCue = SoundCue.BACK,
                    onClick = onBackToProfile
                )
                DevDiagnosticEntries.forEach { entry ->
                    MindScrollChip(
                        label = entry.title,
                        selected = currentRoute == entry.route,
                        accentColor = MindScrollAmber,
                        onClick = { onSelectDevRoute(entry.route) }
                    )
                }
            }
        }
    }
}
