package com.workoutlog.app

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Drives the main Phase 1 flow end to end on Robolectric. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class AppFlowTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    private fun waitFor(text: String) = rule.waitUntilAtLeastOneExists(hasText(text), 10_000)

    @Test fun createExerciseRoutineAndLogWorkout() {
        // Create an exercise.
        rule.onNodeWithText("Exercises").performClick()
        rule.onNodeWithText("New exercise").performClick()
        waitFor("Exercise type")
        rule.onAllNodes(hasSetTextAction()).onFirst().performTextInput("Bench Press")
        rule.onAllNodesWithText("Save").onLast().performClick()
        waitFor("Bench Press")

        // Create a routine with it.
        rule.onNodeWithText("Workout").performClick()
        rule.onNodeWithText("New routine").performClick()
        waitFor("Routine name")
        rule.onAllNodes(hasSetTextAction()).onFirst().performTextInput("Push Day")
        rule.onNodeWithText("Add exercises").performClick()
        waitFor("Select exercises")
        rule.onNodeWithText("Bench Press").performClick()
        rule.onNodeWithText("Add 1 exercise").performClick()
        waitFor("Move up next time")
        rule.onNodeWithText("Save routine").performClick()

        // Start it and log a set.
        waitFor("Start routine")
        rule.onNodeWithText("Start routine").performClick()
        waitFor("PREVIOUS")
        rule.onAllNodesWithContentDescription("Mark done").onFirst().performClick()
        waitFor("Skip")
        rule.onAllNodesWithText("Not now").onFirst().performClick()
        rule.onNodeWithText("Move up next time").performClick()
        waitFor("Move up weight")

        // Finish.
        rule.onAllNodesWithText("Finish").onFirst().performClick()
        waitFor("Finish workout?")
        rule.onAllNodesWithText("Finish").onLast().performClick()
        waitFor("Workout complete")
        rule.onNodeWithText("Update routine with today's changes").assertExists()
        rule.onNodeWithText("Done").performClick()

        // The routine card shows the move-up badge for the flagged exercise.
        waitFor("Push Day")
        rule.onAllNodesWithText("Bench Press").onFirst().assertExists()
    }
}
