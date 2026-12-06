package com.orbit.app.data

import android.content.Context
import androidx.room.withTransaction
import com.orbit.app.notify.Reminders
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

class Repository(private val db: AppDatabase, private val context: Context) {
    private val tagDao = db.tagDao()
    private val eventDao = db.eventDao()
    private val todoDao = db.todoDao()

    val tags: Flow<List<Tag>> = tagDao.observeAll()
    val todos: Flow<List<Todo>> = todoDao.observeAll()

    fun eventsBetween(from: LocalDate, to: LocalDate): Flow<List<EventWithTags>> =
        eventDao.observeBetween(from.toEpochDay(), to.toEpochDay())

    fun todosBetween(from: LocalDate, to: LocalDate): Flow<List<Todo>> =
        todoDao.observeDueBetween(from.toEpochDay(), to.toEpochDay())

    suspend fun getEvent(id: Long): EventWithTags? = eventDao.get(id)

    suspend fun saveEvent(event: Event, tagIds: Set<Long>): Long {
        val id = db.withTransaction {
            val id = if (event.id == 0L) eventDao.insert(event) else event.id.also { eventDao.update(event) }
            eventDao.clearTags(id)
            tagIds.forEach { eventDao.insertRef(EventTagRef(id, it)) }
            id
        }
        Reminders.scheduleEvent(context, event.copy(id = id))
        return id
    }

    suspend fun deleteEvent(event: Event) {
        eventDao.delete(event)
        Reminders.cancelEvent(context, event.id)
    }

    suspend fun saveTodo(todo: Todo): Long {
        val id = if (todo.id == 0L) todoDao.insert(todo) else todo.id.also { todoDao.update(todo) }
        Reminders.scheduleTodo(context, todo.copy(id = id))
        return id
    }

    suspend fun setTodoDone(todo: Todo, done: Boolean) =
        saveTodo(todo.copy(done = done, completedAt = if (done) System.currentTimeMillis() else null))

    suspend fun deleteTodo(todo: Todo) {
        todoDao.delete(todo)
        Reminders.cancelTodo(context, todo.id)
    }

    suspend fun saveTag(tag: Tag) {
        if (tag.id == 0L) tagDao.insert(tag) else tagDao.update(tag)
    }

    suspend fun deleteTag(tag: Tag) = tagDao.delete(tag)

    suspend fun rescheduleAllReminders() {
        val from = LocalDate.now().minusDays(1).toEpochDay()
        eventDao.withReminders(from).forEach { Reminders.scheduleEvent(context, it) }
        todoDao.withReminders().forEach { Reminders.scheduleTodo(context, it) }
    }
}
