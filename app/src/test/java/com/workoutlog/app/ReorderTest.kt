package com.workoutlog.app

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.workoutlog.app.ui.AppTheme
import com.workoutlog.app.ui.ReorderDialog
import com.workoutlog.app.ui.ReorderEntry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(qualifiers = "w412dp-h915dp-xxhdpi")
class ReorderTest {
    @get:Rule val rule = createComposeRule()

    private val entries = listOf(
        ReorderEntry(1, "Bench Press", null),
        ReorderEntry(2, "Incline Press", null),
        ReorderEntry(3, "Dips", null),
    )

    private fun show(onDone: (List<Long>) -> Unit) = rule.setContent {
        AppTheme { ReorderDialog(entries, onDismiss = {}, onDone = onDone) }
    }

    @Test fun dragHandleMovesRowDown() {
        var result: List<Long>? = null
        show { result = it }
        rule.onAllNodesWithContentDescription("Drag to reorder")[0].performTouchInput {
            down(center)
            repeat(20) { moveBy(androidx.compose.ui.geometry.Offset(0f, 25f)); advanceEventTime(16) }
            up()
        }
        rule.waitForIdle()
        rule.onNodeWithText("Done").performClick()
        assertEquals(listOf(2L, 3L, 1L), result)
    }

    @Test fun longPressOnRowMovesIt() {
        var result: List<Long>? = null
        show { result = it }
        rule.onNodeWithText("Dips").performTouchInput {
            down(center)
            advanceEventTime(800)
            repeat(20) { moveBy(androidx.compose.ui.geometry.Offset(0f, -25f)); advanceEventTime(16) }
            up()
        }
        rule.waitForIdle()
        rule.onNodeWithText("Done").performClick()
        assertEquals(3L, result!!.first())
    }
}
