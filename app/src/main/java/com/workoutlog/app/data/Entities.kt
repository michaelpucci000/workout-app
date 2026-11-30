package com.workoutlog.app.data

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

enum class ExerciseType(val label: String) {
    WEIGHT_REPS("Weight & reps"),
    BODYWEIGHT_REPS("Bodyweight reps"),
    ASSISTED_BODYWEIGHT("Assisted bodyweight"),
    DURATION("Duration"),
    DISTANCE_TIME("Distance & time");

    val usesWeight get() = this == WEIGHT_REPS || this == ASSISTED_BODYWEIGHT
}

enum class SetType(val short: String, val label: String) {
    WARMUP("W", "Warm-up"),
    NORMAL("", "Normal"),
    DROP("D", "Drop set"),
    FAILURE("F", "Failure"),
}

@Entity(tableName = "exercises")
data class Exercise(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val muscleGroup: String = "",
    val equipment: String = "",
    val type: ExerciseType = ExerciseType.WEIGHT_REPS,
    /** Absolute path of a JPEG inside the app's files/photos folder. */
    val photoPath: String? = null,
    val notes: String = "",
    /** Per-exercise rest override in seconds; null uses the default from settings. */
    val restSeconds: Int? = null,
    /** Soft delete so past workouts keep their history. */
    val deleted: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "routines")
data class Routine(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val position: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "routine_exercises",
    foreignKeys = [
        ForeignKey(Routine::class, ["id"], ["routineId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(Exercise::class, ["id"], ["exerciseId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("routineId"), Index("exerciseId")],
)
data class RoutineExercise(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val routineId: Long,
    val exerciseId: Long,
    val position: Int,
    /** Exercises sharing the same non-null group are a superset. */
    val supersetGroup: Int? = null,
    /** "Move up next time" flag. Never changes weights by itself. */
    val moveUp: Boolean = false,
)

@Entity(
    tableName = "routine_sets",
    foreignKeys = [ForeignKey(RoutineExercise::class, ["id"], ["routineExerciseId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("routineExerciseId")],
)
data class RoutineSet(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val routineExerciseId: Long,
    val position: Int,
    val setType: SetType = SetType.NORMAL,
    val weight: Double? = null,
    val reps: Int? = null,
    val durationSec: Int? = null,
    val distance: Double? = null,
)

@Entity(
    tableName = "workouts",
    indices = [Index("startedAt"), Index("finishedAt")],
)
data class Workout(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val routineId: Long? = null,
    val startedAt: Long = System.currentTimeMillis(),
    /** Null while the workout is in progress. */
    val finishedAt: Long? = null,
    val notes: String = "",
    /** Routine slots I removed by hand during this workout, comma separated ids. */
    @ColumnInfo(defaultValue = "")
    val removedRoutineExercises: String = "",
) {
    val removedRoutineExerciseIds: Set<Long>
        get() = removedRoutineExercises.split(',').mapNotNull { it.trim().toLongOrNull() }.toSet()
}

@Entity(
    tableName = "workout_exercises",
    foreignKeys = [
        ForeignKey(Workout::class, ["id"], ["workoutId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(Exercise::class, ["id"], ["exerciseId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("workoutId"), Index("exerciseId")],
)
data class WorkoutExercise(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val workoutId: Long,
    val exerciseId: Long,
    val position: Int,
    val supersetGroup: Int? = null,
    /** The routine slot this came from, so the move-up flag can be shown and toggled. */
    val routineExerciseId: Long? = null,
    /** Sets I added (+) or deleted (-) by hand. Sets left unchecked don't count. */
    @ColumnInfo(defaultValue = "0")
    val setDelta: Int = 0,
)

@Entity(
    tableName = "workout_sets",
    foreignKeys = [ForeignKey(WorkoutExercise::class, ["id"], ["workoutExerciseId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("workoutExerciseId")],
)
data class WorkoutSet(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val workoutExerciseId: Long,
    val position: Int,
    val setType: SetType = SetType.NORMAL,
    /** Pounds. For assisted bodyweight this is the assist weight. */
    val weight: Double? = null,
    val reps: Int? = null,
    val durationSec: Int? = null,
    /** Miles. */
    val distance: Double? = null,
    val done: Boolean = false,
    val completedAt: Long? = null,
) {
    /** True when none of the values this exercise type logs are filled in. */
    fun hasNoValues(type: ExerciseType) = when (type) {
        ExerciseType.WEIGHT_REPS, ExerciseType.ASSISTED_BODYWEIGHT -> weight == null && reps == null
        ExerciseType.BODYWEIGHT_REPS -> reps == null
        ExerciseType.DURATION -> durationSec == null
        ExerciseType.DISTANCE_TIME -> distance == null && durationSec == null
    }
}

// ---- Relations ----

data class RoutineExerciseFull(
    @Embedded val routineExercise: RoutineExercise,
    @Relation(parentColumn = "exerciseId", entityColumn = "id")
    val exercise: Exercise,
    @Relation(parentColumn = "id", entityColumn = "routineExerciseId")
    val sets: List<RoutineSet>,
)

data class RoutineFull(
    @Embedded val routine: Routine,
    @Relation(entity = RoutineExercise::class, parentColumn = "id", entityColumn = "routineId")
    val exercises: List<RoutineExerciseFull>,
) {
    val ordered get() = exercises.sortedBy { it.routineExercise.position }
}

data class WorkoutExerciseFull(
    @Embedded val workoutExercise: WorkoutExercise,
    @Relation(parentColumn = "exerciseId", entityColumn = "id")
    val exercise: Exercise,
    @Relation(parentColumn = "id", entityColumn = "workoutExerciseId")
    val sets: List<WorkoutSet>,
    @Relation(parentColumn = "routineExerciseId", entityColumn = "id")
    val routineExercise: RoutineExercise?,
) {
    val orderedSets get() = sets.sortedBy { it.position }
}

data class WorkoutFull(
    @Embedded val workout: Workout,
    @Relation(entity = WorkoutExercise::class, parentColumn = "id", entityColumn = "workoutId")
    val exercises: List<WorkoutExerciseFull>,
) {
    val ordered get() = exercises.sortedBy { it.workoutExercise.position }

    /** The sets marked done, each with its exercise's type. */
    val doneSets get() = exercises.flatMap { we -> we.sets.filter { it.done }.map { we.exercise.type to it } }

    /** Pounds moved (weight times reps) on weight-and-reps exercises. */
    val volumeLb get() = doneSets.sumOf { (t, s) -> if (t == ExerciseType.WEIGHT_REPS) (s.weight ?: 0.0) * (s.reps ?: 0) else 0.0 }

    /** Start to finish, or start to [ifUnfinished] for a workout still going. */
    fun durationMs(ifUnfinished: Long = workout.startedAt) = (workout.finishedAt ?: ifUnfinished) - workout.startedAt
}

/** A done set together with the exercise and workout it belongs to. */
data class HistorySet(
    @Embedded val set: WorkoutSet,
    val exerciseId: Long,
    val workoutId: Long,
    val startedAt: Long,
    val workoutName: String,
)
