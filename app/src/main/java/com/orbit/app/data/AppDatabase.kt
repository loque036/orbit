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
    ],
    version = 2,
    exportSchema = true,
    autoMigrations = [AutoMigration(from = 1, to = 2)],
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun tagDao(): TagDao
    abstract fun eventDao(): EventDao
    abstract fun todoDao(): TodoDao
    abstract fun moneyDao(): MoneyDao
    abstract fun diaryDao(): DiaryDao

    companion object {
        const val NAME = "orbit.db"

        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, NAME).build()
    }
}
