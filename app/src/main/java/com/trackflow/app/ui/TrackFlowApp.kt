package com.trackflow.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.trackflow.app.core.AppTheme
import com.trackflow.app.di.AppContainer
import com.trackflow.app.ui.screens.DashboardScreen
import com.trackflow.app.ui.screens.GitHubScreen
import com.trackflow.app.ui.screens.GitHubTokenGuideScreen
import com.trackflow.app.ui.screens.HistoryScreen
import com.trackflow.app.ui.screens.OnboardingScreen
import com.trackflow.app.ui.screens.ProviderSelectionScreen
import com.trackflow.app.ui.screens.SettingsScreen
import com.trackflow.app.ui.screens.SplashScreen
import com.trackflow.app.ui.theme.Ink
import com.trackflow.app.ui.theme.SurfaceDark
import com.trackflow.app.ui.theme.TextTertiary
import com.trackflow.app.ui.theme.TrackFlowTheme
import com.trackflow.app.ui.theme.Violet
import com.trackflow.app.ui.viewmodel.TrackFlowViewModelFactory
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope

private data class Destination(
    val route: String,
    val label: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
)

private val bottomDestinations = listOf(
    Destination(Routes.HOME, "Home", Icons.Rounded.Home),
    Destination(Routes.HISTORY, "History", Icons.Rounded.History),
    Destination(Routes.INTEGRATIONS, "Integrations", Icons.Rounded.Hub),
    Destination(Routes.SETTINGS, "Settings", Icons.Rounded.Settings),
)

@Composable
fun TrackFlowRoot(container: AppContainer) {
    val settings by container.settings.settingsFlow.collectAsStateWithLifecycle(initialValue = null)
    val theme = settings?.theme ?: AppTheme.DARK

    TrackFlowTheme(theme) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Ink),
        ) {
            val loaded = settings
            if (loaded == null) {
                SplashScreen()
            } else {
                val navController = rememberNavController()
                val factory = remember(container) { TrackFlowViewModelFactory(container) }
                val scope = rememberCoroutineScope()
                val backStackEntry by navController.currentBackStackEntryAsState()
                val currentRoute = backStackEntry?.destination?.route
                val showBottomBar = currentRoute in bottomDestinations.map { it.route }

                Scaffold(
                    containerColor = Color.Transparent,
                    bottomBar = {
                        if (showBottomBar) {
                            NavigationBar(
                                containerColor = SurfaceDark,
                                tonalElevation = 0.dp,
                            ) {
                                bottomDestinations.forEach { destination ->
                                    val selected = currentRoute == destination.route
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = {
                                            if (!selected) {
                                                navController.navigate(destination.route) {
                                                    popUpTo(navController.graph.findStartDestination().id) {
                                                        saveState = true
                                                    }
                                                    launchSingleTop = true
                                                    restoreState = true
                                                }
                                            }
                                        },
                                        icon = {
                                            Icon(
                                                destination.icon,
                                                contentDescription = destination.label,
                                                modifier = Modifier.size(22.dp),
                                            )
                                        },
                                        label = { Text(destination.label) },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = Violet,
                                            selectedTextColor = Violet,
                                            indicatorColor = Violet.copy(alpha = 0.16f),
                                            unselectedIconColor = TextTertiary,
                                            unselectedTextColor = TextTertiary,
                                        ),
                                    )
                                }
                            }
                        }
                    },
                ) { innerPadding ->
                    NavHost(
                        navController = navController,
                        startDestination = if (loaded.onboardingCompleted) Routes.HOME else Routes.ONBOARDING,
                        modifier = Modifier.padding(innerPadding),
                    ) {
                        composable(Routes.ONBOARDING) {
                            OnboardingScreen(
                                onFinished = {
                                    scope.launch {
                                        container.settings.setOnboardingCompleted(true)
                                        navController.navigate(Routes.HOME) {
                                            popUpTo(Routes.ONBOARDING) { inclusive = true }
                                        }
                                    }
                                },
                            )
                        }
                        composable(Routes.HOME) {
                            DashboardScreen(
                                container = container,
                                factory = factory,
                                onOpenProviders = { navController.navigate(Routes.PROVIDERS) },
                                onOpenIntegrations = { navController.navigate(Routes.INTEGRATIONS) },
                                onOpenHistory = { navController.navigate(Routes.HISTORY) },
                                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                            )
                        }
                        composable(Routes.HISTORY) {
                            HistoryScreen(container = container, factory = factory)
                        }
                        composable(Routes.INTEGRATIONS) {
                            GitHubScreen(
                                container = container,
                                factory = factory,
                                onOpenTokenGuide = { navController.navigate(Routes.TOKEN_GUIDE) },
                                onBack = null,
                            )
                        }
                        composable(Routes.SETTINGS) {
                            SettingsScreen(
                                container = container,
                                factory = factory,
                                onOpenProviders = { navController.navigate(Routes.PROVIDERS) },
                                onOpenIntegrations = { navController.navigate(Routes.INTEGRATIONS) },
                            )
                        }
                        composable(Routes.PROVIDERS) {
                            ProviderSelectionScreen(
                                container = container,
                                factory = factory,
                                onBack = { navController.popBackStack() },
                                onDone = {
                                    navController.navigate(Routes.HOME) {
                                        popUpTo(Routes.HOME) { inclusive = true }
                                    }
                                },
                            )
                        }
                        composable(Routes.TOKEN_GUIDE) {
                            GitHubTokenGuideScreen(onBack = { navController.popBackStack() })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LoadingIndicator() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = Violet, strokeWidth = 3.dp)
    }
}
