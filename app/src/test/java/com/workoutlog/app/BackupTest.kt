package com.workoutlog.app

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.workoutlog.app.data.AppDatabase
import com.workoutlog.app.data.BackupManager
import com.workoutlog.app.data.CsvExport
import com.workoutlog.app.data.Exercise
import com.workoutlog.app.data.HevyImporter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.StringWriter
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(AndroidJUnit4::class)
class BackupTest {
    private val app get() = ApplicationProvider.getApplicationContext<WorkoutApp>()

    @Test fun backupRoundTripRestoresDataAndPhotos(): Unit = runBlocking {
        val photo = File(app.filesDir, "photos").apply { mkdirs() }.let { File(it, "bench.jpg") }
        photo.writeBytes(byteArrayOf(1, 2, 3))
        val repo = app.repository
        val bench = repo.saveExercise(Exercise(name = "Bench Press", notes = "Grip wide", photoPath = photo.absolutePath))
        val w = repo.startWorkout(null)
        repo.addExercisesToWorkout(w, listOf(bench))
        val set = repo.getWorkout(w)!!.ordered.single().orderedSets.single()
        repo.updateSet(set.copy(weight = 185.0, reps = 8, done = true))
        repo.finishWorkout(w)

        val bytes = ByteArrayOutputStream().also { app.backup.writeZip(it) }.toByteArray()

        // Change things after the backup, then restore.
        repo.saveExercise(Exercise(name = "Added later"))
        photo.delete()
        app.backup.restore(ByteArrayInputStream(bytes))

        val db = AppDatabase.create(app)
        try {
            val exercises = db.exerciseDao().getAll()
            assertEquals(listOf("Bench Press"), exercises.map { it.name })
            assertEquals("Grip wide", exercises.single().notes)
            assertTrue(File(exercises.single().photoPath!!).readBytes().contentEquals(byteArrayOf(1, 2, 3)))
            assertEquals(listOf(185.0), db.workoutDao().lastSetsFor(bench).map { it.weight })
        } finally {
            db.close()
        }
    }

    @Test fun rejectsFilesThatAreNotBackups() {
        val junk = ByteArrayOutputStream().also { out ->
            ZipOutputStream(out).use { it.putNextEntry(ZipEntry("hello.txt")); it.write("hi".toByteArray()); it.closeEntry() }
        }.toByteArray()
        val result = runCatching { app.backup.restore(ByteArrayInputStream(junk)) }
        assertTrue(result.exceptionOrNull() is BackupManager.BadBackup)
        // The app's database is untouched and still usable.
        runBlocking { app.repository.saveExercise(Exercise(name = "Still works")) }
    }

    @Test fun csvExportCanBeImportedAgain(): Unit = runBlocking {
        val repo = app.repository
        val squat = repo.saveExercise(Exercise(name = "Squat (Barbell)"))
        repeat(2) { i ->
            val w = repo.startWorkout(null)
            repo.addExercisesToWorkout(w, listOf(squat))
            val we = repo.getWorkout(w)!!.ordered.single()
            repo.addSet(we)
            repo.getWorkout(w)!!.ordered.single().orderedSets.forEach { repo.updateSet(it.copy(weight = 225.0 + i * 10, reps = 5, done = true)) }
            repo.finishWorkout(w)
            // CSV times are to the minute, like Hevy's; real workouts are days apart.
            val day = 24 * 3600 * 1000L
            repo.setWorkoutTimes(w, System.currentTimeMillis() - (i + 1) * day, System.currentTimeMillis() - (i + 1) * day + 3600_000)
        }
        val csv = StringWriter().also { CsvExport.write(repo.observeFinishedWorkouts().first(), it) }.toString()

        val fresh = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java).allowMainThreadQueries().build()
        try {
            val r = HevyImporter(fresh).import(csv)
            assertEquals(2, r.workouts)
            assertEquals(5, r.sets) // 2 sets, then 2 pre-filled from last time + 1 added
        } finally {
            fresh.close()
        }
    }
}
