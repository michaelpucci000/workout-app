package com.workoutlog.app

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.workoutlog.app.data.AppDatabase
import com.workoutlog.app.data.Exercise
import com.workoutlog.app.data.ExerciseType
import com.workoutlog.app.data.HevyImporter
import com.workoutlog.app.data.Repository
import com.workoutlog.app.data.SetType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class HevyImportTest {
    private lateinit var db: AppDatabase
    private lateinit var repo: Repository

    private val sample = """
        "title","start_time","end_time","description","exercise_title","superset_id","exercise_notes","set_index","set_type","weight_lbs","reps","distance_miles","duration_seconds","rpe"
        "Legs","24 Nov 2026, 07:17","24 Nov 2026, 08:01","","Leg Extension (Machine)",,"",0,"warmup",90,12,,,
        "Legs","24 Nov 2026, 07:17","24 Nov 2026, 08:01","","Leg Extension (Machine)",,"",1,"normal",180,12,,,
        "Legs","24 Nov 2026, 07:17","24 Nov 2026, 08:01","","Hanging Leg Raise",,"",0,"normal",,15,,,
        "Chest / Tri","4 Sep 2026, 06:49","4 Sep 2026, 07:30","","Cable Fly Crossovers",,"Notch below 8",0,"normal",40,12,,,
        "Chest / Tri","4 Sep 2026, 06:49","4 Sep 2026, 07:30","","Cable Fly Crossovers",,"",1,"failure",40,"10",,,
        "Chest / Tri","4 Sep 2026, 06:49","4 Sep 2026, 07:30","","Bench Press (Barbell)",,"",0,"normal",185,8,,,
    """.trimIndent()

    @Before fun setUp() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(ctx, AppDatabase::class.java).allowMainThreadQueries().build()
        repo = Repository(db, (ctx as WorkoutApp).settings)
    }

    @After fun tearDown() = db.close()

    @Test fun importsWorkoutsExercisesAndSkipsDuplicates(): Unit = runBlocking {
        // An exercise I already made is reused, not duplicated.
        val mine = repo.saveExercise(Exercise(name = "Bench Press (Barbell)", notes = "Feet planted"))
        val importer = HevyImporter(db)

        val r = importer.import(sample)
        assertEquals(2, r.workouts)
        assertEquals(6, r.sets)
        assertEquals(3, r.newExercises)

        val exercises = db.exerciseDao().getAll().associateBy { it.name }
        assertEquals(ExerciseType.BODYWEIGHT_REPS, exercises["Hanging Leg Raise"]!!.type)
        assertEquals("Machine", exercises["Leg Extension (Machine)"]!!.equipment)
        assertEquals("Notch below 8", exercises["Cable Fly Crossovers"]!!.notes)
        assertEquals("Feet planted", exercises["Bench Press (Barbell)"]!!.notes)

        val legSets = repo.lastSets(exercises["Leg Extension (Machine)"]!!.id, -1)
        assertEquals(listOf(SetType.WARMUP, SetType.NORMAL), legSets.map { it.setType })
        assertEquals(listOf(90.0, 180.0), legSets.map { it.weight })
        assertEquals(listOf(8), repo.lastSets(mine, -1).map { it.reps })

        // Running it again changes nothing.
        val again = importer.import(sample)
        assertEquals(0, again.workouts)
        assertEquals(2, again.skippedDuplicates)
    }

    @Test fun createsRoutinesFromTheLastThreeHevyWorkouts(): Unit = runBlocking {
        val h = "\"title\",\"start_time\",\"end_time\",\"description\",\"exercise_title\",\"superset_id\",\"exercise_notes\",\"set_index\",\"set_type\",\"weight_lbs\",\"reps\",\"distance_miles\",\"duration_seconds\",\"rpe\""
        fun row(t: String, s: String, e: String, ex: String, i: Int, w: String, r: Int) =
            "\"$t\",\"$s\",\"$e\",\"\",\"$ex\",,\"\",$i,\"normal\",$w,$r,,,"
        val csv = listOf(
            h,
            row("Legs / Shoulders", "24 Nov 2026, 07:17", "24 Nov 2026, 08:01", "Leg Press Horizontal (Machine)", 0, "230", 12),
            row("Legs / Shoulders", "24 Nov 2026, 07:17", "24 Nov 2026, 08:01", "Leg Press Horizontal (Machine)", 1, "230", 12),
            row("Chest / Tri", "23 Nov 2026, 06:53", "23 Nov 2026, 07:40", "Chest Press (Machine)", 0, "60", 10),
            row("Back / Bi", "22 Nov 2026, 16:46", "22 Nov 2026, 17:30", "Pull Up", 0, "", 8),
            row("Back / Bi", "22 Nov 2026, 16:46", "22 Nov 2026, 17:30", "Face Pull", 0, "120", 10),
            // An older Back / Bi workout with a different exercise must not leak in.
            row("Back / Bi", "18 Nov 2026, 16:40", "18 Nov 2026, 17:20", "Lat Pulldown", 0, "100", 10),
        ).joinToString("\n")
        HevyImporter(db).import(csv)

        val made = repo.createRoutinesFromHevyWorkouts()
        assertEquals(listOf("Legs / Shoulders", "Chest / Tri", "Back / Bi"), made)
        val byName = repo.observeRoutines().first().associateBy { it.routine.name }
        assertEquals(listOf("Pull Up", "Face Pull"), byName["Back / Bi"]!!.ordered.map { it.exercise.name })
        assertEquals(2, byName["Legs / Shoulders"]!!.ordered.single().sets.size)
    }

    /** Runs against a real export when -Dhevy.file=/path is given; skipped otherwise. */
    @Test fun importsRealFileIfProvided(): Unit = runBlocking {
        val path = System.getProperty("hevy.file") ?: return@runBlocking
        val r = HevyImporter(db).import(File(path).readText())
        println("REAL IMPORT: $r")
        val ex = db.exerciseDao().getAll()
        println("REAL EXERCISES: " + ex.joinToString { "${it.name} [${it.type}, ${it.equipment}]" })
    }
}
