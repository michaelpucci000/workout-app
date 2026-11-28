package com.workoutlog.app.data

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters

class Converters {
    @TypeConverter fun exerciseType(v: String): ExerciseType = ExerciseType.valueOf(v)
    @TypeConverter fun exerciseType(v: ExerciseType): String = v.name
    @TypeConverter fun setType(v: String): SetType = SetType.valueOf(v)
    @TypeConverter fun setType(v: SetType): String = v.name
}

@Database(
    entities = [
        Exercise::class, Routine::class, RoutineExercise::class, RoutineSet::class,
        Workout::class, WorkoutExercise::class, WorkoutSet::class,
    ],
    version = AppDatabase.VERSION,
    exportSchema = true,
    autoMigrations = [AutoMigration(from = 1, to = 2)],
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun exerciseDao(): ExerciseDao
    abstract fun routineDao(): RoutineDao
    abstract fun workoutDao(): WorkoutDao

    companion object {
        const val NAME = "workoutlog.db"
        const val VERSION = 2

        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, NAME)
                // Every edit is written immediately, so a crash or reboot loses nothing.
                .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                .build()
    }
}
