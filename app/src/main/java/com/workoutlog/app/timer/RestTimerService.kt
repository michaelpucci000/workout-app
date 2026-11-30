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
                // Redraw once a second so the progress bar drains in step with the countdown.
                // The chronometer ticks on its own; this keeps the bar (and any OEM pill that
                // reads the text instead of the chronometer) current, including on the lock screen.
                while (true) {
                    val remaining = s.remainingMs()
                    if (remaining <= 0) break
                    try {
                        NotificationManagerCompat.from(this@RestTimerService).notify(NOTIFICATION_ID, build(s))
                    } catch (_: SecurityException) { }
                    // Wake just after the next whole-second boundary so the bar and the clock
                    // change together.
                    delay(remaining % 1000 + 20)
                }
                // Backup in case the alarm is delayed: finish from here too.
                delay(1500)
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
        val open = RestTimer.openAppIntent(this, 0)
        return NotificationCompat.Builder(this, RestTimer.CHANNEL_ONGOING)
            .setSmallIcon(R.drawable.ic_stat_timer)
            .setContentTitle("Resting")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setContentIntent(open)
            // Show the full countdown on a secure lock screen too; it holds nothing private.
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .apply {
                if (state != null) {
                    val remainingMs = state.remainingMs()
                    setWhen(state.endAt)
                    setShowWhen(true)
                    setUsesChronometer(true)
                    setChronometerCountDown(true)
                    setContentText("${formatClock(remainingMs)} left")
                    // Android 16+: ask to be shown as a Live Update (status bar chip, lock screen).
                    setRequestPromotedOngoing(true)
                    setShortCriticalText(formatClock(remainingMs))
                    val left = progressLeft(remainingMs)
                    val max = progressMax(state, left)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
                        // Live Update style: one segment the length of the rest, drained as time passes.
                        setStyle(
                            NotificationCompat.ProgressStyle()
                                .setProgressSegments(listOf(NotificationCompat.ProgressStyle.Segment(max)))
                                .setProgress(left)
                        )
                    } else {
                        // Plain bar that empties from full to zero.
                        setProgress(max, left, false)
                    }
                }
            }
            .addAction(0, "-15s", action(RestTimerReceiver.ACTION_MINUS, 10))
            .addAction(0, "+15s", action(RestTimerReceiver.ACTION_PLUS, 11))
            .addAction(0, "Skip", action(RestTimerReceiver.ACTION_SKIP, 12))
            .build()
    }

    companion object {
        const val NOTIFICATION_ID = 1

        /** Bar length in seconds: the rest total, or the time left if +15s pushed it past that. */
        internal fun progressMax(state: RestState, left: Int): Int = maxOf(state.totalSeconds, left, 1)

        /** Whole seconds left, rounded up so the bar is full at the start and empty at zero. */
        internal fun progressLeft(remainingMs: Long): Int =
            ((remainingMs + 999) / 1000).toInt()

        /** "m:ss" for the time left, rounded up to match the countdown. */
        internal fun formatClock(remainingMs: Long): String {
            val secs = (remainingMs + 999) / 1000
            return "${secs / 60}:${(secs % 60).toString().padStart(2, '0')}"
        }

        /** True while the service exists in this process. */
        @Volatile var running = false
            private set
    }
}
