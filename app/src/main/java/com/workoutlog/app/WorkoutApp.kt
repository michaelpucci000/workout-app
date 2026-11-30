package com.workoutlog.app

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.workoutlog.app.data.AppDatabase
import com.workoutlog.app.data.BackupManager
import com.workoutlog.app.data.HevyImporter
import com.workoutlog.app.data.Repository
import com.workoutlog.app.data.SettingsRepository
import com.workoutlog.app.timer.RestSound
import com.workoutlog.app.timer.RestTimer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import java.io.InputStream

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

    /** Work that must finish even if the screen that started it goes away. */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** True once a restore has replaced the data; the app must restart before using the database again. */
    var restartPending by mutableStateOf(false)
        private set

    /** The chosen rest sound, kept current so the timer never waits on a settings read. */
    @Volatile private var restSoundName: String? = null

    override fun onCreate() {
        super.onCreate()
        settings = SettingsRepository(this)
        db = AppDatabase.create(this)
        repository = Repository(db, settings)
        hevyImporter = HevyImporter(db)
        backup = BackupManager(this) { db }
        createHevyRoutinesOnce()
        appScope.launch { settings.settings.collect { restSoundName = it.restSound } }
        restTimer = RestTimer(this) {
            // Only right after a cold start (woken by the alarm) can the setting still be unread.
            RestSound.from(restSoundName ?: runBlocking { withTimeoutOrNull(500) { settings.current().restSound } })
        }
    }

    /**
     * Replaces all data with a backup. Runs in [appScope], so a rotation can't cancel it halfway;
     * afterwards [restartPending] is set and the app must be restarted.
     */
    suspend fun restore(open: suspend () -> InputStream) = appScope.async(Dispatchers.IO) {
        open().use { backup.restore(it) }
        restartPending = true
    }.await()

    /** One-time setup: routines from my last three Hevy workouts (see Repository). */
    private fun createHevyRoutinesOnce() {
        val prefs = getSharedPreferences("one_time", MODE_PRIVATE)
        if (prefs.getBoolean("hevy_routines_v1", false)) return
        appScope.launch(Dispatchers.IO) {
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
