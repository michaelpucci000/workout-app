package com.workoutlog.app

import android.app.Application
import com.workoutlog.app.data.AppDatabase
import com.workoutlog.app.data.HevyImporter
import com.workoutlog.app.data.Repository
import com.workoutlog.app.data.SettingsRepository
import com.workoutlog.app.timer.RestTimer

class WorkoutApp : Application() {
    lateinit var repository: Repository
        private set
    lateinit var settings: SettingsRepository
        private set
    lateinit var restTimer: RestTimer
        private set
    lateinit var hevyImporter: HevyImporter
        private set

    override fun onCreate() {
        super.onCreate()
        settings = SettingsRepository(this)
        val db = AppDatabase.create(this)
        repository = Repository(db, settings)
        hevyImporter = HevyImporter(db)
        restTimer = RestTimer(this)
    }
}
