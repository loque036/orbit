package com.orbit.app.data

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Junction
import androidx.room.PrimaryKey
import androidx.room.Relation
import java.time.LocalDate

@Entity(tableName = "tags")
data class Tag(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val color: Int,
)

/** A calendar event. [date] is an epoch day; times are minutes from midnight. */
@Entity(tableName = "events", indices = [Index("date")])
data class Event(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val description: String = "",
    val date: Long,
    val allDay: Boolean = false,
    val startMinute: Int? = null,
    val endMinute: Int? = null,
    /** Minutes before the start to notify, or null for no reminder. */
    val reminderMinutes: Int? = null,
    val evaluationEnabled: Boolean = false,
    val score: Int? = null,
    val evaluationNotes: String = "",
) {
    val localDate: LocalDate get() = LocalDate.ofEpochDay(date)
}

@Entity(
    tableName = "event_tags",
    primaryKeys = ["eventId", "tagId"],
    indices = [Index("tagId")],
    foreignKeys = [
        ForeignKey(entity = Event::class, parentColumns = ["id"], childColumns = ["eventId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = Tag::class, parentColumns = ["id"], childColumns = ["tagId"], onDelete = ForeignKey.CASCADE),
    ],
)
data class EventTagRef(val eventId: Long, val tagId: Long)

data class EventWithTags(
    @Embedded val event: Event,
    @Relation(
        parentColumn = "id",
        entityColumn = "id",
        associateBy = Junction(EventTagRef::class, parentColumn = "eventId", entityColumn = "tagId"),
    )
    val tags: List<Tag>,
)

@Entity(tableName = "todos", indices = [Index("dueDate")])
data class Todo(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val notes: String = "",
    /** Epoch day, or null when the to-do has no date (then it isn't shown in the calendar). */
    val dueDate: Long? = null,
    val dueMinute: Int? = null,
    val remind: Boolean = false,
    val done: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val completedAt: Long? = null,
) {
    val localDueDate: LocalDate? get() = dueDate?.let { LocalDate.ofEpochDay(it) }
}
