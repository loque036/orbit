package com.orbit.app.data

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        Tag::class, Event::class, EventTagRef::class, Todo::class,
        MoneyCategory::class, MoneyTransaction::class, RecurringRule::class,
        DiaryEntry::class, DiaryPhoto::class,
        Exercise::class, Routine::class, RoutineExercise::class, WorkoutSession::class, WorkoutSet::class,
        Subject::class, Course::class, StudyDocument::class,
    ],
    version = 4,
    exportSchema = true,
    autoMigrations = [AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3), AutoMigration(from = 3, to = 4)],
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun tagDao(): TagDao
    abstract fun eventDao(): EventDao
    abstract fun todoDao(): TodoDao
    abstract fun moneyDao(): MoneyDao
    abstract fun diaryDao(): DiaryDao
    abstract fun gymDao(): GymDao
    abstract fun studiesDao(): StudiesDao

    companion object {
        const val NAME = "orbit.db"

        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, NAME).build()
    }
}
