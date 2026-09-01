package com.hiittimer.app.ui.nav

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.hiittimer.app.HiitTimerApplication
import com.hiittimer.app.domain.model.WorkoutConfig
import com.hiittimer.app.service.WorkoutTimerService
import com.hiittimer.app.ui.configure.ConfigureScreen
import com.hiittimer.app.ui.configure.ConfigureViewModel
import com.hiittimer.app.ui.presets.PresetsScreen
import com.hiittimer.app.ui.presets.PresetsViewModel
import com.hiittimer.app.ui.session.SessionScreen
import com.hiittimer.app.ui.session.SessionViewModel

object NavRoutes {
    const val CONFIGURE = "configure"
    const val SESSION = "session"
    const val PRESETS = "presets"
}

@Composable
fun HiitTimerNavHost(navController: NavHostController = rememberNavController()) {
    val application = LocalContext.current.applicationContext as HiitTimerApplication

    NavHost(navController = navController, startDestination = NavRoutes.CONFIGURE) {
        composable(NavRoutes.CONFIGURE) {
            val context = LocalContext.current.applicationContext
            val configureViewModel: ConfigureViewModel =
                viewModel(
                    factory = LambdaViewModelFactory { ConfigureViewModel(application.lastUsedConfigStore) },
                )
            ConfigureScreen(
                viewModel = configureViewModel,
                onStart = { config ->
                    context.startForegroundService(WorkoutTimerService.startIntent(context, config))
                    navController.navigate(NavRoutes.SESSION)
                },
                onOpenPresets = { navController.navigate(NavRoutes.PRESETS) },
            )
        }
        composable(NavRoutes.SESSION) {
            val context = LocalContext.current.applicationContext
            val viewModel: SessionViewModel =
                viewModel(
                    factory = LambdaViewModelFactory { SessionViewModel(context) },
                )
            SessionScreen(
                viewModel = viewModel,
                onWorkoutFinished = {
                    navController.popBackStack(NavRoutes.CONFIGURE, inclusive = false)
                },
            )
        }
        composable(NavRoutes.PRESETS) {
            val configureBackStackEntry =
                remember(navController) {
                    navController.getBackStackEntry(NavRoutes.CONFIGURE)
                }
            val configureViewModel: ConfigureViewModel =
                viewModel(
                    viewModelStoreOwner = configureBackStackEntry,
                    factory = LambdaViewModelFactory { ConfigureViewModel(application.lastUsedConfigStore) },
                )
            val presetsViewModel: PresetsViewModel =
                viewModel(
                    factory = LambdaViewModelFactory { PresetsViewModel(application.presetRepository) },
                )
            val uiState by configureViewModel.uiState.collectAsState()
            PresetsScreen(
                viewModel = presetsViewModel,
                currentConfig = configureViewModel.buildConfigOrNull(),
                onLoadPreset = { preset ->
                    configureViewModel.loadPreset(
                        WorkoutConfig(
                            sets = preset.sets,
                            prepSeconds = preset.prepSeconds,
                            workSeconds = preset.workSeconds,
                            restSeconds = preset.restSeconds,
                        ),
                    )
                    navController.popBackStack(NavRoutes.CONFIGURE, inclusive = false)
                },
            )
        }
    }
}
