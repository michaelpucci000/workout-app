package com.workoutlog.app.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ExerciseDao {
    @Query("SELECT * FROM exercises WHERE deleted = 0 ORDER BY name COLLATE NOCASE")
    fun observeAll(): Flow<List<Exercise>>

    @Query("SELECT * FROM exercises WHERE id = :id")
    fun observe(id: Long): Flow<Exercise?>

    @Query("SELECT * FROM exercises WHERE id = :id")
    suspend fun get(id: Long): Exercise?

    @Query("SELECT * FROM exercises WHERE deleted = 0")
    suspend fun getAll(): List<Exercise>

    @Insert
    suspend fun insert(exercise: Exercise): Long

    @Update
    suspend fun update(exercise: Exercise)

    @Query("UPDATE exercises SET notes = :notes WHERE id = :id")
    suspend fun setNotes(id: Long, notes: String)

    @Query("UPDATE exercises SET restSeconds = :seconds WHERE id = :id")
    suspend fun setRest(id: Long, seconds: Int?)

    @Query("UPDATE exercises SET deleted = 1 WHERE id = :id")
    suspend fun softDelete(id: Long)

    @Query("DELETE FROM routine_exercises WHERE exerciseId = :id")
    suspend fun removeFromRoutines(id: Long)
}

@Dao
interface RoutineDao {
    @Transaction
    @Query("SELECT * FROM routines ORDER BY position, id")
    fun observeAll(): Flow<List<RoutineFull>>

    @Transaction
    @Query("SELECT * FROM routines WHERE id = :id")
    suspend fun getFull(id: Long): RoutineFull?

    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM routines")
    suspend fun nextPosition(): Int

    @Insert
    suspend fun insert(routine: Routine): Long

    @Update
    suspend fun update(routine: Routine)

    @Query("DELETE FROM routines WHERE id = :id")
    suspend fun delete(id: Long)

    @Insert
    suspend fun insertExercise(re: RoutineExercise): Long

    @Update
    suspend fun updateExercise(re: RoutineExercise)

    @Query("SELECT * FROM routine_exercises WHERE routineId = :routineId")
    suspend fun exercisesOf(routineId: Long): List<RoutineExercise>

    @Query("DELETE FROM routine_exercises WHERE id = :id")
    suspend fun deleteExercise(id: Long)

    @Query("UPDATE routine_exercises SET moveUp = :on WHERE id = :id")
    suspend fun setMoveUp(id: Long, on: Boolean)

    @Query("DELETE FROM routine_sets WHERE routineExerciseId = :reId")
    suspend fun clearSets(reId: Long)

    @Insert
    suspend fun insertSets(sets: List<RoutineSet>)
}

@Dao
interface WorkoutDao {
    @Transaction
    @Query("SELECT * FROM workouts WHERE finishedAt IS NOT NULL ORDER BY startedAt DESC")
    fun observeFinished(): Flow<List<WorkoutFull>>

    /** Every done set of these exercises in finished workouts, oldest first. */
    @Query(
        """
        SELECT ws.*, we.exerciseId AS exerciseId, w.id AS workoutId, w.startedAt AS startedAt, w.name AS workoutName
        FROM workout_sets ws
        JOIN workout_exercises we ON we.id = ws.workoutExerciseId
        JOIN workouts w ON w.id = we.workoutId
        WHERE we.exerciseId IN (:exerciseIds) AND ws.done = 1 AND w.finishedAt IS NOT NULL
        ORDER BY w.startedAt, we.position, ws.position
        """
    )
    suspend fun historySets(exerciseIds: List<Long>): List<HistorySet>

    @Query(
        """
        SELECT ws.*, we.exerciseId AS exerciseId, w.id AS workoutId, w.startedAt AS startedAt, w.name AS workoutName
        FROM workout_sets ws
        JOIN workout_exercises we ON we.id = ws.workoutExerciseId
        JOIN workouts w ON w.id = we.workoutId
        WHERE we.exerciseId = :exerciseId AND ws.done = 1 AND w.finishedAt IS NOT NULL
        ORDER BY w.startedAt, we.position, ws.position
        """
    )
    fun observeHistorySets(exerciseId: Long): Flow<List<HistorySet>>

    @Query("SELECT COUNT(*) FROM workouts WHERE startedAt = :startedAt AND name = :name")
    suspend fun countAt(startedAt: Long, name: String): Int

    @Query("SELECT * FROM workouts WHERE finishedAt IS NULL ORDER BY startedAt DESC LIMIT 1")
    fun observeActive(): Flow<Workout?>

    @Query("SELECT * FROM workouts WHERE finishedAt IS NULL ORDER BY startedAt DESC LIMIT 1")
    suspend fun getActive(): Workout?

    @Transaction
    @Query("SELECT * FROM workouts WHERE id = :id")
    fun observeFull(id: Long): Flow<WorkoutFull?>

    @Transaction
    @Query("SELECT * FROM workouts WHERE id = :id")
    suspend fun getFull(id: Long): WorkoutFull?

    @Insert
    suspend fun insert(workout: Workout): Long

    @Update
    suspend fun update(workout: Workout)

    @Query("DELETE FROM workouts WHERE id = :id")
    suspend fun delete(id: Long)

    @Insert
    suspend fun insertExercise(we: WorkoutExercise): Long

    @Update
    suspend fun updateExercise(we: WorkoutExercise)

    @Update
    suspend fun updateExercises(list: List<WorkoutExercise>)

    @Query("DELETE FROM workout_exercises WHERE id = :id")
    suspend fun deleteExercise(id: Long)

    @Query("SELECT * FROM workout_exercises WHERE id = :id")
    suspend fun getExercise(id: Long): WorkoutExercise?

    @Query("UPDATE workout_exercises SET setDelta = setDelta + :delta WHERE id = :id")
    suspend fun addSetDelta(id: Long, delta: Int)

    @Query("SELECT * FROM workouts WHERE id = :id")
    suspend fun get(id: Long): Workout?

    @Insert
    suspend fun insertSet(set: WorkoutSet): Long

    @Insert
    suspend fun insertSets(sets: List<WorkoutSet>)

    @Update
    suspend fun updateSet(set: WorkoutSet)

    @Update
    suspend fun updateSets(sets: List<WorkoutSet>)

    @Query("UPDATE workout_sets SET weight = :v WHERE id = :id")
    suspend fun setWeight(id: Long, v: Double?)

    @Query("UPDATE workout_sets SET reps = :v WHERE id = :id")
    suspend fun setReps(id: Long, v: Int?)

    @Query("UPDATE workout_sets SET durationSec = :v WHERE id = :id")
    suspend fun setDuration(id: Long, v: Int?)

    @Query("UPDATE workout_sets SET distance = :v WHERE id = :id")
    suspend fun setDistance(id: Long, v: Double?)

    @Query("UPDATE workout_sets SET setType = :type WHERE id = :id")
    suspend fun setSetType(id: Long, type: SetType)

    @Query("SELECT * FROM workout_sets WHERE id = :id")
    suspend fun getSet(id: Long): WorkoutSet?

    @Delete
    suspend fun deleteSet(set: WorkoutSet)

    @Query("DELETE FROM workout_sets WHERE id IN (:ids)")
    suspend fun deleteSets(ids: List<Long>)

    /** Sets from the most recent finished workout that included this exercise. */
    @Query(
        """
        SELECT ws.* FROM workout_sets ws
        WHERE ws.workoutExerciseId = (
            SELECT we.id FROM workout_exercises we
            JOIN workouts w ON w.id = we.workoutId
            WHERE we.exerciseId = :exerciseId AND w.finishedAt IS NOT NULL AND w.id != :excludeWorkoutId
            ORDER BY w.startedAt DESC, we.position
            LIMIT 1
        )
        ORDER BY ws.position
        """
    )
    suspend fun lastSetsFor(exerciseId: Long, excludeWorkoutId: Long = -1): List<WorkoutSet>

    /** Heaviest done weight ever logged for an exercise before a given workout. */
    @Query(
        """
        SELECT MAX(ws.weight) FROM workout_sets ws
        JOIN workout_exercises we ON we.id = ws.workoutExerciseId
        JOIN workouts w ON w.id = we.workoutId
        WHERE we.exerciseId = :exerciseId AND ws.done = 1 AND w.finishedAt IS NOT NULL
          AND w.id != :excludeWorkoutId AND ws.setType != 'WARMUP'
        """
    )
    suspend fun maxWeightBefore(exerciseId: Long, excludeWorkoutId: Long): Double?

    /** Lowest done assist weight (less assistance = stronger). */
    @Query(
        """
        SELECT MIN(ws.weight) FROM workout_sets ws
        JOIN workout_exercises we ON we.id = ws.workoutExerciseId
        JOIN workouts w ON w.id = we.workoutId
        WHERE we.exerciseId = :exerciseId AND ws.done = 1 AND w.finishedAt IS NOT NULL
          AND w.id != :excludeWorkoutId AND ws.setType != 'WARMUP'
        """
    )
    suspend fun minWeightBefore(exerciseId: Long, excludeWorkoutId: Long): Double?
}
