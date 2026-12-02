package com.example.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.core.adaptive.AdaptiveLayoutSpec
import com.example.core.adaptive.LocalAdaptiveLayout
import com.example.core.i18n.LocalStrings
import com.example.core.i18n.stringsFor
import com.example.data.preferences.UserPreferences
import com.example.ui.screens.CalibrationScreen
import com.example.ui.screens.EditorScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.PrompterKeyEvent
import com.example.ui.screens.PrompterScreen
import com.example.ui.screens.ReportScreen
import com.example.ui.screens.SessionsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SpeechTrainerScreen
import com.example.ui.theme.StudioPromptTheme
import com.example.ui.viewmodel.CalibrationViewModel
import com.example.ui.viewmodel.EditorViewModel
import com.example.ui.viewmodel.LibraryViewModel
import com.example.ui.viewmodel.PrompterViewModel
import com.example.ui.viewmodel.ReportViewModel
import com.example.ui.viewmodel.SpeechTrainerViewModel
import kotlinx.coroutines.flow.SharedFlow

object Routes {
    const val LIBRARY = "library"
    const val TRAINER = "trainer"
    const val SESSIONS = "sessions"
    const val CALIBRATION = "calibration"
    const val SETTINGS = "settings"
    const val EDITOR = "editor/{scriptId}"
    const val PROMPTER = "prompter/{scriptId}?section={section}"
    const val REPORT = "report/{sessionId}"

    fun editor(scriptId: Long) = "editor/$scriptId"
    fun prompter(scriptId: Long, sectionIndex: Int? = null) =
        "prompter/$scriptId?section=${sectionIndex ?: -1}"
    fun report(sessionId: Long) = "report/$sessionId"
}

private data class TopNavItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

@Composable
fun StudioPromptApp(
    container: AppContainer,
    keyEvents: SharedFlow<PrompterKeyEvent>,
    onPrompterActiveChanged: (Boolean) -> Unit
) {
    val prefs by container.preferencesRepository.preferencesFlow.collectAsStateWithLifecycle(
        initialValue = UserPreferences()
    )
    val strings = stringsFor(prefs.language)
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val isPrompterRoute = currentRoute?.startsWith("prompter/") == true
    LaunchedEffect(isPrompterRoute) {
        onPrompterActiveChanged(isPrompterRoute)
    }

    val topLevelRoutes = setOf(Routes.LIBRARY, Routes.TRAINER, Routes.SESSIONS, Routes.CALIBRATION, Routes.SETTINGS)
    val showTopLevelNav = currentRoute in topLevelRoutes

    val navItems = listOf(
        TopNavItem(Routes.LIBRARY, strings.navLibrary, Icons.Filled.Description, Icons.Outlined.Description, "nav_library"),
        TopNavItem(Routes.TRAINER, strings.navTrainer, Icons.Filled.RecordVoiceOver, Icons.Outlined.RecordVoiceOver, "nav_trainer"),
        TopNavItem(Routes.SESSIONS, strings.navSessions, Icons.Filled.Assessment, Icons.Outlined.Assessment, "nav_sessions"),
        TopNavItem(Routes.CALIBRATION, strings.navCalibration, Icons.Filled.GraphicEq, Icons.Outlined.GraphicEq, "nav_calibration"),
        TopNavItem(Routes.SETTINGS, strings.navSettings, Icons.Filled.Settings, Icons.Outlined.Settings, "nav_settings")
    )

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    StudioPromptTheme(themeMode = prefs.editorTheme) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val adaptiveSpec = AdaptiveLayoutSpec.fromDimensions(maxWidth, maxHeight)

            CompositionLocalProvider(
                LocalStrings provides strings,
                LocalAdaptiveLayout provides adaptiveSpec
            ) {
                val showBottomBar = showTopLevelNav && !adaptiveSpec.useNavigationRail
                val showNavRail = showTopLevelNav && adaptiveSpec.useNavigationRail

                Scaffold(
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    bottomBar = {
                        if (showBottomBar) {
                            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                                navItems.forEach { item ->
                                    val selected = currentRoute == item.route
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { navigateTopLevel(item.route) },
                                        icon = {
                                            Icon(
                                                if (selected) item.selectedIcon else item.unselectedIcon,
                                                contentDescription = item.label
                                            )
                                        },
                                        label = {
                                            Text(
                                                item.label,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        modifier = Modifier.testTag(item.testTag)
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (showNavRail) {
                            NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                                navItems.forEach { item ->
                                    val selected = currentRoute == item.route
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { navigateTopLevel(item.route) },
                                        icon = {
                                            Icon(
                                                if (selected) item.selectedIcon else item.unselectedIcon,
                                                contentDescription = item.label
                                            )
                                        },
                                        label = {
                                            Text(
                                                item.label,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        modifier = Modifier.testTag(item.testTag)
                                    )
                                }
                            }
                        }
                        Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                            val appContext = LocalContext.current.applicationContext
                            NavHost(
                                navController = navController,
                                startDestination = Routes.LIBRARY,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                composable(Routes.LIBRARY) {
                                    val vm: LibraryViewModel = viewModel(
                                        factory = LibraryViewModel.Factory(
                                            container.studioRepository,
                                            container.preferencesRepository,
                                            container.geminiNanoEngine
                                        )
                                    )
                                    LibraryScreen(
                                        viewModel = vm,
                                        onOpenEditor = { id -> navController.navigate(Routes.editor(id)) },
                                        onOpenPrompter = { id -> navController.navigate(Routes.prompter(id)) },
                                        onOpenCalibration = { navigateTopLevel(Routes.CALIBRATION) }
                                    )
                                }

                                composable(Routes.TRAINER) {
                                    val vm: SpeechTrainerViewModel = viewModel(
                                        factory = SpeechTrainerViewModel.Factory(container.preferencesRepository)
                                    )
                                    SpeechTrainerScreen(viewModel = vm)
                                }

                                composable(Routes.SESSIONS) {
                                    SessionsScreen(
                                        sessionsFlow = container.studioRepository.sessionsFlow,
                                        onOpenReport = { sessionId -> navController.navigate(Routes.report(sessionId)) }
                                    )
                                }

                                composable(Routes.CALIBRATION) {
                                    val vm: CalibrationViewModel = viewModel(
                                        factory = CalibrationViewModel.Factory(container.preferencesRepository)
                                    )
                                    CalibrationScreen(viewModel = vm)
                                }

                                composable(Routes.SETTINGS) {
                                    SettingsScreen(
                                        preferencesRepository = container.preferencesRepository,
                                        studioRepository = container.studioRepository,
                                        geminiNanoEngine = container.geminiNanoEngine
                                    )
                                }

                                composable(
                                    route = Routes.EDITOR,
                                    arguments = listOf(navArgument("scriptId") { type = NavType.LongType })
                                ) { entry ->
                                    val scriptId = entry.arguments?.getLong("scriptId") ?: 0L
                                    val vm: EditorViewModel = viewModel(
                                        key = "editor_$scriptId",
                                        factory = EditorViewModel.Factory(
                                            scriptId = scriptId,
                                            repository = container.studioRepository,
                                            preferencesRepository = container.preferencesRepository,
                                            geminiNanoEngine = container.geminiNanoEngine
                                        )
                                    )
                                    EditorScreen(
                                        viewModel = vm,
                                        onBack = { navController.popBackStack() },
                                        onOpenPrompter = { id -> navController.navigate(Routes.prompter(id)) }
                                    )
                                }

                                composable(
                                    route = Routes.PROMPTER,
                                    arguments = listOf(
                                        navArgument("scriptId") { type = NavType.LongType },
                                        navArgument("section") {
                                            type = NavType.IntType
                                            defaultValue = -1
                                        }
                                    )
                                ) { entry ->
                                    val scriptId = entry.arguments?.getLong("scriptId") ?: 0L
                                    val sectionIdx = entry.arguments?.getInt("section")?.takeIf { it >= 0 }
                                    val vm: PrompterViewModel = viewModel(
                                        key = "prompter_${scriptId}_${sectionIdx ?: -1}",
                                        factory = PrompterViewModel.Factory(
                                            appContext = appContext,
                                            scriptId = scriptId,
                                            initialSectionIndex = sectionIdx,
                                            repository = container.studioRepository,
                                            preferencesRepository = container.preferencesRepository
                                        )
                                    )
                                    PrompterScreen(
                                        viewModel = vm,
                                        keyEvents = keyEvents,
                                        onBack = { navController.popBackStack() },
                                        onOpenReport = { sessionId ->
                                            navController.navigate(Routes.report(sessionId)) {
                                                popUpTo(Routes.LIBRARY) { inclusive = false }
                                            }
                                        }
                                    )
                                }

                                composable(
                                    route = Routes.REPORT,
                                    arguments = listOf(navArgument("sessionId") { type = NavType.LongType })
                                ) { entry ->
                                    val sessionId = entry.arguments?.getLong("sessionId") ?: 0L
                                    val vm: ReportViewModel = viewModel(
                                        key = "report_$sessionId",
                                        factory = ReportViewModel.Factory(
                                            sessionId = sessionId,
                                            repository = container.studioRepository,
                                            preferencesRepository = container.preferencesRepository
                                        )
                                    )
                                    ReportScreen(
                                        viewModel = vm,
                                        onBack = { navController.popBackStack() },
                                        onRehearseScript = { scriptId, sec ->
                                            navController.navigate(Routes.prompter(scriptId, sec))
                                        }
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
