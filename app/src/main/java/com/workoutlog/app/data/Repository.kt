package com.workoutlog.app.data

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

data class WorkoutSummary(
    val workoutId: Long,
    val name: String,
    val durationMs: Long,
    val volumeLb: Double,
    val sets: Int,
    val exercises: Int,
    val routineId: Long?,
)

class Repository(private val db: AppDatabase, private val settings: SettingsRepository) {
    private val exercises = db.exerciseDao()
    private val routines = db.routineDao()
    private val workouts = db.workoutDao()

    // ---------- Exercises ----------

    fun observeExercises(): Flow<List<Exercise>> = exercises.observeAll()
    fun observeExercise(id: Long): Flow<Exercise?> = exercises.observe(id)
    suspend fun getExercise(id: Long) = exercises.get(id)
    suspend fun saveExercise(e: Exercise): Long =
        if (e.id == 0L) exercises.insert(e) else { exercises.update(e); e.id }
    suspend fun setNotes(exerciseId: Long, notes: String) = exercises.setNotes(exerciseId, notes)
    suspend fun setRest(exerciseId: Long, seconds: Int?) = exercises.setRest(exerciseId, seconds)
    suspend fun deleteExercise(id: Long) = db.withTransaction {
        exercises.softDelete(id)
        exercises.removeFromRoutines(id)
    }

    // ---------- Routines ----------

    fun observeRoutines(): Flow<List<RoutineFull>> = routines.observeAll()
    suspend fun getRoutine(id: Long) = routines.getFull(id)
    suspend fun setMoveUp(routineExerciseId: Long, on: Boolean) = routines.setMoveUp(routineExerciseId, on)
    suspend fun renameRoutine(r: Routine, name: String) = routines.update(r.copy(name = name))
    suspend fun deleteRoutine(id: Long) = routines.delete(id)

    data class DraftSet(
        val setType: SetType = SetType.NORMAL,
        val weight: Double? = null,
        val reps: Int? = null,
        val durationSec: Int? = null,
        val distance: Double? = null,
    )

    data class DraftExercise(
        /** 0 for a new slot. Kept stable so the move-up link from workouts survives edits. */
        val routineExerciseId: Long,
        val exerciseId: Long,
        val supersetGroup: Int?,
        val moveUp: Boolean,
        val sets: List<DraftSet>,
    )

    /** Saves a routine and its ordered exercises, keeping ids of slots that still exist. */
    suspend fun saveRoutine(routineId: Long, name: String, items: List<DraftExercise>): Long =
        db.withTransaction {
            val id = if (routineId == 0L) {
                routines.insert(Routine(name = name, position = routines.nextPosition()))
            } else {
                val existing = routines.getFull(routineId)!!.routine
                routines.update(existing.copy(name = name))
                routineId
            }
            val keep = items.map { it.routineExerciseId }.filter { it != 0L }.toSet()
            routines.exercisesOf(id).filter { it.id !in keep }.forEach { routines.deleteExercise(it.id) }
            items.forEachIndexed { index, d ->
                val re = RoutineExercise(
                    id = d.routineExerciseId, routineId = id, exerciseId = d.exerciseId,
                    position = index, supersetGroup = d.supersetGroup, moveUp = d.moveUp,
                )
                val reId = if (d.routineExerciseId == 0L) routines.insertExercise(re.copy(id = 0))
                else { routines.updateExercise(re); d.routineExerciseId }
                routines.clearSets(reId)
                routines.insertSets(d.sets.mapIndexed { i, s ->
                    RoutineSet(
                        routineExerciseId = reId, position = i, setType = s.setType,
                        weight = s.weight, reps = s.reps, durationSec = s.durationSec, distance = s.distance,
                    )
                })
            }
            id
        }

    /**
     * Makes a new routine from a workout: only the exercises in it, in the same order, with the
     * sets I did (types and values) as the planned sets. Supersets carry over.
     */
    suspend fun saveWorkoutAsRoutine(workoutId: Long, name: String): Long {
        val full = workouts.getFull(workoutId) ?: return 0
        val drafts = full.ordered
            .map { we -> we to we.orderedSets.filter { it.done || full.workout.finishedAt == null } }
            .filter { (_, sets) -> sets.isNotEmpty() }
            .map { (we, sets) ->
                DraftExercise(
                    0, we.exercise.id, we.workoutExercise.supersetGroup, false,
                    sets.map { DraftSet(it.setType, it.weight, it.reps, it.durationSec, it.distance) },
                )
            }
        return saveRoutine(0, name, drafts)
    }

    /**
     * One time only: turns my last three Hevy workouts into routines (only the exercises and sets
     * done that day). Matched by name and start time so test workouts logged here are ignored.
     */
    suspend fun createRoutinesFromHevyWorkouts(): List<String> {
        val zone = java.time.ZoneId.systemDefault()
        val wanted = listOf(
            "Legs / Shoulders" to java.time.LocalDateTime.of(2026, 11, 24, 7, 17),
            "Chest / Tri" to java.time.LocalDateTime.of(2026, 11, 23, 6, 53),
            "Back / Bi" to java.time.LocalDateTime.of(2026, 11, 22, 16, 46),
        )
        val existing = routines.observeAll().first().map { it.routine.name }.toSet()
        val made = mutableListOf<String>()
        for ((name, start) in wanted) {
            val ms = start.atZone(zone).toInstant().toEpochMilli()
            val workout = workouts.observeFinished().first().firstOrNull {
                it.workout.name == name && kotlin.math.abs(it.workout.startedAt - ms) < 60_000
            } ?: continue
            val routineName = if (name in existing) "$name (from Hevy)" else name
            saveWorkoutAsRoutine(workout.workout.id, routineName)
            made += routineName
        }
        return made
    }

    suspend fun duplicateRoutine(routineId: Long): Long {
        val src = routines.getFull(routineId) ?: return 0
        val drafts = src.ordered.map { re ->
            DraftExercise(
                0, re.exercise.id, re.routineExercise.supersetGroup, re.routineExercise.moveUp,
                re.sets.sortedBy { it.position }.map { DraftSet(it.setType, it.weight, it.reps, it.durationSec, it.distance) },
            )
        }
        return saveRoutine(0, "${src.routine.name} (copy)", drafts)
    }

    // ---------- Active workout ----------

    fun observeActiveWorkout(): Flow<Workout?> = workouts.observeActive()
    suspend fun getActiveWorkout() = workouts.getActive()
    fun observeWorkout(id: Long): Flow<WorkoutFull?> = workouts.observeFull(id)
    suspend fun getWorkout(id: Long) = workouts.getFull(id)
    suspend fun lastSets(exerciseId: Long, excludeWorkoutId: Long) = workouts.lastSetsFor(exerciseId, excludeWorkoutId)

    /** Starts a workout. If one is already in progress, that one is returned instead. */
    suspend fun startWorkout(routineId: Long?): Long = db.withTransaction {
        workouts.getActive()?.let { return@withTransaction it.id }
        val routine = routineId?.let { routines.getFull(it) }
        val workoutId = workouts.insert(Workout(name = routine?.routine?.name ?: "Workout", routineId = routine?.routine?.id))
        routine?.ordered?.forEachIndexed { index, re ->
            val weId = workouts.insertExercise(
                WorkoutExercise(
                    workoutId = workoutId, exerciseId = re.exercise.id, position = index,
                    supersetGroup = re.routineExercise.supersetGroup, routineExerciseId = re.routineExercise.id,
                )
            )
            workouts.insertSets(prefillSets(weId, re.exercise.id, workoutId, re.sets.sortedBy { it.position }))
        }
        workoutId
    }

    /**
     * Builds the sets for an exercise: the planned count from the routine, with values copied
     * from the last time this exercise was done (falling back to the routine's planned values).
     */
    private suspend fun prefillSets(
        weId: Long, exerciseId: Long, workoutId: Long, planned: List<RoutineSet>,
    ): List<WorkoutSet> {
        val last = workouts.lastSetsFor(exerciseId, workoutId)
        val count = when {
            planned.isNotEmpty() -> planned.size
            last.isNotEmpty() -> last.size
            else -> 1
        }
        return (0 until count).map { i ->
            val p = planned.getOrNull(i)
            val l = last.getOrNull(i) ?: if (p == null) last.lastOrNull() else null
            WorkoutSet(
                workoutExerciseId = weId, position = i,
                setType = p?.setType ?: l?.setType ?: SetType.NORMAL,
                weight = l?.weight ?: p?.weight,
                reps = l?.reps ?: p?.reps,
                durationSec = l?.durationSec ?: p?.durationSec,
                distance = l?.distance ?: p?.distance,
            )
        }
    }

    /** [done] is used when editing a past workout, where every set counts as done. */
    suspend fun addExercisesToWorkout(workoutId: Long, exerciseIds: List<Long>, done: Boolean = false) = db.withTransaction {
        val workout = workouts.get(workoutId)
        var pos = (workouts.getFull(workoutId)?.exercises?.maxOfOrNull { it.workoutExercise.position } ?: -1) + 1
        exerciseIds.forEach { exId ->
            val weId = workouts.insertExercise(WorkoutExercise(workoutId = workoutId, exerciseId = exId, position = pos++))
            workouts.insertSets(prefillSets(weId, exId, workoutId, emptyList()).map {
                if (done) it.copy(done = true, completedAt = workout?.finishedAt) else it
            })
        }
    }

    /** Removes an exercise; if it came from the routine, remembers that I removed it on purpose. */
    suspend fun removeWorkoutExercise(weId: Long) = db.withTransaction {
        val we = workouts.getExercise(weId) ?: return@withTransaction
        we.routineExerciseId?.let { reId ->
            val w = workouts.get(we.workoutId) ?: return@let
            workouts.update(w.copy(removedRoutineExercises = (w.removedRoutineExerciseIds + reId).joinToString(",")))
        }
        workouts.deleteExercise(weId)
    }

    suspend fun reorderWorkoutExercises(ordered: List<WorkoutExercise>) =
        workouts.updateExercises(ordered.mapIndexed { i, we -> we.copy(position = i) })

    suspend fun setWorkoutSuperset(items: List<WorkoutExercise>) = workouts.updateExercises(items)

    suspend fun addSet(we: WorkoutExerciseFull, done: Boolean = false) = db.withTransaction {
        workouts.addSetDelta(we.workoutExercise.id, 1)
        val sets = we.orderedSets
        val last = sets.lastOrNull()
        workouts.insertSet(
            WorkoutSet(
                workoutExerciseId = we.workoutExercise.id,
                position = (last?.position ?: -1) + 1,
                setType = if (last?.setType == SetType.WARMUP) SetType.NORMAL else last?.setType ?: SetType.NORMAL,
                weight = last?.weight, reps = last?.reps, durationSec = last?.durationSec, distance = last?.distance,
                done = done,
                completedAt = if (done) System.currentTimeMillis() else null,
            )
        )
    }

    suspend fun updateSet(set: WorkoutSet) = workouts.updateSet(set)

    /** Writes only the fields that changed, so quick edits to different cells never clobber each other. */
    suspend fun updateSetValues(
        old: WorkoutSet, weight: Double?, reps: Int?, durationSec: Int?, distance: Double?,
    ) {
        if (weight != old.weight) workouts.setWeight(old.id, weight)
        if (reps != old.reps) workouts.setReps(old.id, reps)
        if (durationSec != old.durationSec) workouts.setDuration(old.id, durationSec)
        if (distance != old.distance) workouts.setDistance(old.id, distance)
    }

    suspend fun setSetType(setId: Long, type: SetType) = workouts.setSetType(setId, type)

    /**
     * Marks a set done or not done, reading the latest values first. When checking a set that is
     * still empty in the database, [fillIfEmpty] (last time's set) supplies its values. Emptiness is
     * judged here, not from the screen, so a value typed just before the tap is never overwritten.
     */
    suspend fun setDone(
        setId: Long, done: Boolean, type: ExerciseType = ExerciseType.WEIGHT_REPS, fillIfEmpty: WorkoutSet? = null,
    ): WorkoutSet? = db.withTransaction {
        val cur = workouts.getSet(setId) ?: return@withTransaction null
        val fill = fillIfEmpty?.takeIf { done && cur.hasNoValues(type) }
        val updated = cur.copy(
            done = done,
            completedAt = if (done) System.currentTimeMillis() else null,
            weight = fill?.weight ?: cur.weight,
            reps = fill?.reps ?: cur.reps,
            durationSec = fill?.durationSec ?: cur.durationSec,
            distance = fill?.distance ?: cur.distance,
        )
        workouts.updateSet(updated)
        updated
    }
    suspend fun deleteSet(set: WorkoutSet) = db.withTransaction {
        workouts.addSetDelta(set.workoutExerciseId, -1)
        workouts.deleteSet(set)
    }

    suspend fun moveSet(we: WorkoutExerciseFull, set: WorkoutSet, delta: Int) {
        val list = we.orderedSets.toMutableList()
        val from = list.indexOfFirst { it.id == set.id }
        val to = (from + delta).coerceIn(0, list.lastIndex)
        if (from < 0 || from == to) return
        list.add(to, list.removeAt(from))
        workouts.updateSets(list.mapIndexed { i, s -> s.copy(position = i) })
    }

    suspend fun renameWorkout(w: Workout, name: String) = workouts.update(w.copy(name = name))

    suspend fun setWorkoutTimes(workoutId: Long, startedAt: Long, finishedAt: Long) {
        val w = workouts.get(workoutId) ?: return
        workouts.update(w.copy(startedAt = startedAt, finishedAt = finishedAt))
    }

    // ---------- History & records ----------

    fun observeFinishedWorkouts(): Flow<List<WorkoutFull>> = workouts.observeFinished()
    fun observeHistorySets(exerciseId: Long): Flow<List<HistorySet>> = workouts.observeHistorySets(exerciseId)

    /**
     * Record-setting sets for the exercises in [workout], judged against all finished workouts
     * plus [workout] itself (which may still be in progress).
     */
    suspend fun recordHits(workout: WorkoutFull): List<PrHit> {
        val types = workout.exercises.associate { it.exercise.id to it.exercise.type }
        if (types.isEmpty()) return emptyList()
        val history = workouts.historySets(types.keys.toList())
            .filter { it.workoutId != workout.workout.id }
            .map { RecordSet(it.exerciseId, types.getValue(it.exerciseId), it.workoutId, it.startedAt, it.set) }
        val current = recordRows(listOf(workout))
        return RecordEngine.sweep(history + current).filter { it.workoutId == workout.workout.id }
    }

    suspend fun discardWorkout(id: Long) = workouts.delete(id)

    /**
     * Finishes a workout: drops sets not marked done, drops exercises left with no sets,
     * stamps the finish time and optionally clears move-up flags where a heavier weight was logged.
     */
    suspend fun finishWorkout(id: Long): WorkoutSummary = db.withTransaction {
        val full = workouts.getFull(id)!!
        val autoClear = settings.current().autoClearMoveUp
        full.exercises.forEach { we ->
            val undone = we.sets.filter { !it.done }
            if (undone.isNotEmpty()) workouts.deleteSets(undone.map { it.id })
            if (undone.size == we.sets.size) workouts.deleteExercise(we.workoutExercise.id)
        }
        val finishedAt = System.currentTimeMillis()
        workouts.update(full.workout.copy(finishedAt = finishedAt))

        if (autoClear) {
            full.exercises.forEach { we ->
                val re = we.routineExercise ?: return@forEach
                if (!re.moveUp) return@forEach
                val done = we.sets.filter { it.done && it.setType != SetType.WARMUP && it.weight != null }
                if (done.isEmpty()) return@forEach
                val improved = if (we.exercise.type == ExerciseType.ASSISTED_BODYWEIGHT) {
                    val prev = workouts.minWeightBefore(we.exercise.id, id)
                    prev != null && done.minOf { it.weight!! } < prev
                } else {
                    val prev = workouts.maxWeightBefore(we.exercise.id, id)
                    prev != null && done.maxOf { it.weight!! } > prev
                }
                if (improved) routines.setMoveUp(re.id, false)
            }
        }
        summarize(workouts.getFull(id)!!)
    }

    fun summarize(full: WorkoutFull): WorkoutSummary {
        val doneSets = full.exercises.flatMap { we -> we.sets.filter { it.done }.map { we.exercise to it } }
        val volume = doneSets.sumOf { (ex, s) ->
            if (ex.type == ExerciseType.WEIGHT_REPS) (s.weight ?: 0.0) * (s.reps ?: 0) else 0.0
        }
        return WorkoutSummary(
            workoutId = full.workout.id,
            name = full.workout.name,
            durationMs = (full.workout.finishedAt ?: System.currentTimeMillis()) - full.workout.startedAt,
            volumeLb = volume,
            sets = doneSets.size,
            exercises = full.exercises.count { we -> we.sets.any { it.done } },
            routineId = full.workout.routineId,
        )
    }

    fun recordRows(list: List<WorkoutFull>): List<RecordSet> = list.flatMap { w ->
        w.exercises.flatMap { we -> we.sets.map { RecordSet(we.exercise.id, we.exercise.type, w.workout.id, w.workout.startedAt, it) } }
    }

    data class SetCountChange(val exercise: String, val from: Int, val to: Int)

    /** Changes I made by hand to the routine's structure during a workout. */
    data class RoutineChanges(
        val routineName: String,
        val added: List<String>,
        val removed: List<String>,
        val setCounts: List<SetCountChange>,
    ) {
        val isEmpty get() = added.isEmpty() && removed.isEmpty() && setCounts.isEmpty()
    }

    private fun newSetCount(planned: Int, delta: Int) = (planned + delta).coerceAtLeast(1)

    /** Null when the workout wasn't started from a routine (or the routine is gone). */
    suspend fun routineChanges(workoutId: Long): RoutineChanges? {
        val full = workouts.getFull(workoutId) ?: return null
        val routine = full.workout.routineId?.let { routines.getFull(it) } ?: return null
        val slots = routine.exercises.associateBy { it.routineExercise.id }
        val removedIds = full.workout.removedRoutineExerciseIds
        return RoutineChanges(
            routineName = routine.routine.name,
            added = full.ordered.filter { it.workoutExercise.routineExerciseId == null }.map { it.exercise.name },
            removed = routine.ordered.filter { it.routineExercise.id in removedIds }.map { it.exercise.name },
            setCounts = full.ordered.mapNotNull { we ->
                val slot = slots[we.workoutExercise.routineExerciseId] ?: return@mapNotNull null
                val planned = slot.sets.size
                val now = newSetCount(planned, we.workoutExercise.setDelta)
                if (now == planned) null else SetCountChange(we.exercise.name, planned, now)
            },
        )
    }

    /**
     * Applies only what I changed by hand: exercises I added or removed and sets I added or
     * deleted. Exercises and sets I just didn't get to stay in the routine untouched.
     */
    suspend fun applyRoutineChanges(workoutId: Long) {
        val full = workouts.getFull(workoutId) ?: return
        val routineId = full.workout.routineId ?: return
        val routine = routines.getFull(routineId) ?: return
        val removedIds = full.workout.removedRoutineExerciseIds
        val deltas = full.exercises.mapNotNull { we -> we.workoutExercise.routineExerciseId?.let { it to we.workoutExercise.setDelta } }
            .groupBy({ it.first }, { it.second }).mapValues { it.value.sum() }

        fun draftSet(s: RoutineSet) = DraftSet(s.setType, s.weight, s.reps, s.durationSec, s.distance)

        val result = routine.ordered.filter { it.routineExercise.id !in removedIds }.map { slot ->
            val planned = slot.sets.sortedBy { it.position }.map(::draftSet)
            val delta = deltas[slot.routineExercise.id] ?: 0
            val sets = when {
                delta > 0 -> planned + List(delta) { planned.lastOrNull()?.copy(setType = SetType.NORMAL) ?: DraftSet() }
                delta < 0 -> planned.take(newSetCount(planned.size, delta))
                else -> planned
            }
            DraftExercise(slot.routineExercise.id, slot.exercise.id, slot.routineExercise.supersetGroup, slot.routineExercise.moveUp, sets)
        }.toMutableList()

        // Each added exercise goes right after the routine exercise that came before it in the workout.
        var anchor = -1
        for (we in full.ordered) {
            val reId = we.workoutExercise.routineExerciseId
            if (reId != null) {
                val idx = result.indexOfFirst { it.routineExerciseId == reId }
                if (idx >= 0) anchor = idx
                continue
            }
            val added = DraftExercise(
                0, we.exercise.id, null, false,
                we.orderedSets.map { DraftSet(it.setType, it.weight, it.reps, it.durationSec, it.distance) }.ifEmpty { listOf(DraftSet()) },
            )
            result.add(anchor + 1, added)
            anchor += 1
        }
        saveRoutine(routineId, routine.routine.name, result)
    }
}
