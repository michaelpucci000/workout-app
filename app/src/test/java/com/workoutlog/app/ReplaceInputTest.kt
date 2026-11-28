package com.workoutlog.app

import com.workoutlog.app.ui.replaceOnFirstInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReplaceInputTest {
    @Test fun typingReplacesWherever() {
        assertEquals("5", replaceOnFirstInput("15", "5", wholeSelected = true))
        assertEquals("5", replaceOnFirstInput("15", "155", false)) // cursor ended up at the end
        assertEquals("5", replaceOnFirstInput("15", "515", false)) // cursor at the start
        assertEquals("7", replaceOnFirstInput("15", "175", false)) // cursor in the middle
        assertEquals("2", replaceOnFirstInput("", "2", true))
    }

    @Test fun deletingClearsAndSelectionOnlyIsIgnored() {
        assertEquals("", replaceOnFirstInput("185", "18", false))
        assertEquals("", replaceOnFirstInput("185", "", true))
        assertNull(replaceOnFirstInput("185", "185", true))
    }
}
