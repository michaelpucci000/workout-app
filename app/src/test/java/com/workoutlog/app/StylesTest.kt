package com.workoutlog.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.workoutlog.app.ui.AppStyle
import com.workoutlog.app.ui.AppTheme
import com.workoutlog.app.ui.exercises.ExerciseListScreen
import com.workoutlog.app.ui.history.HistoryScreen
import com.workoutlog.app.ui.home.HomeScreen
import com.workoutlog.app.ui.settings.SettingsScreen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Every main screen renders in every style without crashing. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w412dp-h915dp-xxhdpi")
class StylesTest {
    @get:Rule val rule = createComposeRule()

    @Test fun allScreensRenderInAllStyles() {
        var style by mutableStateOf(AppStyle.GILDED)
        var screen by mutableStateOf(0)
        rule.setContent {
            AppTheme(style) {
                when (screen) {
                    0 -> HomeScreen(onOpenWorkout = {}, onEditRoutine = {})
                    1 -> HistoryScreen(onOpenWorkout = {})
                    2 -> ExerciseListScreen(onOpen = {}, onNew = {})
                    else -> SettingsScreen()
                }
            }
        }
        for (s in AppStyle.entries) for (i in 0..3) {
            style = s
            screen = i
            rule.waitForIdle()
            val title = listOf("Workout", "History", "Exercises", "Settings")[i]
            rule.waitUntil(5_000) { rule.onAllNodes(hasText(title), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() }
        }
    }
}
