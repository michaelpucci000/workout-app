package com.workoutlog.app

import android.content.Context
import android.os.Looper
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.workoutlog.app.data.AppDatabase
import com.workoutlog.app.data.Exercise
import com.workoutlog.app.data.ExerciseType
import com.workoutlog.app.data.HistorySet
import com.workoutlog.app.data.Repository
import com.workoutlog.app.data.SetType
import com.workoutlog.app.data.WorkoutSet
import com.workoutlog.app.data.sessionStats
import com.workoutlog.app.ui.exercises.ExerciseEditViewModel
import com.workoutlog.app.ui.routines.RoutineEditViewModel
import com.workoutlog.app.ui.setLabels
import com.workoutlog.app.ui.workout.SummaryViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

/** Regression tests for the bugs fixed in the debug-and-condense pass. */
@RunWith(AndroidJUnit4::class)
class BugFixTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: Repository

    @Before fun setUp() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(ctx, AppDatabase::class.java).allowMainThreadQueries().build()
        repo = Repository(db, (ctx as WorkoutApp).settings)
    }

    @After fun tearDown() = db.close()

    /** Runs main-thread work (ViewModel coroutines) until [done] holds. */
    private fun pumpUntil(done: () -> Boolean) {
        repeat(500) {
            shadowOf(Looper.getMainLooper()).idle()
            if (done()) return
            Thread.sleep(10)
        }
        fail("Timed out waiting for the ViewModel")
    }

    @Test fun updateRoutineTwiceAppliesChangesOnce() {
        val (routineId, workoutId) = runBlocking {
            val bench = repo.saveExercise(Exercise(name = "Bench Press"))
            val fly = repo.saveExercise(Exercise(name = "Fly"))
            val routineId = repo.saveRoutine(0, "Push", listOf(Repository.DraftExercise(0, bench, null, false, listOf(Repository.DraftSet(reps = 8)))))
            val w = repo.startWorkout(routineId)
            repo.addExercisesToWorkout(w, listOf(fly))
            repo.getWorkout(w)!!.exercises.flatMap { it.sets }.forEach { repo.updateSet(it.copy(done = true)) }
            repo.finishWorkout(w)
            routineId to w
        }
        val vm = SummaryViewModel(repo, workoutId)
        vm.updateRoutine()
        vm.updateRoutine() // a quick double tap
        pumpUntil { vm.routineUpdated }
        val names = runBlocking { repo.getRoutine(routineId)!!.ordered.map { it.exercise.name } }
        assertEquals(listOf("Bench Press", "Fly"), names)
    }

    @Test fun savingANewRoutineTwiceCreatesOne() {
        val vm = RoutineEditViewModel(repo, 0)
        vm.rename("Legs")
        var closed = 0
        vm.save { closed++ }
        vm.save { closed++ }
        pumpUntil { closed > 0 }
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(1, closed)
        assertEquals(listOf("Legs"), runBlocking { repo.observeRoutines().first().map { it.routine.name } })
    }

    @Test fun savingANewExerciseTwiceCreatesOne() {
        val vm = ExerciseEditViewModel(repo, 0)
        vm.name = "Curl"
        var closed = 0
        vm.save { closed++ }
        vm.save { closed++ }
        pumpUntil { closed > 0 }
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(1, closed)
        assertEquals(listOf("Curl"), runBlocking { repo.observeExercises().first().map { it.name } })
    }

    @Test fun checkingASetKeepsJustTypedValues(): Unit = runBlocking {
        val bench = repo.saveExercise(Exercise(name = "Bench Press"))
        val w = repo.startWorkout(null)
        repo.addExercisesToWorkout(w, listOf(bench))
        val empty = repo.getWorkout(w)!!.ordered.single().orderedSets.single()
        val lastTime = empty.copy(id = 999, weight = 100.0, reps = 5)

        // Typed just before the tap: the screen's copy of the set is still empty, the database isn't.
        repo.updateSetValues(empty, 140.0, 8, null, null)
        val done = repo.setDone(empty.id, true, ExerciseType.WEIGHT_REPS, fillIfEmpty = lastTime)!!
        assertEquals(140.0, done.weight)
        assertEquals(8, done.reps)
        assertTrue(done.done)
    }

    @Test fun checkingAnEmptySetCopiesLastTime(): Unit = runBlocking {
        val bench = repo.saveExercise(Exercise(name = "Bench Press"))
        val w = repo.startWorkout(null)
        repo.addExercisesToWorkout(w, listOf(bench))
        val empty = repo.getWorkout(w)!!.ordered.single().orderedSets.single()
        val done = repo.setDone(empty.id, true, ExerciseType.WEIGHT_REPS, fillIfEmpty = empty.copy(weight = 100.0, reps = 5))!!
        assertEquals(100.0, done.weight)
        assertEquals(5, done.reps)
    }

    @Test fun restoreFlagsTheAppForRestart(): Unit = runBlocking {
        val app = ApplicationProvider.getApplicationContext<WorkoutApp>()
        app.repository.saveExercise(Exercise(name = "Squat"))
        val bytes = ByteArrayOutputStream().also { app.backup.writeZip(it) }.toByteArray()
        app.restore { ByteArrayInputStream(bytes) }
        assertTrue(app.restartPending)
    }

    @Test fun assistChartTracksTheLeastAssistance() {
        fun row(id: Long, weight: Double) = HistorySet(
            WorkoutSet(id = id, workoutExerciseId = 1, position = id.toInt(), weight = weight, reps = 8, done = true),
            exerciseId = 1, workoutId = 1, startedAt = 0, workoutName = "Pull",
        )
        val stats = sessionStats(listOf(row(1, 60.0), row(2, 40.0)))
        assertEquals(40.0, stats.single().lightest)
        assertEquals(60.0, stats.single().heaviest)
    }

    @Test fun setLabelsNumberOnlyWorkingSets() {
        assertEquals(
            listOf("W", "1", "2", "D"),
            setLabels(listOf(SetType.WARMUP, SetType.NORMAL, SetType.NORMAL, SetType.DROP)),
        )
    }
}
