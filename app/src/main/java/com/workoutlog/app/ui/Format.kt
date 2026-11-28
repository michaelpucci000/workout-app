package com.workoutlog.app.ui

import com.workoutlog.app.data.ExerciseType
import com.workoutlog.app.data.WorkoutSet
import java.text.DecimalFormat

private val numberFormat = DecimalFormat("#,##0.##")

fun fmtNum(v: Double?): String = v?.let { numberFormat.format(it) } ?: ""

fun fmtDuration(totalSeconds: Int?): String {
    if (totalSeconds == null) return ""
    val h = totalSeconds / 3600
    val m = (totalSeconds % 3600) / 60
    val s = totalSeconds % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

fun fmtElapsed(ms: Long): String = fmtDuration((ms / 1000).toInt())

fun fmtRest(seconds: Int): String =
    if (seconds % 60 == 0) "${seconds / 60}:00" else "%d:%02d".format(seconds / 60, seconds % 60)

/** Parses "1:30", "90" or "1:02:03" into seconds. */
fun parseDuration(text: String): Int? {
    val parts = text.trim().split(":").filter { it.isNotEmpty() }
    if (parts.isEmpty()) return null
    val nums = parts.map { it.toIntOrNull() ?: return null }
    return nums.fold(0) { acc, n -> acc * 60 + n }
}

/** "185 x 8", "x 12", "-40 x 8", "1:30", "1.5 mi · 12:00". */
fun describeSet(type: ExerciseType, s: WorkoutSet): String = when (type) {
    ExerciseType.WEIGHT_REPS -> "${fmtNum(s.weight)} x ${s.reps ?: 0}"
    ExerciseType.BODYWEIGHT_REPS -> "x ${s.reps ?: 0}"
    ExerciseType.ASSISTED_BODYWEIGHT -> "-${fmtNum(s.weight)} x ${s.reps ?: 0}"
    ExerciseType.DURATION -> fmtDuration(s.durationSec ?: 0)
    ExerciseType.DISTANCE_TIME -> "${fmtNum(s.distance)} mi · ${fmtDuration(s.durationSec ?: 0)}"
}

private val zone get() = java.time.ZoneId.systemDefault()
private fun local(ms: Long) = java.time.Instant.ofEpochMilli(ms).atZone(zone)
private fun pattern(p: String) = java.time.format.DateTimeFormatter.ofPattern(p, java.util.Locale.getDefault())

/** "Mon, Nov 24, 2026 · 7:17 AM" */
fun fmtDateTime(ms: Long): String = local(ms).format(pattern("EEE, MMM d, yyyy · h:mm a"))

/** "Monday, Nov 24" (adds the year when it isn't this year). */
fun fmtDayHeader(ms: Long): String {
    val d = local(ms)
    return if (d.year == java.time.LocalDate.now().year) d.format(pattern("EEEE, MMM d")) else d.format(pattern("EEEE, MMM d, yyyy"))
}

/** "Nov 24, 2026" */
fun fmtDate(ms: Long): String = local(ms).format(pattern("MMM d, yyyy"))

/** "Nov 24" or "Nov '24" for chart axes. */
fun fmtShortDate(ms: Long, withYear: Boolean): String = local(ms).format(pattern(if (withYear) "MMM ''yy" else "MMM d"))

fun fmtTime(ms: Long): String = local(ms).format(pattern("h:mm a"))

/** "1h 12m" or "45m" */
fun fmtDurationShort(ms: Long): String {
    val m = (ms / 60000).toInt()
    return if (m >= 60) "${m / 60}h ${m % 60}m" else "${m}m"
}
