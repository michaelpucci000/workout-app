package com.workoutlog.app.data

import java.io.Writer
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Writes every finished workout as one row per set, in the same columns as a Hevy export, so the
 * file opens in any spreadsheet and can be imported again with "Import from Hevy".
 */
object CsvExport {
    private val header = listOf(
        "title", "start_time", "end_time", "description", "exercise_title", "superset_id",
        "exercise_notes", "set_index", "set_type", "weight_lbs", "reps", "distance_miles", "duration_seconds", "rpe",
    )
    private val date = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale.ENGLISH)

    private fun q(v: String) = "\"" + v.replace("\"", "\"\"") + "\""
    private fun num(v: Double?) = v?.let { if (it % 1.0 == 0.0) it.toLong().toString() else it.toString() } ?: ""
    private fun time(ms: Long) = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).format(date)

    private fun setType(t: SetType) = when (t) {
        SetType.WARMUP -> "warmup"
        SetType.NORMAL -> "normal"
        SetType.DROP -> "dropset"
        SetType.FAILURE -> "failure"
    }

    /** Returns the number of set rows written. */
    fun write(workouts: List<WorkoutFull>, out: Writer): Int {
        var rows = 0
        out.write(header.joinToString(",") { q(it) } + "\n")
        for (w in workouts.sortedByDescending { it.workout.startedAt }) {
            val wk = w.workout
            for (we in w.ordered) {
                for ((i, s) in we.orderedSets.filter { it.done }.withIndex()) {
                    out.write(
                        listOf(
                            q(wk.name), q(time(wk.startedAt)), q(time(wk.finishedAt ?: wk.startedAt)), q(wk.notes),
                            q(we.exercise.name), we.workoutExercise.supersetGroup?.toString() ?: "", q(we.exercise.notes),
                            i.toString(), q(setType(s.setType)), num(s.weight), s.reps?.toString() ?: "",
                            num(s.distance), s.durationSec?.toString() ?: "", "",
                        ).joinToString(",") + "\n"
                    )
                    rows++
                }
            }
        }
        out.flush()
        return rows
    }
}
