package com.workoutlog.app.data

enum class PrType(val label: String) {
    WEIGHT("Heaviest weight"),
    E1RM("Best est. 1RM"),
    VOLUME("Best set volume"),
    REPS_AT_WEIGHT("Most reps at this weight"),
    MAX_REPS("Most reps"),
    LEAST_ASSIST("Least assistance"),
    DURATION("Longest duration"),
    DISTANCE("Longest distance"),
}

/** Estimated one-rep max (Epley). One rep is the weight itself. */
fun e1rm(weight: Double, reps: Int): Double = if (reps <= 1) weight else weight * (1 + reps / 30.0)

/** Which record types count for an exercise type. */
fun prTypesFor(type: ExerciseType): List<PrType> = when (type) {
    ExerciseType.WEIGHT_REPS -> listOf(PrType.WEIGHT, PrType.E1RM, PrType.VOLUME, PrType.REPS_AT_WEIGHT)
    ExerciseType.BODYWEIGHT_REPS -> listOf(PrType.MAX_REPS)
    ExerciseType.ASSISTED_BODYWEIGHT -> listOf(PrType.LEAST_ASSIST, PrType.MAX_REPS, PrType.REPS_AT_WEIGHT)
    ExerciseType.DURATION -> listOf(PrType.DURATION)
    ExerciseType.DISTANCE_TIME -> listOf(PrType.DISTANCE, PrType.DURATION)
}

/** A set that is eligible to count toward records: done, not a warm-up. */
fun countsForRecords(s: WorkoutSet) = s.done && s.setType != SetType.WARMUP

/** One input row for the record sweep. */
data class RecordSet(val exerciseId: Long, val type: ExerciseType, val workoutId: Long, val startedAt: Long, val set: WorkoutSet)

data class PrHit(val setId: Long, val workoutId: Long, val exerciseId: Long, val type: PrType, val set: WorkoutSet)

/**
 * Walks every workout in date order and marks the sets that set a new record at that time.
 * Within one workout only the best set per record type is marked. Ties don't count, and the
 * first time an exercise is ever done sets the baseline without counting as a PR.
 */
object RecordEngine {
    private fun value(type: PrType, s: WorkoutSet): Double? {
        val w = s.weight
        val r = s.reps
        return when (type) {
            PrType.WEIGHT -> w?.takeIf { (r ?: 0) > 0 }
            PrType.E1RM -> if (w != null && r != null && r > 0) e1rm(w, r) else null
            PrType.VOLUME -> if (w != null && r != null && r > 0) w * r else null
            PrType.MAX_REPS -> r?.toDouble()?.takeIf { it > 0 }
            PrType.LEAST_ASSIST -> w?.takeIf { (r ?: 0) > 0 }?.let { -it } // lower assist is better
            PrType.DURATION -> s.durationSec?.toDouble()?.takeIf { it > 0 }
            PrType.DISTANCE -> s.distance?.takeIf { it > 0 }
            PrType.REPS_AT_WEIGHT -> null // handled separately
        }
    }

    fun sweep(rows: List<RecordSet>): List<PrHit> {
        val hits = mutableListOf<PrHit>()
        for ((exerciseId, exRows) in rows.groupBy { it.exerciseId }) {
            val best = mutableMapOf<PrType, Double>()
            val repsAtWeight = mutableMapOf<Double, Int>()
            val byWorkout = exRows.groupBy { it.workoutId }.values.sortedBy { it.first().startedAt }
            for (wRows in byWorkout) {
                val sets = wRows.filter { countsForRecords(it.set) }
                if (sets.isEmpty()) continue
                val type = sets.first().type
                for (pr in prTypesFor(type)) {
                    if (pr == PrType.REPS_AT_WEIGHT) continue
                    val top = sets.mapNotNull { r -> value(pr, r.set)?.let { r to it } }.maxByOrNull { it.second } ?: continue
                    val prev = best[pr]
                    if (prev != null && top.second > prev + 1e-9) hits += PrHit(top.first.set.id, top.first.workoutId, exerciseId, pr, top.first.set)
                    if (prev == null || top.second > prev) best[pr] = top.second
                }
                if (PrType.REPS_AT_WEIGHT in prTypesFor(type)) {
                    val topAtWeight = sets.filter { it.set.weight != null && (it.set.reps ?: 0) > 0 }
                        .groupBy { it.set.weight!! }
                        .mapValues { (_, v) -> v.maxBy { it.set.reps!! } }
                    for ((w, r) in topAtWeight) {
                        val prev = repsAtWeight[w]
                        val reps = r.set.reps!!
                        // Skip when this set already counts as a heavier-weight PR, to avoid double celebrations.
                        val already = hits.any { it.setId == r.set.id }
                        if (prev != null && reps > prev && !already) hits += PrHit(r.set.id, r.workoutId, exerciseId, PrType.REPS_AT_WEIGHT, r.set)
                        if (prev == null || reps > prev) repsAtWeight[w] = reps
                    }
                }
            }
        }
        return hits
    }
}

/** All-time bests for the Records tab. */
data class ExerciseRecords(
    val heaviest: HistorySet?,
    val bestE1rm: Pair<HistorySet, Double>?,
    val bestVolume: HistorySet?,
    val maxReps: HistorySet?,
    val leastAssist: HistorySet?,
    val longestDuration: HistorySet?,
    val longestDistance: HistorySet?,
    /** Weight to the best reps ever done at it, heaviest first. */
    val repsByWeight: List<Pair<Double, HistorySet>>,
) {
    companion object {
        fun from(rows: List<HistorySet>): ExerciseRecords {
            val sets = rows.filter { countsForRecords(it.set) }
            val weighted = sets.filter { it.set.weight != null && (it.set.reps ?: 0) > 0 }
            return ExerciseRecords(
                heaviest = weighted.maxByOrNull { it.set.weight!! },
                bestE1rm = weighted.map { it to e1rm(it.set.weight!!, it.set.reps!!) }.maxByOrNull { it.second },
                bestVolume = weighted.maxByOrNull { it.set.weight!! * it.set.reps!! },
                maxReps = sets.filter { (it.set.reps ?: 0) > 0 }.maxByOrNull { it.set.reps!! },
                leastAssist = weighted.minByOrNull { it.set.weight!! },
                longestDuration = sets.filter { (it.set.durationSec ?: 0) > 0 }.maxByOrNull { it.set.durationSec!! },
                longestDistance = sets.filter { (it.set.distance ?: 0.0) > 0 }.maxByOrNull { it.set.distance!! },
                repsByWeight = weighted.groupBy { it.set.weight!! }
                    .map { (w, v) -> w to v.maxBy { it.set.reps!! } }
                    .sortedByDescending { it.first },
            )
        }
    }
}

/** One point per workout for the progress charts. */
data class SessionStats(
    val workoutId: Long,
    val date: Long,
    val heaviest: Double?,
    /** Lightest weight; for assisted exercises the least assistance, which is the best. */
    val lightest: Double?,
    val e1rm: Double?,
    val volume: Double,
    val bestSetVolume: Double?,
    val maxReps: Int?,
    val duration: Int?,
    val distance: Double?,
)

fun sessionStats(rows: List<HistorySet>): List<SessionStats> =
    rows.groupBy { it.workoutId }.values.map { w ->
        val sets = w.filter { countsForRecords(it.set) }.map { it.set }
        val weighted = sets.filter { it.weight != null && (it.reps ?: 0) > 0 }
        SessionStats(
            workoutId = w.first().workoutId,
            date = w.first().startedAt,
            heaviest = weighted.maxOfOrNull { it.weight!! },
            lightest = weighted.minOfOrNull { it.weight!! },
            e1rm = weighted.maxOfOrNull { e1rm(it.weight!!, it.reps!!) },
            volume = weighted.sumOf { it.weight!! * it.reps!! },
            bestSetVolume = weighted.maxOfOrNull { it.weight!! * it.reps!! },
            maxReps = sets.mapNotNull { it.reps }.maxOrNull(),
            duration = sets.mapNotNull { it.durationSec }.maxOrNull(),
            distance = sets.mapNotNull { it.distance }.maxOrNull(),
        )
    }.sortedBy { it.date }
