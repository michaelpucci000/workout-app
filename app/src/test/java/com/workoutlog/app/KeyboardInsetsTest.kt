package com.workoutlog.app

import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** The workout list must end exactly at the top of the keyboard: no gap, no overlap. */
@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w412dp-h915dp-xxhdpi")
class KeyboardInsetsTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    private fun applyInsets(navBottom: Int, imeBottom: Int) {
        val b = WindowInsetsCompat.Builder()
            .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, 72, 0, 0))
            .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, navBottom))
            .setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, imeBottom))
            .setVisible(WindowInsetsCompat.Type.ime(), imeBottom > 0)
        rule.runOnUiThread { ViewCompat.dispatchApplyWindowInsets(rule.activity.window.decorView, b.build()) }
        rule.waitForIdle()
    }

    private fun listBottomGap(): Float {
        val root = rule.onRoot().fetchSemanticsNode().size.height
        val list = rule.onNodeWithTag("workout-list").fetchSemanticsNode().boundsInRoot
        return root - list.bottom
    }

    @Test fun listSitsOnTopOfKeyboard() {
        rule.waitUntil(10_000) { rule.onAllNodes(hasText("Start empty workout"), true).fetchSemanticsNodes().isNotEmpty() }
        rule.onAllNodesWithText("Start empty workout", useUnmergedTree = true).onFirst().performClick()
        rule.waitUntil(10_000) { rule.onAllNodes(hasText("Add exercises"), true).fetchSemanticsNodes().isNotEmpty() }

        applyInsets(navBottom = 144, imeBottom = 0)
        assertEquals(144f, listBottomGap(), 1f)
        applyInsets(navBottom = 144, imeBottom = 900)
        assertEquals(900f, listBottomGap(), 1f)

        // With the rest timer running, its bar sits right on the keyboard and the list right on the bar.
        rule.runOnUiThread { (rule.activity.application as WorkoutApp).restTimer.start(90) }
        rule.waitUntil(5_000) { rule.onAllNodes(hasTestTag("rest-bar")).fetchSemanticsNodes().isNotEmpty() }
        val root = rule.onRoot().fetchSemanticsNode().size.height
        val bar = rule.onNodeWithTag("rest-bar").fetchSemanticsNode().boundsInRoot
        val list = rule.onNodeWithTag("workout-list").fetchSemanticsNode().boundsInRoot
        assertEquals(root - 900f, bar.bottom, 1f)
        assertEquals(bar.top, list.bottom, 1f)
    }
}
