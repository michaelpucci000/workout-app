package com.workoutlog.app

import com.workoutlog.app.timer.RestState
import com.workoutlog.app.timer.RestTimerService.Companion.formatClock
import com.workoutlog.app.timer.RestTimerService.Companion.progressLeft
import com.workoutlog.app.timer.RestTimerService.Companion.progressMax
import org.junit.Assert.assertEquals
import org.junit.Test

/** The rest notification's countdown text and draining progress bar. */
class RestNotificationTest {
    @Test fun barStartsFullAndDrainsToEmpty() {
        val state = RestState(endAt = 90_000, totalSeconds = 90)
        assertEquals(90, progressMax(state, progressLeft(90_000)))
        assertEquals(90, progressLeft(90_000))
        assertEquals(45, progressLeft(44_500))
        assertEquals(1, progressLeft(1))
        assertEquals(0, progressLeft(0))
    }

    @Test fun barGrowsWhenTimeIsAddedPastTheTotal() {
        val state = RestState(endAt = 0, totalSeconds = 10)
        assertEquals(20, progressMax(state, 20))
        assertEquals(1, progressMax(RestState(0, 0), 0))
    }

    @Test fun clockRoundsUp() {
        assertEquals("1:50", formatClock(110_000))
        assertEquals("1:50", formatClock(109_001))
        assertEquals("0:05", formatClock(4_200))
        assertEquals("0:00", formatClock(0))
    }
}
