package com.dynobyte.mindscroll.ui

import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.dynobyte.mindscroll.ui.screens.LiveFeedScreen
import com.dynobyte.mindscroll.ui.screens.LogsExportScreen
import com.dynobyte.mindscroll.ui.screens.OnboardingScreen
import com.dynobyte.mindscroll.ui.screens.ReelsScreen
import com.dynobyte.mindscroll.ui.screens.SessionsScreen
import com.dynobyte.mindscroll.ui.screens.StatusScreen
import com.dynobyte.mindscroll.ui.screens.TestMatrixScreen
import com.dynobyte.mindscroll.ui.screens.TextInspectorScreen

private data class Destination(
    val route: String,
    val label: String,
    val icon: ImageVector
)

private val destinations = listOf(
    Destination("status", "Status", Icons.Filled.Info),
    Destination("reels", "Reels", Icons.Filled.PlayArrow),
    Destination("feed", "Feed", Icons.Filled.List),
    Destination("text", "Text", Icons.Filled.Search),
    Destination("sessions", "Sessions", Icons.Filled.DateRange),
    Destination("matrix", "Matrix", Icons.Filled.CheckCircle),
    Destination("logs", "Logs", Icons.Filled.Menu)
)

@Composable
fun MindScrollRoot(viewModel: MindScrollViewModel = viewModel()) {
    val consentGiven by viewModel.consentGiven.collectAsStateWithLifecycle()
    if (!consentGiven) {
        OnboardingScreen(onAccept = viewModel::giveConsent)
        return
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: "status"

    Scaffold(
        bottomBar = {
            NavigationBar {
                destinations.forEach { destination ->
                    NavigationBarItem(
                        selected = currentRoute == destination.route,
                        onClick = {
                            navController.navigate(destination.route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = {
                            Icon(
                                imageVector = destination.icon,
                                contentDescription = destination.label
                            )
                        },
                        label = {
                            Text(
                                destination.label,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    )
                }
            }
        }
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = "status",
            modifier = Modifier
                .padding(padding)
                .consumeWindowInsets(padding)
        ) {
            composable("status") { StatusScreen(viewModel) }
            composable("reels") { ReelsScreen(viewModel) }
            composable("feed") { LiveFeedScreen(viewModel) }
            composable("text") { TextInspectorScreen(viewModel) }
            composable("sessions") { SessionsScreen(viewModel) }
            composable("matrix") { TestMatrixScreen(viewModel) }
            composable("logs") { LogsExportScreen(viewModel) }
        }
    }
}
