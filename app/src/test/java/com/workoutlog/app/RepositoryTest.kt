package com.workoutlog.app

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.workoutlog.app.data.AppDatabase
import com.workoutlog.app.data.Exercise
import com.workoutlog.app.data.ExerciseType
import com.workoutlog.app.data.Repository
import com.workoutlog.app.data.SetType
import com.workoutlog.app.data.SettingsRepository
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RepositoryTest {
    private lateinit var db: AppDatabase
    private lateinit var settings: SettingsRepository
    private lateinit var repo: Repository

    @Before fun setUp() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(ctx, AppDatabase::class.java).allowMainThreadQueries().build()
        settings = (ctx as WorkoutApp).settings
        repo = Repository(db, settings)
    }

    @After fun tearDown() = db.close()

    private suspend fun routineWithBench(): Pair<Long, Long> {
        val bench = repo.saveExercise(Exercise(name = "Bench Press", type = ExerciseType.WEIGHT_REPS))
        val routineId = repo.saveRoutine(
            0, "Push Day",
            listOf(
                Repository.DraftExercise(
                    0, bench, null, false,
                    listOf(
                        Repository.DraftSet(SetType.WARMUP, 95.0, 10),
                        Repository.DraftSet(SetType.NORMAL, 135.0, 8),
                        Repository.DraftSet(SetType.NORMAL, 135.0, 8),
                    ),
                )
            ),
        )
        return bench to routineId
    }

    private suspend fun doAll(workoutId: Long, weight: Double? = null) {
        repo.getWorkout(workoutId)!!.exercises.flatMap { it.sets }.forEach {
            repo.updateSet(it.copy(done = true, weight = weight ?: it.weight))
        }
    }

    @Test fun startFromRoutinePrefillsPlannedThenLastTime(): Unit = runBlocking {
        val (bench, routineId) = routineWithBench()

        val w1 = repo.startWorkout(routineId)
        val sets1 = repo.getWorkout(w1)!!.ordered.single().orderedSets
        assertEquals(listOf(95.0, 135.0, 135.0), sets1.map { it.weight })
        assertEquals(SetType.WARMUP, sets1[0].setType)

        // Log heavier this time, then finish.
        sets1.forEachIndexed { i, s -> repo.updateSet(s.copy(weight = 100.0 + i * 50, reps = 5, done = true)) }
        repo.finishWorkout(w1)
        assertNull(repo.getActiveWorkout())

        val w2 = repo.startWorkout(routineId)
        val sets2 = repo.getWorkout(w2)!!.ordered.single().orderedSets
        assertEquals(listOf(100.0, 150.0, 200.0), sets2.map { it.weight })
        assertEquals(listOf(5, 5, 5), sets2.map { it.reps })
        assertEquals(listOf(100.0, 150.0, 200.0), repo.lastSets(bench, w2).map { it.weight })
    }

    @Test fun startingTwiceReturnsTheActiveWorkout(): Unit = runBlocking {
        val (_, routineId) = routineWithBench()
        val a = repo.startWorkout(routineId)
        val b = repo.startWorkout(null)
        assertEquals(a, b)
    }

    @Test fun finishDropsUndoneSetsAndEmptyExercises(): Unit = runBlocking {
        val (_, routineId) = routineWithBench()
        val curl = repo.saveExercise(Exercise(name = "Curl"))
        val w = repo.startWorkout(routineId)
        repo.addExercisesToWorkout(w, listOf(curl))
        val benchSets = repo.getWorkout(w)!!.ordered.first().orderedSets
        repo.updateSet(benchSets[1].copy(done = true))

        val summary = repo.finishWorkout(w)
        val full = repo.getWorkout(w)!!
        assertEquals(1, full.exercises.size)
        assertEquals(1, full.exercises.single().sets.size)
        assertEquals(1, summary.sets)
        assertEquals(135.0 * 8, summary.volumeLb, 0.01)
    }

    @Test fun moveUpFlagStaysWhenAutoClearOff(): Unit = runBlocking {
        settings.setAutoClearMoveUp(false)
        val (_, routineId) = routineWithBench()
        val w1 = repo.startWorkout(routineId); doAll(w1); repo.finishWorkout(w1)
        val reId = repo.getRoutine(routineId)!!.exercises.single().routineExercise.id
        repo.setMoveUp(reId, true)

        val w2 = repo.startWorkout(routineId); doAll(w2, weight = 300.0); repo.finishWorkout(w2)
        assertTrue(repo.getRoutine(routineId)!!.exercises.single().routineExercise.moveUp)
    }

    @Test fun moveUpFlagAutoClearsOnlyWhenHeavier(): Unit = runBlocking {
        settings.setAutoClearMoveUp(true)
        val (_, routineId) = routineWithBench()
        val w1 = repo.startWorkout(routineId); doAll(w1); repo.finishWorkout(w1)
        val reId = repo.getRoutine(routineId)!!.exercises.single().routineExercise.id
        repo.setMoveUp(reId, true)

        // Same weights: flag stays.
        val w2 = repo.startWorkout(routineId); doAll(w2); repo.finishWorkout(w2)
        assertTrue(repo.getRoutine(routineId)!!.exercises.single().routineExercise.moveUp)

        // Heavier: flag clears.
        val w3 = repo.startWorkout(routineId); doAll(w3, weight = 140.0); repo.finishWorkout(w3)
        assertFalse(repo.getRoutine(routineId)!!.exercises.single().routineExercise.moveUp)
        settings.setAutoClearMoveUp(false)
    }

    @Test fun moveUpLinkSurvivesRoutineEdits(): Unit = runBlocking {
        val (bench, routineId) = routineWithBench()
        val reId = repo.getRoutine(routineId)!!.exercises.single().routineExercise.id
        repo.setMoveUp(reId, true)
        val routine = repo.getRoutine(routineId)!!
        val squat = repo.saveExercise(Exercise(name = "Squat"))
        repo.saveRoutine(
            routineId, "Push Day v2",
            listOf(
                Repository.DraftExercise(0, squat, null, false, listOf(Repository.DraftSet())),
                Repository.DraftExercise(reId, bench, null, true, routine.exercises.single().sets.map { Repository.DraftSet(it.setType, it.weight, it.reps) }),
            ),
        )
        val after = repo.getRoutine(routineId)!!
        assertEquals("Push Day v2", after.routine.name)
        assertEquals(listOf("Squat", "Bench Press"), after.ordered.map { it.exercise.name })
        assertEquals(reId, after.ordered[1].routineExercise.id)
        assertTrue(after.ordered[1].routineExercise.moveUp)
    }

    @Test fun routineUpdateOnlyAppliesManualChanges(): Unit = runBlocking {
        val (bench, routineId) = routineWithBench()
        val squat = repo.saveExercise(Exercise(name = "Squat"))
        val dips = repo.saveExercise(Exercise(name = "Dips", type = ExerciseType.BODYWEIGHT_REPS))
        val fly = repo.saveExercise(Exercise(name = "Fly"))
        val routine = repo.getRoutine(routineId)!!
        val benchSlot = routine.exercises.single().routineExercise
        repo.saveRoutine(
            routineId, "Push Day",
            listOf(
                Repository.DraftExercise(benchSlot.id, bench, null, true, routine.exercises.single().sets.map { Repository.DraftSet(it.setType, it.weight, it.reps) }),
                Repository.DraftExercise(0, squat, null, false, List(3) { Repository.DraftSet(weight = 225.0, reps = 5) }),
                Repository.DraftExercise(0, dips, null, false, List(3) { Repository.DraftSet(reps = 10) }),
            ),
        )

        val w = repo.startWorkout(routineId)
        var full = repo.getWorkout(w)!!
        val (wBench, wSquat, wDips) = full.ordered
        // Bench: add a set, and only check two of the four. Squat: delete one set, check one.
        repo.addSet(wBench)
        repo.deleteSet(wSquat.orderedSets.last())
        // Dips: removed on purpose. Fly: added after bench.
        repo.removeWorkoutExercise(wDips.workoutExercise.id)
        repo.addExercisesToWorkout(w, listOf(fly))
        full = repo.getWorkout(w)!!
        val wFly = full.ordered.last()
        repo.reorderWorkoutExercises(listOf(full.ordered[0], wFly, full.ordered[1]).map { it.workoutExercise })
        full = repo.getWorkout(w)!!
        full.ordered[0].orderedSets.take(2).forEach { repo.updateSet(it.copy(done = true)) }
        full.ordered[1].orderedSets.forEach { repo.updateSet(it.copy(done = true, weight = 30.0)) }
        full.ordered[2].orderedSets.take(1).forEach { repo.updateSet(it.copy(done = true)) }
        repo.finishWorkout(w)

        val changes = repo.routineChanges(w)!!
        assertEquals(listOf("Fly"), changes.added)
        assertEquals(listOf("Dips"), changes.removed)
        assertEquals(
            listOf(Repository.SetCountChange("Bench Press", 3, 4), Repository.SetCountChange("Squat", 3, 2)),
            changes.setCounts,
        )

        repo.applyRoutineChanges(w)
        val after = repo.getRoutine(routineId)!!.ordered
        assertEquals(listOf("Bench Press", "Fly", "Squat"), after.map { it.exercise.name })
        assertEquals(listOf(4, 1, 2), after.map { it.sets.size })
        assertEquals(benchSlot.id, after[0].routineExercise.id)
        assertTrue(after[0].routineExercise.moveUp)
        assertEquals(30.0, after[1].sets.single().weight)
    }

    @Test fun noChangesWhenSetsAreJustSkipped(): Unit = runBlocking {
        val (_, routineId) = routineWithBench()
        val w = repo.startWorkout(routineId)
        val set = repo.getWorkout(w)!!.ordered.single().orderedSets.first()
        repo.updateSet(set.copy(done = true))
        repo.finishWorkout(w)
        assertTrue(repo.routineChanges(w)!!.isEmpty)
        repo.applyRoutineChanges(w)
        assertEquals(3, repo.getRoutine(routineId)!!.exercises.single().sets.size)
    }

    @Test fun recordHitsSeeTheWorkoutInProgress(): Unit = runBlocking {
        val (_, routineId) = routineWithBench()
        val w1 = repo.startWorkout(routineId); doAll(w1); repo.finishWorkout(w1)
        val w2 = repo.startWorkout(routineId)
        val set = repo.getWorkout(w2)!!.ordered.single().orderedSets[1]
        repo.updateSet(set.copy(weight = 150.0, done = true))
        val hits = repo.recordHits(repo.getWorkout(w2)!!)
        assertTrue(hits.any { it.setId == set.id && it.type == com.workoutlog.app.data.PrType.WEIGHT })
    }

    @Test fun saveWorkoutAsRoutineKeepsOnlyWhatWasDone(): Unit = runBlocking {
        val (bench, routineId) = routineWithBench()
        val curl = repo.saveExercise(Exercise(name = "Curl"))
        val w = repo.startWorkout(routineId)
        repo.addExercisesToWorkout(w, listOf(curl))
        val benchSets = repo.getWorkout(w)!!.ordered.first().orderedSets
        benchSets.take(2).forEach { repo.updateSet(it.copy(done = true, weight = 140.0)) }
        repo.finishWorkout(w) // curl had no done sets, so it is dropped

        val id = repo.saveWorkoutAsRoutine(w, "Push Day copy")
        val r = repo.getRoutine(id)!!
        assertEquals("Push Day copy", r.routine.name)
        assertEquals(listOf(bench), r.ordered.map { it.exercise.id })
        assertEquals(listOf(140.0, 140.0), r.ordered.single().sets.sortedBy { it.position }.map { it.weight })
    }

    @Test fun notesAreSharedThroughTheExercise(): Unit = runBlocking {
        val (bench, routineId) = routineWithBench()
        val w = repo.startWorkout(routineId)
        repo.setNotes(bench, "Seat on notch 4")
        assertEquals("Seat on notch 4", repo.getWorkout(w)!!.ordered.single().exercise.notes)
        assertEquals("Seat on notch 4", repo.getRoutine(routineId)!!.exercises.single().exercise.notes)
    }

    @Test fun deletedExerciseKeepsHistory(): Unit = runBlocking {
        val (bench, routineId) = routineWithBench()
        val w = repo.startWorkout(routineId); doAll(w); repo.finishWorkout(w)
        repo.deleteExercise(bench)
        assertTrue(repo.getRoutine(routineId)!!.exercises.isEmpty())
        assertEquals(3, repo.getWorkout(w)!!.exercises.single().sets.size)
    }
}
