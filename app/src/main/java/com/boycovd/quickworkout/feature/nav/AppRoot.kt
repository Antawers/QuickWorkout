package com.boycovd.quickworkout.feature.nav

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.boycovd.quickworkout.core.model.AppSettings
import com.boycovd.quickworkout.core.model.DisplayMode
import com.boycovd.quickworkout.di.AppContainer
import com.boycovd.quickworkout.di.AppViewModelFactory
import com.boycovd.quickworkout.feature.dashboard.DashboardScreen
import com.boycovd.quickworkout.feature.dashboard.DashboardViewModel
import com.boycovd.quickworkout.feature.settings.SettingsScreen
import com.boycovd.quickworkout.feature.settings.SettingsViewModel
import com.boycovd.quickworkout.feature.stats.StatsScreen
import com.boycovd.quickworkout.feature.stats.StatsViewModel
import com.boycovd.quickworkout.feature.voice.VoicePermissions
import com.boycovd.quickworkout.feature.weight.WeightScreen
import com.boycovd.quickworkout.feature.weight.WeightViewModel
import com.boycovd.quickworkout.feature.workout.WorkoutScreen
import com.boycovd.quickworkout.feature.workout.WorkoutViewModel
import com.boycovd.quickworkout.ui.components.AppSnackbarHost
import com.boycovd.quickworkout.ui.theme.QuickWorkoutTheme
import com.boycovd.quickworkout.ui.util.AndroidHaptics
import com.boycovd.quickworkout.ui.util.LocalHaptics
import com.boycovd.quickworkout.ui.util.LocalInfoMessagesEnabled
import com.boycovd.quickworkout.ui.util.showBriefSnackbar
import kotlinx.coroutines.flow.first

private object Routes {
    const val DASHBOARD = "dashboard"
    const val WORKOUT = "workout"
    const val STATS = "stats"
    const val WEIGHT = "weight"
    const val SETTINGS = "settings"
}

@Composable
fun AppRoot(container: AppContainer) {
    val settings by container.settingsRepository.observe()
        .collectAsStateWithLifecycle(initialValue = AppSettings())
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var voiceBurst by remember { mutableLongStateOf(0L) }
    var settingsResetSignal by remember { mutableIntStateOf(0) }
    val haptics = remember(context, settings.hapticsEnabled) {
        AndroidHaptics(context, settings.hapticsEnabled)
    }
    val currentHaptics by rememberUpdatedState(haptics)

    LaunchedEffect(Unit) {
        container.voiceCoordinator.events.collect { feedback ->
            val current = container.settingsRepository.observe().first()
            if (!feedback.isError) {
                currentHaptics.tap()
                if (current.animationsEnabled) voiceBurst++
            }
            val action = if (feedback.canUndo) "Отменить" else null
            val result = snackbarHostState.showBriefSnackbar(
                message = feedback.message,
                actionLabel = action,
                infoMessagesEnabled = current.infoMessagesEnabled,
                informational = !feedback.isError && action == null,
            )
            if (result == SnackbarResult.ActionPerformed) {
                container.undoManager.undo()
                snackbarHostState.showBriefSnackbar(
                    message = "Отменено",
                    infoMessagesEnabled = current.infoMessagesEnabled,
                )
            }
        }
    }

    CompositionLocalProvider(
        LocalHaptics provides haptics,
        LocalInfoMessagesEnabled provides settings.infoMessagesEnabled,
    ) {
    QuickWorkoutTheme(
        darkTheme = settings.darkTheme,
        glassDesign = settings.glassDesign,
    ) {
        val navController = rememberNavController()
        val factory = androidx.compose.runtime.remember { AppViewModelFactory(container) }
        val workoutViewModel: WorkoutViewModel = viewModel(factory = factory)
        val backStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = backStackEntry?.destination?.route

        // Pause global voice service when workout route is active, resume when leaving.
        LaunchedEffect(currentRoute) {
            if (currentRoute == Routes.WORKOUT) {
                // Stop the global VoiceListenerService while workout is active
                // to avoid microphone conflict with the workout hands-free listener.
                VoicePermissions.stop(context)
            } else if (settings.handsFreeVoice && VoicePermissions.microphoneGranted(context) && VoicePermissions.recognizerAvailable(context)) {
                // Resume: if handsFreeVoice is enabled and permissions granted, restart service
                VoicePermissions.start(context)
            }
        }

        fun navigateTopLevel(route: String) {
            navController.navigate(route) {
                popUpTo(Routes.DASHBOARD) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }

        fun openFocus() {
            navController.navigate(Routes.DASHBOARD) {
                popUpTo(Routes.DASHBOARD) { inclusive = true }
                launchSingleTop = true
            }
        }

        LaunchedEffect(settings.effectiveFlags.showWeightTab, settings.workoutModeEnabled, currentRoute) {
            if (!settings.effectiveFlags.showWeightTab && currentRoute == Routes.WEIGHT) {
                navigateTopLevel(Routes.DASHBOARD)
            }
            if (!settings.workoutModeEnabled && currentRoute == Routes.WORKOUT) {
                navigateTopLevel(Routes.DASHBOARD)
            }
        }

        Scaffold(
            snackbarHost = { AppSnackbarHost(snackbarHostState) },
            bottomBar = {
                if (settings.displayMode != DisplayMode.FOCUS) {
                    NavigationBar {
                        NavigationBarItem(
                            selected = currentRoute == Routes.DASHBOARD,
                            onClick = {
                                haptics.tap()
                                navigateTopLevel(Routes.DASHBOARD)
                            },
                            icon = { Icon(Icons.Filled.Home, contentDescription = "Сегодня") },
                            label = { Text("Сегодня") },
                        )
                        if (settings.workoutModeEnabled) {
                            NavigationBarItem(
                                selected = currentRoute == Routes.WORKOUT,
                                onClick = {
                                    haptics.tap()
                                    navigateTopLevel(Routes.WORKOUT)
                                },
                                icon = { Icon(Icons.Filled.PlayArrow, contentDescription = "Тренировка") },
                                label = { Text("Тренировка") },
                            )
                        }
                        if (settings.effectiveFlags.showStatsTab) {
                            NavigationBarItem(
                                selected = currentRoute == Routes.STATS,
                                onClick = {
                                    haptics.tap()
                                    navigateTopLevel(Routes.STATS)
                                },
                                icon = { Icon(Icons.Filled.DateRange, contentDescription = "Статистика") },
                                label = { Text("Статистика") },
                            )
                        }
                        if (settings.effectiveFlags.showWeightTab) {
                            NavigationBarItem(
                                selected = currentRoute == Routes.WEIGHT,
                                onClick = {
                                    haptics.tap()
                                    navigateTopLevel(Routes.WEIGHT)
                                },
                                icon = { Icon(Icons.Filled.Favorite, contentDescription = "Вес") },
                                label = { Text("Вес") },
                            )
                        }
                        NavigationBarItem(
                            selected = currentRoute == Routes.SETTINGS,
                            onClick = {
                                haptics.tap()
                                settingsResetSignal++
                                navigateTopLevel(Routes.SETTINGS)
                            },
                            icon = { Icon(Icons.Filled.Settings, contentDescription = "Настройки") },
                            label = { Text("Настройки") },
                        )
                    }
                }
            },
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding)) {
                NavHost(navController, startDestination = Routes.DASHBOARD) {
                    composable(Routes.DASHBOARD) {
                        val vm: DashboardViewModel = viewModel(factory = factory)
                        DashboardScreen(
                            vm,
                            onOpenSettings = { navigateTopLevel(Routes.SETTINGS) },
                            snackbarHostState = snackbarHostState,
                            externalBurst = voiceBurst,
                        )
                    }
                    composable(Routes.WORKOUT) {
                        WorkoutScreen(
                            viewModel = workoutViewModel,
                            onOpenSettings = {
                                settingsResetSignal++
                                navigateTopLevel(Routes.SETTINGS)
                            },
                        )
                    }
                    composable(Routes.STATS) {
                        val vm: StatsViewModel = viewModel(factory = factory)
                        StatsScreen(vm)
                    }
                    composable(Routes.WEIGHT) {
                        val vm: WeightViewModel = viewModel(factory = factory)
                        WeightScreen(vm)
                    }
                    composable(Routes.SETTINGS) {
                        val vm: SettingsViewModel = viewModel(factory = factory)
                        SettingsScreen(
                            vm,
                            onOpenFocus = { openFocus() },
                            resetSignal = settingsResetSignal,
                        )
                    }
                }
            }
        }
    }
    }
}
