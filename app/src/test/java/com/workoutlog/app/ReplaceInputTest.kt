package com.workoutlog.app

import com.workoutlog.app.ui.replaceOnFirstInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReplaceInputTest {
    @Test fun typingReplacesWherever() {
        assertEquals("5", replaceOnFirstInput("15", "5"))   // whole value was selected
        assertEquals("5", replaceOnFirstInput("15", "155")) // cursor ended up at the end
        assertEquals("5", replaceOnFirstInput("15", "515")) // cursor at the start
        assertEquals("7", replaceOnFirstInput("15", "175")) // cursor in the middle
        assertEquals("2", replaceOnFirstInput("", "2"))
    }

    @Test fun deletingClearsAndSelectionOnlyIsIgnored() {
        assertEquals("", replaceOnFirstInput("185", "18"))
        assertNull(replaceOnFirstInput("185", "185"))
    }
}
