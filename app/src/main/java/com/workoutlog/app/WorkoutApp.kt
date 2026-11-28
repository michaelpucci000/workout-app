package com.workoutlog.app

import android.app.Application
import com.workoutlog.app.data.AppDatabase
import com.workoutlog.app.data.BackupManager
import com.workoutlog.app.data.HevyImporter
import com.workoutlog.app.data.Repository
import com.workoutlog.app.data.SettingsRepository
import com.workoutlog.app.timer.RestSound
import com.workoutlog.app.timer.RestTimer
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

class WorkoutApp : Application() {
    lateinit var repository: Repository
        private set
    lateinit var settings: SettingsRepository
        private set
    lateinit var restTimer: RestTimer
        private set
    lateinit var hevyImporter: HevyImporter
        private set
    lateinit var backup: BackupManager
        private set
    lateinit var db: AppDatabase
        private set

    override fun onCreate() {
        super.onCreate()
        settings = SettingsRepository(this)
        db = AppDatabase.create(this)
        repository = Repository(db, settings)
        hevyImporter = HevyImporter(db)
        backup = BackupManager(this) { db }
        createHevyRoutinesOnce()
        restTimer = RestTimer(this) {
            // Read at the moment the timer ends; DataStore reads are fast and local.
            val name = runBlocking { withTimeoutOrNull(500) { settings.current().restSound } }
            RestSound.from(name)
        }
    }

    /** One-time setup: routines from my last three Hevy workouts (see Repository). */
    private fun createHevyRoutinesOnce() {
        val prefs = getSharedPreferences("one_time", MODE_PRIVATE)
        if (prefs.getBoolean("hevy_routines_v1", false)) return
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
            val made = runCatching { repository.createRoutinesFromHevyWorkouts() }.getOrDefault(emptyList())
            // Only mark it done once the Hevy workouts were there to copy.
            if (made.isNotEmpty()) prefs.edit().putBoolean("hevy_routines_v1", true).apply()
        }
    }

    /** Relaunches the app, used after restoring a backup so everything reloads from the new data. */
    fun restart() {
        val intent = packageManager.getLaunchIntentForPackage(packageName)!!
            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK)
        startActivity(intent)
        Runtime.getRuntime().exit(0)
    }
}
