package com.workoutlog.app

import com.workoutlog.app.data.Exercise
import com.workoutlog.app.ui.exercises.MUSCLE_GROUPS
import com.workoutlog.app.ui.exercises.MUSCLE_SUBGROUPS
import com.workoutlog.app.ui.exercises.filterExercises
import com.workoutlog.app.ui.exercises.muscleMain
import com.workoutlog.app.ui.exercises.muscleSub
import com.workoutlog.app.ui.exercises.muscleValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MuscleGroupTest {
    @Test fun splitsAndJoinsStoredValues() {
        assertEquals("Back / Upper lats", muscleValue("Back", "Upper lats"))
        assertEquals("Back", muscleValue("Back", ""))
        assertEquals("", muscleValue("", "Upper lats"))
        assertEquals("Back", muscleMain("Back / Upper lats"))
        assertEquals("Upper lats", muscleSub("Back / Upper lats"))
        // Values saved before sub-groups existed still read as a main group.
        assertEquals("Chest", muscleMain("Chest"))
        assertEquals("", muscleSub("Chest"))
        assertEquals("", muscleMain(""))
    }

    @Test fun everySubGroupBelongsToAMainGroup() {
        assertTrue(MUSCLE_GROUPS.containsAll(MUSCLE_SUBGROUPS.keys))
        MUSCLE_SUBGROUPS.values.flatten().forEach { assertTrue(it, "/" !in it) }
    }

    @Test fun mainGroupFilterIncludesSubGroups() {
        val all = listOf(
            Exercise(id = 1, name = "Lat pulldown", muscleGroup = "Back / Upper lats"),
            Exercise(id = 2, name = "Row", muscleGroup = "Back"),
            Exercise(id = 3, name = "Bench", muscleGroup = "Chest / Mid chest"),
        )
        assertEquals(listOf(1L, 2L), filterExercises(all, "", "Back", null).map { it.id })
        assertEquals(listOf(1L), filterExercises(all, "lats", null, null).map { it.id })
    }
}
