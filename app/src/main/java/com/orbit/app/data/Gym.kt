package com.orbit.app.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import androidx.room.withTransaction
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

object ExerciseCategory {
    val ALL = listOf("strength", "cardio", "core", "flexibility", "mobility", "other")
}

@Entity(tableName = "exercises")
data class Exercise(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /** One of [ExerciseCategory.ALL]. */
    val category: String = "strength",
    /** 1 low, 2 medium, 3 high. */
    val intensity: Int = 2,
    val objective: String = "",
    val description: String = "",
    val material: String = "",
    val sets: Int = 3,
    val reps: Int = 10,
    val restSeconds: Int = 90,
    val usesWeight: Boolean = false,
    /** Starting weight for the next workout, in kg. */
    val weightKg: Double? = null,
)

@Entity(tableName = "routines")
data class Routine(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
)

@Entity(
    tableName = "routine_exercises",
    primaryKeys = ["routineId", "position"],
    indices = [Index("exerciseId")],
    foreignKeys = [
        ForeignKey(entity = Routine::class, parentColumns = ["id"], childColumns = ["routineId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = Exercise::class, parentColumns = ["id"], childColumns = ["exerciseId"], onDelete = ForeignKey.CASCADE),
    ],
)
data class RoutineExercise(val routineId: Long, val position: Int, val exerciseId: Long)

@Entity(tableName = "workout_sessions", indices = [Index("date")])
data class WorkoutSession(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** Epoch day. */
    val date: Long,
    val name: String,
    val routineId: Long? = null,
    val startedAt: Long,
    val endedAt: Long? = null,
) {
    val localDate: LocalDate get() = LocalDate.ofEpochDay(date)
}

@Entity(
    tableName = "workout_sets",
    indices = [Index("sessionId"), Index("exerciseId")],
    foreignKeys = [
        ForeignKey(entity = WorkoutSession::class, parentColumns = ["id"], childColumns = ["sessionId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = Exercise::class, parentColumns = ["id"], childColumns = ["exerciseId"], onDelete = ForeignKey.CASCADE),
    ],
)
data class WorkoutSet(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val exerciseId: Long,
    val setNumber: Int,
    val reps: Int,
    val weightKg: Double? = null,
    val durationSeconds: Int,
    val completedAt: Long = System.currentTimeMillis(),
)

/** A session with its totals, for lists. */
data class SessionSummary(
    val id: Long,
    val date: Long,
    val name: String,
    val startedAt: Long,
    val endedAt: Long?,
    val setCount: Int,
    val volumeKg: Double?,
) {
    val localDate: LocalDate get() = LocalDate.ofEpochDay(date)
}

/** Best weight lifted per session for one exercise. */
data class TopWeight(val date: Long, val weightKg: Double)

@Dao
interface GymDao {
    @Query("SELECT * FROM exercises ORDER BY name COLLATE NOCASE")
    fun observeExercises(): Flow<List<Exercise>>

    @Query("SELECT * FROM exercises WHERE id = :id")
    fun observeExercise(id: Long): Flow<Exercise?>

    @Query("SELECT * FROM exercises WHERE id = :id")
    suspend fun getExercise(id: Long): Exercise?

    @Insert suspend fun insertExercise(e: Exercise): Long
    @Update suspend fun updateExercise(e: Exercise)
    @Delete suspend fun deleteExercise(e: Exercise)

    @Query("SELECT * FROM routines ORDER BY name COLLATE NOCASE")
    fun observeRoutines(): Flow<List<Routine>>

    @Query("SELECT * FROM routines WHERE id = :id")
    suspend fun getRoutine(id: Long): Routine?

    @Insert suspend fun insertRoutine(r: Routine): Long
    @Update suspend fun updateRoutine(r: Routine)
    @Delete suspend fun deleteRoutine(r: Routine)

    @Query("SELECT e.* FROM routine_exercises re JOIN exercises e ON e.id = re.exerciseId WHERE re.routineId = :routineId ORDER BY re.position")
    suspend fun routineExercises(routineId: Long): List<Exercise>

    @Query("SELECT * FROM routine_exercises")
    fun observeRoutineLinks(): Flow<List<RoutineExercise>>

    @Query("DELETE FROM routine_exercises WHERE routineId = :routineId")
    suspend fun clearRoutine(routineId: Long)

    @Insert suspend fun insertRoutineExercises(list: List<RoutineExercise>)

    @Insert suspend fun insertSession(s: WorkoutSession): Long
    @Update suspend fun updateSession(s: WorkoutSession)
    @Delete suspend fun deleteSession(s: WorkoutSession)

    @Query("SELECT * FROM workout_sessions WHERE id = :id")
    suspend fun getSession(id: Long): WorkoutSession?

    @Query("SELECT * FROM workout_sessions WHERE date BETWEEN :from AND :to")
    fun observeSessionsBetween(from: Long, to: Long): Flow<List<WorkoutSession>>

    @Query(
        """SELECT s.id, s.date, s.name, s.startedAt, s.endedAt, COUNT(w.id) AS setCount,
           SUM(w.weightKg * w.reps) AS volumeKg
           FROM workout_sessions s LEFT JOIN workout_sets w ON w.sessionId = s.id
           GROUP BY s.id ORDER BY s.startedAt DESC"""
    )
    fun observeSessionSummaries(): Flow<List<SessionSummary>>

    @Query("DELETE FROM workout_sessions WHERE endedAt IS NULL AND startedAt < :before AND id NOT IN (SELECT sessionId FROM workout_sets)")
    suspend fun deleteEmptyOpenSessions(before: Long)

    @Query("UPDATE workout_sessions SET endedAt = (SELECT MAX(completedAt) FROM workout_sets WHERE sessionId = workout_sessions.id) WHERE endedAt IS NULL AND startedAt < :before")
    suspend fun closeOpenSessions(before: Long)

    @Insert suspend fun insertSet(s: WorkoutSet): Long

    @Query("SELECT * FROM workout_sets WHERE sessionId = :sessionId ORDER BY completedAt")
    fun observeSetsOfSession(sessionId: Long): Flow<List<WorkoutSet>>

    @Query("SELECT * FROM workout_sets WHERE exerciseId = :exerciseId ORDER BY completedAt DESC LIMIT :limit")
    fun observeRecentSets(exerciseId: Long, limit: Int): Flow<List<WorkoutSet>>

    @Query(
        """SELECT s.date AS date, MAX(w.weightKg) AS weightKg FROM workout_sets w
           JOIN workout_sessions s ON s.id = w.sessionId
           WHERE w.exerciseId = :exerciseId AND w.weightKg IS NOT NULL
           GROUP BY s.id ORDER BY s.startedAt"""
    )
    fun observeTopWeights(exerciseId: Long): Flow<List<TopWeight>>
}

class GymRepository(private val db: AppDatabase) {
    private val dao = db.gymDao()

    val exercises = dao.observeExercises()
    val routines = dao.observeRoutines()
    val routineLinks = dao.observeRoutineLinks()
    val sessions = dao.observeSessionSummaries()

    fun exercise(id: Long) = dao.observeExercise(id)
    fun recentSets(exerciseId: Long, limit: Int = 30) = dao.observeRecentSets(exerciseId, limit)
    fun topWeights(exerciseId: Long) = dao.observeTopWeights(exerciseId)
    fun setsOfSession(sessionId: Long) = dao.observeSetsOfSession(sessionId)
    fun sessionsBetween(from: LocalDate, to: LocalDate) = dao.observeSessionsBetween(from.toEpochDay(), to.toEpochDay())

    suspend fun getExercise(id: Long) = dao.getExercise(id)
    suspend fun getRoutine(id: Long) = dao.getRoutine(id)
    suspend fun getSession(id: Long) = dao.getSession(id)
    suspend fun routineExercises(routineId: Long) = dao.routineExercises(routineId)

    suspend fun saveExercise(e: Exercise): Long = if (e.id == 0L) dao.insertExercise(e) else e.id.also { dao.updateExercise(e) }
    suspend fun deleteExercise(e: Exercise) = dao.deleteExercise(e)

    suspend fun saveRoutine(r: Routine, exerciseIds: List<Long>): Long = db.withTransaction {
        val id = if (r.id == 0L) dao.insertRoutine(r) else r.id.also { dao.updateRoutine(r) }
        dao.clearRoutine(id)
        dao.insertRoutineExercises(exerciseIds.mapIndexed { i, e -> RoutineExercise(id, i, e) })
        id
    }

    suspend fun deleteRoutine(r: Routine) = dao.deleteRoutine(r)

    suspend fun startSession(name: String, routineId: Long?): Long {
        val now = System.currentTimeMillis()
        return dao.insertSession(WorkoutSession(date = LocalDate.now().toEpochDay(), name = name, routineId = routineId, startedAt = now))
    }

    suspend fun endSession(id: Long) {
        val s = dao.getSession(id) ?: return
        dao.updateSession(s.copy(endedAt = System.currentTimeMillis()))
    }

    suspend fun deleteSession(id: Long) {
        dao.getSession(id)?.let { dao.deleteSession(it) }
    }

    suspend fun logSet(set: WorkoutSet) = dao.insertSet(set)

    /** Sessions left open when the process died: drop empty ones, end the rest at their last set. */
    suspend fun closeOrphanedSessions(before: Long) = db.withTransaction {
        dao.deleteEmptyOpenSessions(before)
        dao.closeOpenSessions(before)
    }
}
