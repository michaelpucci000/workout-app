package com.workoutlog.app.timer

import android.app.Notification
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.workoutlog.app.MainActivity
import com.workoutlog.app.R
import com.workoutlog.app.WorkoutApp
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/** Foreground service that shows the ongoing countdown while resting. */
class RestTimerService : LifecycleService() {
    private var watcher: Job? = null

    override fun onCreate() {
        super.onCreate()
        running = true
    }

    override fun onDestroy() {
        running = false
        super.onDestroy()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        val timer = (application as WorkoutApp).restTimer
        val state = timer.state.value
        // startForeground must always be called after startForegroundService.
        ServiceCompat.startForeground(
            this, NOTIFICATION_ID, build(state),
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0,
        )
        if (state == null) {
            stopSelf()
            return START_NOT_STICKY
        }
        watcher?.cancel()
        watcher = lifecycleScope.launch {
            timer.state.collectLatest { s ->
                if (s == null) {
                    stopSelf()
                    return@collectLatest
                }
                try {
                    NotificationManagerCompat.from(this@RestTimerService).notify(NOTIFICATION_ID, build(s))
                } catch (_: SecurityException) { }
                // Backup in case the alarm is delayed: finish from here too.
                delay(s.remainingMs() + 1500)
                timer.complete(expectedEndAt = s.endAt)
            }
        }
        return START_NOT_STICKY
    }

    private fun action(action: String, code: Int) = PendingIntent.getBroadcast(
        this, code, Intent(this, RestTimerReceiver::class.java).setAction(action),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun build(state: RestState?): Notification {
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, RestTimer.CHANNEL_ONGOING)
            .setSmallIcon(R.drawable.ic_stat_timer)
            .setContentTitle("Resting")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(open)
            .apply {
                if (state != null) {
                    setWhen(state.endAt)
                    setShowWhen(true)
                    setUsesChronometer(true)
                    setChronometerCountDown(true)
                }
            }
            .addAction(0, "-15s", action(RestTimerReceiver.ACTION_MINUS, 10))
            .addAction(0, "+15s", action(RestTimerReceiver.ACTION_PLUS, 11))
            .addAction(0, "Skip", action(RestTimerReceiver.ACTION_SKIP, 12))
            .build()
    }

    companion object {
        const val NOTIFICATION_ID = 1

        /** True while the service exists in this process. */
        @Volatile var running = false
            private set
    }
}
