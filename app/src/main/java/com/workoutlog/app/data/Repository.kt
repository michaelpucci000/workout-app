package com.workoutlog.app.data

import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow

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

    suspend fun addExercisesToWorkout(workoutId: Long, exerciseIds: List<Long>) = db.withTransaction {
        var pos = (workouts.getFull(workoutId)?.exercises?.maxOfOrNull { it.workoutExercise.position } ?: -1) + 1
        exerciseIds.forEach { exId ->
            val weId = workouts.insertExercise(WorkoutExercise(workoutId = workoutId, exerciseId = exId, position = pos++))
            workouts.insertSets(prefillSets(weId, exId, workoutId, emptyList()))
        }
    }

    suspend fun removeWorkoutExercise(weId: Long) = workouts.deleteExercise(weId)

    suspend fun reorderWorkoutExercises(ordered: List<WorkoutExercise>) =
        workouts.updateExercises(ordered.mapIndexed { i, we -> we.copy(position = i) })

    suspend fun setWorkoutSuperset(items: List<WorkoutExercise>) = workouts.updateExercises(items)

    suspend fun addSet(we: WorkoutExerciseFull) {
        val sets = we.orderedSets
        val last = sets.lastOrNull()
        workouts.insertSet(
            WorkoutSet(
                workoutExerciseId = we.workoutExercise.id,
                position = (last?.position ?: -1) + 1,
                setType = if (last?.setType == SetType.WARMUP) SetType.NORMAL else last?.setType ?: SetType.NORMAL,
                weight = last?.weight, reps = last?.reps, durationSec = last?.durationSec, distance = last?.distance,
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

    /** Marks a set done or not done, reading the latest values first. */
    suspend fun setDone(setId: Long, done: Boolean, fill: WorkoutSet? = null): WorkoutSet? = db.withTransaction {
        val cur = workouts.getSet(setId) ?: return@withTransaction null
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
    suspend fun deleteSet(set: WorkoutSet) = workouts.deleteSet(set)

    suspend fun moveSet(we: WorkoutExerciseFull, set: WorkoutSet, delta: Int) {
        val list = we.orderedSets.toMutableList()
        val from = list.indexOfFirst { it.id == set.id }
        val to = (from + delta).coerceIn(0, list.lastIndex)
        if (from < 0 || from == to) return
        list.add(to, list.removeAt(from))
        workouts.updateSets(list.mapIndexed { i, s -> s.copy(position = i) })
    }

    suspend fun renameWorkout(w: Workout, name: String) = workouts.update(w.copy(name = name))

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

    /** Replaces the routine's exercises and planned sets with what was done in this workout. */
    suspend fun updateRoutineFromWorkout(workoutId: Long) {
        val full = workouts.getFull(workoutId) ?: return
        val routineId = full.workout.routineId ?: return
        val routine = routines.getFull(routineId) ?: return
        val existingIds = routine.exercises.map { it.routineExercise.id }.toSet()
        val drafts = full.ordered.map { we ->
            val reId = we.workoutExercise.routineExerciseId?.takeIf { it in existingIds } ?: 0L
            DraftExercise(
                routineExerciseId = reId,
                exerciseId = we.exercise.id,
                supersetGroup = we.workoutExercise.supersetGroup,
                moveUp = routine.exercises.firstOrNull { it.routineExercise.id == reId }?.routineExercise?.moveUp ?: false,
                sets = we.orderedSets.map { DraftSet(it.setType, it.weight, it.reps, it.durationSec, it.distance) },
            )
        }
        saveRoutine(routineId, routine.routine.name, drafts)
    }
}
