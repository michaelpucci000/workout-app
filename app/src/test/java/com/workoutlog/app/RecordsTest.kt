package com.workoutlog.app

import com.workoutlog.app.data.ExerciseType
import com.workoutlog.app.data.PrType
import com.workoutlog.app.data.RecordEngine
import com.workoutlog.app.data.RecordSet
import com.workoutlog.app.data.SetType
import com.workoutlog.app.data.WorkoutSet
import com.workoutlog.app.data.e1rm
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecordsTest {
    private var nextId = 1L
    private fun set(w: Double?, r: Int?, type: SetType = SetType.NORMAL, done: Boolean = true) =
        WorkoutSet(id = nextId++, workoutExerciseId = 0, position = 0, setType = type, weight = w, reps = r, done = done)

    private fun rows(workout: Long, vararg sets: WorkoutSet, ex: ExerciseType = ExerciseType.WEIGHT_REPS) =
        sets.map { RecordSet(1, ex, workout, workout * 1000, it) }

    @Test fun firstWorkoutIsBaselineOnly() {
        assertTrue(RecordEngine.sweep(rows(1, set(135.0, 8))).isEmpty())
    }

    @Test fun detectsEachRecordKind() {
        val w1 = rows(1, set(135.0, 8))
        val heavier = set(140.0, 5)
        val w2 = rows(2, heavier)
        val moreReps = set(135.0, 10)
        val w3 = rows(3, set(95.0, 12, SetType.WARMUP), moreReps)
        val hits = RecordEngine.sweep(w1 + w2 + w3)

        assertEquals(listOf(PrType.WEIGHT), hits.filter { it.setId == heavier.id }.map { it.type })
        // 135 x 10 beats the old best 1RM and set volume; the reps-at-weight record is folded into those.
        assertEquals(setOf(PrType.E1RM, PrType.VOLUME), hits.filter { it.setId == moreReps.id }.map { it.type }.toSet())
    }

    @Test fun repsAtWeightAloneAndOnlyBestSetPerWorkout() {
        val w1 = rows(1, set(200.0, 3), set(150.0, 10), set(100.0, 10))
        val a = set(100.0, 11)
        val b = set(100.0, 12)
        val hits = RecordEngine.sweep(w1 + rows(2, a, b))
        assertEquals(listOf(PrType.REPS_AT_WEIGHT), hits.map { it.type })
        assertEquals(b.id, hits.single().setId)
    }

    @Test fun tiesWarmupsAndUncheckedSetsDontCount() {
        val w1 = rows(1, set(135.0, 8))
        val w2 = rows(2, set(135.0, 8), set(300.0, 1, SetType.WARMUP), set(300.0, 1, done = false))
        assertTrue(RecordEngine.sweep(w1 + w2).isEmpty())
    }

    @Test fun bodyweightUsesReps() {
        val hits = RecordEngine.sweep(
            rows(1, set(null, 8), ex = ExerciseType.BODYWEIGHT_REPS) + rows(2, set(null, 9), ex = ExerciseType.BODYWEIGHT_REPS)
        )
        assertEquals(listOf(PrType.MAX_REPS), hits.map { it.type })
    }

    @Test fun epley() {
        assertEquals(100.0, e1rm(100.0, 1), 0.001)
        assertEquals(133.33, e1rm(100.0, 10), 0.01)
    }
}
