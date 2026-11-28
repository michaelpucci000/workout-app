package com.workoutlog.app

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Drives the main Phase 1 flow end to end on Robolectric. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w412dp-h915dp-xxhdpi")
class AppFlowTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    private fun nodes(text: String) = rule.onAllNodes(hasText(text), useUnmergedTree = true)

    private fun waitFor(text: String) =
        rule.waitUntil(10_000) { nodes(text).fetchSemanticsNodes().isNotEmpty() }

    /** Clicks the first (or last) element showing exactly this text. */
    private fun click(text: String, last: Boolean = false) {
        waitFor(text)
        rule.onAllNodesWithText(text, useUnmergedTree = true).let { if (last) it.onLast() else it.onFirst() }.performClick()
        rule.waitForIdle()
    }

    @Test fun createExerciseRoutineAndLogWorkout() {
        // Create an exercise.
        click("Exercises")
        click("New exercise")
        waitFor("Exercise type")
        rule.onAllNodes(hasSetTextAction()).onFirst().performTextInput("Bench Press")
        click("Save", last = true)
        waitFor("Bench Press")

        // Create a routine with it.
        click("Workout")
        click("New routine")
        waitFor("Routine name")
        rule.onAllNodes(hasSetTextAction()).onFirst().performTextInput("Push Day")
        click("Add exercises")
        waitFor("Select exercises")
        click("Bench Press")
        click("Add 1 exercise")
        waitFor("Move up next time")
        click("Save")

        // Start it and log a set.
        waitFor("Start routine")
        click("Start routine")
        waitFor("PREVIOUS")
        // Field 0 is the notes box; then the first set's weight and reps.
        rule.onAllNodes(hasSetTextAction())[1].performTextInput("135")
        rule.onAllNodes(hasSetTextAction())[2].performTextInput("8")
        rule.onAllNodesWithContentDescription("Mark done").onFirst().performClick()
        waitFor("Skip")
        click("Not now")
        click("Move up next time")
        waitFor("Move up weight")
        click("Add set")

        // Finish.
        click("Finish")
        waitFor("Finish workout?")
        click("Finish", last = true)
        waitFor("Workout complete")
        waitFor("Bench Press: 3 → 4 sets")
        click("Update routine")
        waitFor("Routine updated")
        click("Done")

        // The routine card shows the move-up badge for the flagged exercise.
        waitFor("Push Day")
        waitFor("Bench Press")

        // History: timeline, workout detail, exercise charts.
        click("History")
        waitFor("Timeline")
        click("Push Day")
        waitFor("Sets")
        click("Bench Press")
        waitFor("Charts")
        click("Records")
        waitFor("Heaviest weight")
        click("History", last = true)
        waitFor("Push Day")
    }
}
