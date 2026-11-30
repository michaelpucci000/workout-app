package com.workoutlog.app.data

import androidx.room.withTransaction
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class ImportResult(
    val workouts: Int,
    val skippedDuplicates: Int,
    val sets: Int,
    val newExercises: Int,
)

/**
 * Imports a Hevy "Export workouts" CSV. Each row is one set; rows are grouped into workouts by
 * title + start time, and into exercises by consecutive exercise title. Re-importing the same
 * file skips workouts that already exist (same name and start time).
 */
class HevyImporter(private val db: AppDatabase) {

    private class Row(val cells: Map<String, String>) {
        operator fun get(key: String) = cells[key]?.trim().orEmpty()
        fun num(key: String) = get(key).replace(",", ".").toDoubleOrNull()
    }

    suspend fun import(csvText: String): ImportResult {
        val table = parseCsv(csvText.removePrefix("\uFEFF"))
        require(table.isNotEmpty()) { "The file is empty." }
        val header = table.first().map { it.trim().lowercase() }
        require("exercise_title" in header && "start_time" in header) {
            "This doesn't look like a Hevy workout export (missing exercise_title / start_time columns)."
        }
        val rows = table.drop(1).filter { r -> r.any { it.isNotBlank() } }
            .map { r -> Row(header.zip(r + List((header.size - r.size).coerceAtLeast(0)) { "" }).toMap()) }

        val exerciseDao = db.exerciseDao()
        val workoutDao = db.workoutDao()
        var created = 0
        var imported = 0
        var skipped = 0
        var setCount = 0

        db.withTransaction {
            val byName = exerciseDao.getAll().associateBy { it.name.lowercase() }.toMutableMap()

            // Notes in Hevy live on each workout's exercise; keep the most recent non-empty one.
            val latestNotes = mutableMapOf<String, Pair<Long, String>>()

            val workouts = rows.groupBy { Triple(it["title"], it["start_time"], it["end_time"]) }
            for ((key, wRows) in workouts) {
                val start = parseDate(key.second) ?: continue
                val name = key.first.ifBlank { "Workout" }
                if (workoutDao.countAt(start, name) > 0) { skipped++; continue }
                val end = parseDate(key.third) ?: start

                val workoutId = workoutDao.insert(
                    Workout(name = name, startedAt = start, finishedAt = maxOf(end, start), notes = wRows.first()["description"])
                )

                // Consecutive runs of the same exercise form one exercise entry.
                val groups = mutableListOf<MutableList<Row>>()
                for (r in wRows) {
                    val last = groups.lastOrNull()
                    val restarted = last != null && (r.num("set_index") ?: 1.0) == 0.0 && last.size > 0
                    if (last == null || last.last()["exercise_title"] != r["exercise_title"] || restarted) groups += mutableListOf(r)
                    else last += r
                }

                val supersetIds = mutableMapOf<String, Int>()
                groups.forEachIndexed { position, sets ->
                    val title = sets.first()["exercise_title"].ifBlank { "Unnamed exercise" }
                    val exercise = byName.getOrPut(title.lowercase()) {
                        created++
                        val e = Exercise(name = title, equipment = guessEquipment(title), type = guessType(title, sets))
                        e.copy(id = exerciseDao.insert(e))
                    }
                    sets.map { it["exercise_notes"] }.lastOrNull { it.isNotBlank() }?.let { note ->
                        val prev = latestNotes[title.lowercase()]
                        if (prev == null || prev.first < start) latestNotes[title.lowercase()] = start to note
                    }
                    val sid = sets.first()["superset_id"]
                    val group = if (sid.isBlank()) null else supersetIds.getOrPut(sid) { supersetIds.size }
                    val weId = workoutDao.insertExercise(
                        WorkoutExercise(workoutId = workoutId, exerciseId = exercise.id, position = position, supersetGroup = group)
                    )
                    workoutDao.insertSets(sets.mapIndexed { i, r ->
                        WorkoutSet(
                            workoutExerciseId = weId,
                            position = i,
                            setType = mapSetType(r["set_type"]),
                            weight = weightLb(r),
                            reps = r.num("reps")?.toInt(),
                            durationSec = r.num("duration_seconds")?.toInt(),
                            distance = distanceMi(r),
                            done = true,
                            completedAt = end,
                        )
                    })
                    setCount += sets.size
                }
                imported++
            }

            // Only fill notes on exercises that don't have any yet; never overwrite mine.
            for ((nameKey, note) in latestNotes) {
                val e = byName[nameKey] ?: continue
                val current = exerciseDao.get(e.id) ?: continue
                if (current.notes.isBlank()) exerciseDao.setNotes(e.id, note.second)
            }
        }
        return ImportResult(imported, skipped, setCount, created)
    }

    private fun weightLb(r: Row): Double? =
        r.num("weight_lbs") ?: r.num("weight_kg")?.let { Math.round(it * 2.20462 * 10) / 10.0 }

    private fun distanceMi(r: Row): Double? =
        r.num("distance_miles") ?: r.num("distance_km")?.let { Math.round(it * 0.621371 * 100) / 100.0 }

    private fun mapSetType(v: String) = when (v.lowercase()) {
        "warmup", "warm_up", "warm-up" -> SetType.WARMUP
        "dropset", "drop_set", "drop" -> SetType.DROP
        "failure" -> SetType.FAILURE
        else -> SetType.NORMAL
    }

    private fun guessType(title: String, sets: List<Row>): ExerciseType {
        val hasWeight = sets.any { weightLb(it) != null }
        val hasReps = sets.any { it.num("reps") != null }
        val hasDistance = sets.any { distanceMi(it) != null }
        val hasDuration = sets.any { it.num("duration_seconds") != null }
        return when {
            hasDistance -> ExerciseType.DISTANCE_TIME
            hasDuration && !hasReps && !hasWeight -> ExerciseType.DURATION
            title.contains("assisted", ignoreCase = true) -> ExerciseType.ASSISTED_BODYWEIGHT
            hasWeight -> ExerciseType.WEIGHT_REPS
            else -> ExerciseType.BODYWEIGHT_REPS
        }
    }

    /** Hevy names often end with the equipment in parentheses, e.g. "Leg Extension (Machine)". */
    private fun guessEquipment(title: String): String {
        val tag = Regex("""\(([^)]+)\)\s*$""").find(title)?.groupValues?.get(1)?.lowercase() ?: return ""
        return when {
            "smith" in tag -> "Smith machine"
            "barbell" in tag -> "Barbell"
            "dumbbell" in tag -> "Dumbbell"
            "machine" in tag -> "Machine"
            "cable" in tag -> "Cable"
            "kettlebell" in tag -> "Kettlebell"
            "band" in tag -> "Band"
            "plate" in tag -> "Plate"
            "bodyweight" in tag -> "Bodyweight"
            else -> ""
        }
    }

    companion object {
        private val formats = listOf(
            DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale.ENGLISH),
            DateTimeFormatter.ofPattern("d MMM yyyy, H:mm", Locale.ENGLISH),
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", Locale.ENGLISH),
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.ENGLISH),
            DateTimeFormatter.ISO_LOCAL_DATE_TIME,
        )

        fun parseDate(text: String): Long? {
            val t = text.trim()
            if (t.isEmpty()) return null
            for (f in formats) {
                runCatching { return LocalDateTime.parse(t, f).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli() }
            }
            return null
        }

        /** RFC 4180 CSV: quoted fields, doubled quotes, newlines inside quotes. */
        fun parseCsv(text: String): List<List<String>> {
            val rows = mutableListOf<List<String>>()
            var row = mutableListOf<String>()
            val cell = StringBuilder()
            var quoted = false
            var i = 0
            while (i < text.length) {
                val c = text[i]
                if (quoted) {
                    if (c == '"') {
                        if (i + 1 < text.length && text[i + 1] == '"') { cell.append('"'); i++ } else quoted = false
                    } else cell.append(c)
                } else when (c) {
                    '"' -> quoted = true
                    ',' -> { row += cell.toString(); cell.clear() }
                    '\r' -> {}
                    '\n' -> { row += cell.toString(); cell.clear(); rows += row; row = mutableListOf() }
                    else -> cell.append(c)
                }
                i++
            }
            if (cell.isNotEmpty() || row.isNotEmpty()) { row += cell.toString(); rows += row }
            return rows
        }
    }
}
