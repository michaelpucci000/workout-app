package com.workoutlog.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.MaterialTheme
import com.workoutlog.app.ui.LocalExtraColors
import com.workoutlog.app.ui.arena
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.workoutlog.app.ui.AppStyle
import com.workoutlog.app.ui.AppTheme
import androidx.compose.runtime.collectAsState
import kotlinx.coroutines.flow.map
import com.workoutlog.app.ui.exercises.ExerciseDetailScreen
import com.workoutlog.app.ui.exercises.ExerciseEditScreen
import com.workoutlog.app.ui.history.HistoryScreen
import com.workoutlog.app.ui.history.WorkoutDetailScreen
import com.workoutlog.app.ui.exercises.ExerciseListScreen
import com.workoutlog.app.ui.home.HomeScreen
import com.workoutlog.app.ui.routines.RoutineEditScreen
import com.workoutlog.app.ui.settings.SettingsScreen
import com.workoutlog.app.ui.workout.SummaryScreen
import com.workoutlog.app.ui.workout.WorkoutScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val resumeActive = savedInstanceState == null
        val settings = (application as WorkoutApp).settings
        setContent {
            // The chosen style (Settings, Appearance); nothing is drawn until it has loaded.
            val style by settings.settings.map { AppStyle.from(it.style) }.collectAsState(initial = null)
            style?.let { AppTheme(it) { AppNav(resumeActive) } }
        }
    }
}

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab("home", "Workout", Icons.Filled.FitnessCenter),
    Tab("history", "History", Icons.Filled.History),
    Tab("exercises", "Exercises", Icons.AutoMirrored.Filled.List),
    Tab("settings", "Settings", Icons.Filled.Settings),
)

@Composable
private fun AppNav(resumeActive: Boolean) {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val app = (androidx.compose.ui.platform.LocalContext.current.applicationContext as WorkoutApp)

    // Crash safety: on a fresh launch, jump straight back into an unfinished workout.
    LaunchedEffect(Unit) {
        if (resumeActive && app.repository.getActiveWorkout() != null) nav.navigate("workout")
    }

    Scaffold(
        bottomBar = {
            if (tabs.any { it.route == route }) NavigationBar(
                containerColor = if (arena) MaterialTheme.colorScheme.surfaceContainerLow else NavigationBarDefaults.containerColor,
            ) {
                tabs.forEach { tab ->
                    NavigationBarItem(
                        selected = route == tab.route,
                        onClick = { nav.switchTab(tab.route) },
                        icon = { Icon(tab.icon, null) },
                        label = { Text(tab.label) },
                        colors = if (arena) NavigationBarItemDefaults.colors(indicatorColor = LocalExtraColors.current.gilt)
                        else NavigationBarItemDefaults.colors(),
                    )
                }
            }
        },
    ) { pad ->
        NavHost(nav, startDestination = "home", modifier = Modifier.fillMaxSize().padding(bottom = pad.calculateBottomPadding())
            // Only the bottom is handled here; each screen's own top bar handles the status bar.
            .consumeWindowInsets(PaddingValues(bottom = pad.calculateBottomPadding()))) {
            composable("home") {
                HomeScreen(onOpenWorkout = { nav.navigate("workout") }, onEditRoutine = { nav.navigate("routine/$it") })
            }
            composable("exercises") {
                ExerciseListScreen(onOpen = { nav.navigate("exercise/detail/$it") }, onNew = { nav.navigate("exercise/0") })
            }
            composable("history") {
                HistoryScreen(onOpenWorkout = { nav.navigate("history/$it") })
            }
            composable("history/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) {
                val id = it.arguments!!.getLong("id")
                WorkoutDetailScreen(
                    id, onBack = { nav.popBackStack() },
                    onEdit = { nav.navigate("workout/edit/$id") },
                    onOpenExercise = { ex -> nav.navigate("exercise/detail/$ex") },
                )
            }
            composable("workout/edit/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) {
                WorkoutScreen(
                    onBack = { nav.popBackStack() },
                    onFinished = {},
                    onOpenExercise = { ex -> nav.navigate("exercise/detail/$ex") },
                    editWorkoutId = it.arguments!!.getLong("id"),
                )
            }
            composable("exercise/detail/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) {
                val id = it.arguments!!.getLong("id")
                ExerciseDetailScreen(
                    id, onBack = { nav.popBackStack() },
                    onEdit = { nav.navigate("exercise/$id") },
                    onOpenWorkout = { w -> nav.navigate("history/$w") },
                )
            }
            composable("settings") { SettingsScreen() }
            composable("exercise/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) {
                ExerciseEditScreen(it.arguments!!.getLong("id"), onBack = { nav.popBackStack() })
            }
            composable("routine/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) {
                RoutineEditScreen(it.arguments!!.getLong("id"), onBack = { nav.popBackStack() })
            }
            composable("workout") {
                WorkoutScreen(
                    onBack = { nav.popBackStack() },
                    onFinished = { id -> nav.navigate("summary/$id") { popUpTo("home") } },
                    onOpenExercise = { ex -> nav.navigate("exercise/detail/$ex") },
                )
            }
            composable("summary/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) {
                SummaryScreen(it.arguments!!.getLong("id"), onDone = { nav.popBackStack("home", inclusive = false) })
            }
        }
    }
}

private fun NavHostController.switchTab(route: String) = navigate(route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}
