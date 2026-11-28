package com.workoutlog.app.timer

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.workoutlog.app.WorkoutApp

/** Handles the finish alarm and the -15 / +15 / Skip buttons on the notification. */
class RestTimerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val timer = (context.applicationContext as WorkoutApp).restTimer
        when (intent.action) {
            ACTION_DONE -> timer.complete()
            ACTION_MINUS -> timer.adjust(-15)
            ACTION_PLUS -> timer.adjust(15)
            ACTION_SKIP -> timer.skip()
        }
    }

    companion object {
        const val ACTION_DONE = "com.workoutlog.app.REST_DONE"
        const val ACTION_MINUS = "com.workoutlog.app.REST_MINUS"
        const val ACTION_PLUS = "com.workoutlog.app.REST_PLUS"
        const val ACTION_SKIP = "com.workoutlog.app.REST_SKIP"
    }
}
