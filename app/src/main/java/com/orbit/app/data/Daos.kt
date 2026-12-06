package com.orbit.app.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TagDao {
    @Query("SELECT * FROM tags ORDER BY name COLLATE NOCASE")
    fun observeAll(): Flow<List<Tag>>

    @Insert suspend fun insert(tag: Tag): Long
    @Update suspend fun update(tag: Tag)
    @Delete suspend fun delete(tag: Tag)
}

@Dao
interface EventDao {
    @Transaction
    @Query("SELECT * FROM events WHERE date BETWEEN :from AND :to ORDER BY date, allDay DESC, startMinute, title")
    fun observeBetween(from: Long, to: Long): Flow<List<EventWithTags>>

    @Transaction
    @Query("SELECT * FROM events WHERE id = :id")
    suspend fun get(id: Long): EventWithTags?

    @Insert suspend fun insert(event: Event): Long
    @Update suspend fun update(event: Event)
    @Delete suspend fun delete(event: Event)

    @Query("DELETE FROM event_tags WHERE eventId = :eventId")
    suspend fun clearTags(eventId: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertRef(ref: EventTagRef)

    @Query("SELECT * FROM events WHERE reminderMinutes IS NOT NULL AND date >= :fromDay")
    suspend fun withReminders(fromDay: Long): List<Event>
}

@Dao
interface TodoDao {
    @Query("SELECT * FROM todos ORDER BY done, CASE WHEN dueDate IS NULL THEN 1 ELSE 0 END, dueDate, dueMinute, createdAt")
    fun observeAll(): Flow<List<Todo>>

    @Query("SELECT * FROM todos WHERE dueDate BETWEEN :from AND :to ORDER BY done, dueMinute, createdAt")
    fun observeDueBetween(from: Long, to: Long): Flow<List<Todo>>

    @Insert suspend fun insert(todo: Todo): Long
    @Update suspend fun update(todo: Todo)
    @Delete suspend fun delete(todo: Todo)

    @Query("SELECT * FROM todos WHERE remind = 1 AND done = 0 AND dueDate IS NOT NULL AND dueMinute IS NOT NULL")
    suspend fun withReminders(): List<Todo>
}
