package com.workoutlog.app.timer

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.workoutlog.app.MainActivity
import com.workoutlog.app.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class RestState(val endAt: Long, val totalSeconds: Int) {
    fun remainingMs(now: Long = System.currentTimeMillis()) = (endAt - now).coerceAtLeast(0)
}

/**
 * Single source of truth for the rest countdown. The finish is driven by an exact alarm, so it
 * fires with the screen off or the app in the background; a foreground service keeps an ongoing
 * countdown notification visible meanwhile.
 */
class RestTimer(private val context: Context) {
    private val prefs = context.getSharedPreferences("rest_timer", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(load())
    val state: StateFlow<RestState?> = _state.asStateFlow()

    init {
        createChannels(context)
        // Drop a timer that ran out long ago (for example before a reboot). A recently expired
        // one is kept so the pending alarm can still vibrate and notify.
        _state.value?.let { if (System.currentTimeMillis() - it.endAt > 60_000) clear() }
    }

    private fun load(): RestState? {
        val end = prefs.getLong("endAt", 0)
        return if (end > 0) RestState(end, prefs.getInt("total", 0)) else null
    }

    private fun save(s: RestState?) {
        _state.value = s
        prefs.edit().apply {
            if (s == null) clear() else putLong("endAt", s.endAt).putInt("total", s.totalSeconds)
        }.apply()
    }

    fun start(seconds: Int) {
        if (seconds <= 0) return
        set(RestState(System.currentTimeMillis() + seconds * 1000L, seconds))
    }

    fun adjust(deltaSeconds: Int) {
        val s = _state.value ?: return
        val newEnd = s.endAt + deltaSeconds * 1000L
        if (newEnd <= System.currentTimeMillis() + 1000) { skip(); return }
        set(RestState(newEnd, (s.totalSeconds + deltaSeconds).coerceAtLeast(1)))
    }

    fun skip() {
        cancelAlarm()
        clear()
    }

    /** Called by the alarm (or the service as a backup) when the countdown reaches zero. */
    fun complete(expectedEndAt: Long? = null) {
        val s = _state.value ?: return
        if (expectedEndAt != null && expectedEndAt != s.endAt) return
        clear()
        vibrate(context)
        notifyDone()
    }

    private fun set(s: RestState) {
        val wasRunning = _state.value != null
        save(s)
        scheduleAlarm(s.endAt)
        // A running service picks up the new end time from the state flow, so it is only
        // started fresh (always from the foreground UI) when no timer was running.
        if (!wasRunning) {
            try {
                ContextCompat.startForegroundService(context, Intent(context, RestTimerService::class.java))
            } catch (_: IllegalStateException) {
                // Background start not allowed; the alarm still fires at the end.
            }
        }
    }

    private fun clear() {
        save(null)
        context.stopService(Intent(context, RestTimerService::class.java))
        NotificationManagerCompat.from(context).cancel(RestTimerService.NOTIFICATION_ID)
    }

    private fun alarmIntent(): PendingIntent = PendingIntent.getBroadcast(
        context, 0,
        Intent(context, RestTimerReceiver::class.java).setAction(RestTimerReceiver.ACTION_DONE),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun scheduleAlarm(at: Long) {
        val am = context.getSystemService(AlarmManager::class.java)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, alarmIntent())
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, alarmIntent())
            }
        } catch (_: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, alarmIntent())
        }
    }

    private fun cancelAlarm() {
        context.getSystemService(AlarmManager::class.java).cancel(alarmIntent())
    }

    private fun notifyDone() {
        val open = PendingIntent.getActivity(
            context, 1, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(context, CHANNEL_DONE)
            .setSmallIcon(R.drawable.ic_stat_timer)
            .setContentTitle("Rest complete")
            .setContentText("Time for your next set")
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVibrate(VIBRATION)
            .setAutoCancel(true)
            .setTimeoutAfter(60_000)
            .setContentIntent(open)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(DONE_NOTIFICATION_ID, n)
        } catch (_: SecurityException) {
            // Notification permission denied; the vibration above still fires.
        }
    }

    companion object {
        const val CHANNEL_ONGOING = "rest_timer_ongoing"
        const val CHANNEL_DONE = "rest_timer_done"
        const val DONE_NOTIFICATION_ID = 2
        val VIBRATION = longArrayOf(0, 400, 200, 400, 200, 400)

        fun createChannels(context: Context) {
            val nm = context.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ONGOING, "Rest timer countdown", NotificationManager.IMPORTANCE_LOW).apply {
                    setShowBadge(false)
                }
            )
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_DONE, "Rest timer finished", NotificationManager.IMPORTANCE_HIGH).apply {
                    enableVibration(true)
                    vibrationPattern = VIBRATION
                    setSound(
                        android.provider.Settings.System.DEFAULT_NOTIFICATION_URI,
                        AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build(),
                    )
                }
            )
        }

        fun vibrate(context: Context) {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(VibratorManager::class.java).defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Vibrator::class.java)
            }
            vibrator.vibrate(VibrationEffect.createWaveform(VIBRATION, -1))
        }
    }
}
