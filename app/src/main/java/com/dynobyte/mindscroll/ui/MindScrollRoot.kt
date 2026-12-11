package com.dynobyte.mindscroll.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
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
import com.dynobyte.mindscroll.ui.designsystem.mindScrollPressScale
import com.dynobyte.mindscroll.ui.designsystem.rememberReducedMotion
import com.dynobyte.mindscroll.ui.screens.DevDiagnosticEntries
import com.dynobyte.mindscroll.ui.screens.ExitMomentsScreen
import com.dynobyte.mindscroll.ui.screens.GoalsScreen
import com.dynobyte.mindscroll.ui.screens.HomeScreen
import com.dynobyte.mindscroll.ui.screens.InterventionsScreen
import com.dynobyte.mindscroll.ui.screens.LiveFeedScreen
import com.dynobyte.mindscroll.ui.screens.LogsExportScreen
import com.dynobyte.mindscroll.ui.screens.OnboardingScreen
import com.dynobyte.mindscroll.ui.screens.PrivacyCenterScreen
import com.dynobyte.mindscroll.ui.screens.ProfileScreen
import com.dynobyte.mindscroll.ui.screens.ReelsScreen
import com.dynobyte.mindscroll.ui.screens.SessionDetailScreen
import com.dynobyte.mindscroll.ui.screens.SessionsScreen
import com.dynobyte.mindscroll.ui.screens.StatusScreen
import com.dynobyte.mindscroll.ui.screens.TestMatrixScreen
import com.dynobyte.mindscroll.ui.screens.TextInspectorScreen
import com.dynobyte.mindscroll.ui.screens.TrendsScreen
import com.dynobyte.mindscroll.ui.theme.MindScrollAmber
import com.dynobyte.mindscroll.ui.theme.MindScrollBackground
import com.dynobyte.mindscroll.ui.theme.MindScrollBorder
import com.dynobyte.mindscroll.ui.theme.MindScrollBorderSubtle
import com.dynobyte.mindscroll.ui.theme.MindScrollLime
import com.dynobyte.mindscroll.ui.theme.MindScrollOnAmber
import com.dynobyte.mindscroll.ui.theme.MindScrollRadii
import com.dynobyte.mindscroll.ui.theme.MindScrollSpacing
import com.dynobyte.mindscroll.ui.theme.MindScrollSurface
import com.dynobyte.mindscroll.ui.theme.MindScrollSurfaceElevated
import com.dynobyte.mindscroll.ui.theme.MindScrollTextSecondary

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
    requestedRoute: String? = null,
    onRequestedRouteHandled: () -> Unit = {}
) {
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
    val isFullFocusRoute = currentRoute.startsWith("session_detail/") ||
        currentRoute == "exit_moments" ||
        currentRoute == "interventions"
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(consentGiven, requestedRoute) {
        if (consentGiven && requestedRoute != null) {
            navController.navigate(requestedRoute) {
                launchSingleTop = true
            }
            onRequestedRouteHandled()
        }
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
                .consumeWindowInsets(padding)
        ) {
            composable("home") {
                HomeScreen(
                    viewModel = viewModel,
                    onOpenStatusDiagnostics = { openDevRoute("dev/status") },
                    onOpenTrends = { navigateMainTab("trends") },
                    onOpenGoals = { navigateMainTab("goals") },
                    onOpenExitMoments = {
                        navController.navigate("exit_moments") {
                            launchSingleTop = true
                        }
                    },
                    onOpenInterventions = {
                        navController.navigate("interventions") {
                            launchSingleTop = true
                        }
                    }
                )
            }
            composable("exit_moments") {
                ExitMomentsScreen(
                    viewModel = viewModel,
                    onBack = {
                        if (navController.currentBackStackEntry?.destination?.route == "exit_moments") {
                            navController.popBackStack()
                        }
                    }
                )
            }
            composable("interventions") {
                InterventionsScreen(
                    viewModel = viewModel,
                    onBack = {
                        if (navController.currentBackStackEntry?.destination?.route == "interventions") {
                            navController.popBackStack()
                        }
                    },
                    onOpenExitMoments = {
                        navController.navigate("exit_moments") {
                            launchSingleTop = true
                        }
                    }
                )
            }
            composable("trends") {
                TrendsScreen(
                    viewModel = viewModel,
                    onOpenSessionDetail = { sessionId ->
                        navController.navigate("session_detail/$sessionId") {
                            launchSingleTop = true
                        }
                    },
                    onOpenLogsExportDiagnostics = { openDevRoute("dev/logs") }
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
                GoalsScreen(viewModel = viewModel)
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
}

@Composable
private fun MainNavigationBar(
    currentRoute: String,
    onSelectRoute: (String) -> Unit
) {
    val reducedMotion = rememberReducedMotion()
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
                .widthIn(max = 384.dp),
            shape = RoundedCornerShape(MindScrollRadii.pill),
            color = MindScrollSurfaceElevated,
            border = BorderStroke(1.dp, MindScrollBorder)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(MindScrollSpacing.xxs),
                horizontalArrangement = Arrangement.spacedBy(MindScrollSpacing.xxs),
                verticalAlignment = Alignment.CenterVertically
            ) {
                mainDestinations.forEach { destination ->
                    val selected = currentRoute == destination.route ||
                        (destination.route == "profile" && currentRoute == "privacy_center")
                    val interactionSource = remember { MutableInteractionSource() }
                    val containerColor = if (selected) MindScrollAmber else Color.Transparent
                    val contentColor = if (selected) MindScrollOnAmber else MindScrollTextSecondary
                    val pillShape = RoundedCornerShape(MindScrollRadii.pill)

                    Row(
                        modifier = Modifier
                            .weight(if (selected) 1.15f else 0.95f)
                            .heightIn(min = 48.dp)
                            .mindScrollPressScale(interactionSource, reducedMotion = reducedMotion)
                            .clip(pillShape)
                            .background(containerColor)
                            .clickable(
                                interactionSource = interactionSource,
                                indication = null,
                                role = Role.Tab,
                                onClick = { onSelectRoute(destination.route) }
                            )
                            .padding(
                                horizontal = MindScrollSpacing.sm,
                                vertical = MindScrollSpacing.sm
                            ),
                        horizontalArrangement = Arrangement.spacedBy(
                            MindScrollSpacing.xxs,
                            Alignment.CenterHorizontally
                        ),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = destination.icon,
                            contentDescription = destination.label,
                            tint = contentColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = destination.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                            color = contentColor,
                            maxLines = 1,
                            softWrap = false
                        )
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
