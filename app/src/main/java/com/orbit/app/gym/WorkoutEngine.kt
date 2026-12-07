package com.orbit.app.gym

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.orbit.app.AppContainer
import com.orbit.app.data.Exercise
import com.orbit.app.data.WorkoutSet
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

enum class Phase { READY, WORKING, RESTING }

data class PlannedExercise(val exercise: Exercise)

data class WorkoutState(
    val sessionId: Long,
    val name: String,
    val plan: List<PlannedExercise>,
    val exerciseIndex: Int,
    val setNumber: Int,
    val phase: Phase,
    /** When the current set started (WORKING). */
    val setStartedAt: Long,
    /** When the rest ends (RESTING). */
    val restEndsAt: Long,
    /** Length of the current rest, for the countdown ring. */
    val restTotalMs: Long = 0,
    /** Values for the current set; editable before finishing it. */
    val reps: Int,
    val weightKg: Double?,
    val completedSets: Int,
    val startedAt: Long,
) {
    val current: Exercise get() = plan[exerciseIndex].exercise
    val totalSets: Int get() = plan.sumOf { it.exercise.sets }
    val next: Exercise? get() = if (setNumber < current.sets) current else plan.getOrNull(exerciseIndex + 1)?.exercise
}

/**
 * Runs the workout: set timer, then an automatic rest countdown, set after set.
 * Timers are timestamps, so they stay right while the screen is off; [WorkoutService]
 * keeps the app alive and [RestEndReceiver] alerts when a rest ends.
 */
class WorkoutEngine(context: Context, private val app: AppContainer) {
    private val ctx = context.applicationContext
    private val _state = MutableStateFlow<WorkoutState?>(null)
    val state: StateFlow<WorkoutState?> = _state

    fun start(name: String, routineId: Long?, exercises: List<Exercise>) {
        if (exercises.isEmpty() || _state.value != null) return
        app.appScope.launch {
            val id = app.gym.startSession(name, routineId)
            val first = exercises.first()
            val now = System.currentTimeMillis()
            _state.value = WorkoutState(
                sessionId = id, name = name, plan = exercises.map { PlannedExercise(it) },
                exerciseIndex = 0, setNumber = 1, phase = Phase.READY, setStartedAt = 0, restEndsAt = 0,
                reps = first.reps, weightKg = if (first.usesWeight) first.weightKg else null,
                completedSets = 0, startedAt = now,
            )
            WorkoutService.start(ctx)
        }
    }

    fun startSet() = update {
        WorkoutNotifications.cancelRestAlert(ctx)
        it.copy(phase = Phase.WORKING, setStartedAt = System.currentTimeMillis())
    }

    fun setReps(reps: Int) = update { it.copy(reps = reps.coerceIn(0, 999)) }
    fun setWeight(kg: Double?) = update { it.copy(weightKg = kg?.coerceIn(0.0, 999.0)) }

    /** Logs the set and starts the rest countdown (or moves on when there's no rest). */
    fun finishSet() {
        val s = _state.value ?: return
        if (s.phase != Phase.WORKING) return
        val now = System.currentTimeMillis()
        val set = WorkoutSet(
            sessionId = s.sessionId, exerciseId = s.current.id, setNumber = s.setNumber, reps = s.reps,
            weightKg = if (s.current.usesWeight) s.weightKg else null,
            durationSeconds = ((now - s.setStartedAt) / 1000).toInt(), completedAt = now,
        )
        app.appScope.launch {
            app.gym.logSet(set)
            // Remember the weight used, so the next workout starts from it.
            if (s.current.usesWeight && s.weightKg != s.current.weightKg) {
                app.gym.getExercise(s.current.id)?.let { app.gym.saveExercise(it.copy(weightKg = s.weightKg)) }
            }
        }
        advance(s.copy(completedSets = s.completedSets + 1), rest = true)
    }

    /** Skips the remaining sets of the current exercise. */
    fun skipExercise() {
        val s = _state.value ?: return
        advance(s.copy(setNumber = s.current.sets), rest = false)
    }

    private fun advance(s: WorkoutState, rest: Boolean) {
        val now = System.currentTimeMillis()
        val moved = when {
            s.setNumber < s.current.sets -> s.copy(setNumber = s.setNumber + 1)
            s.exerciseIndex + 1 < s.plan.size -> {
                val next = s.plan[s.exerciseIndex + 1].exercise
                s.copy(
                    exerciseIndex = s.exerciseIndex + 1, setNumber = 1, reps = next.reps,
                    weightKg = if (next.usesWeight) next.weightKg else null,
                )
            }
            else -> {
                _state.value = s.copy(phase = Phase.READY)
                finish()
                return
            }
        }
        val restSeconds = s.current.restSeconds
        _state.value = if (rest && restSeconds > 0) {
            moved.copy(phase = Phase.RESTING, restEndsAt = now + restSeconds * 1000L, restTotalMs = restSeconds * 1000L).also { scheduleRestEnd(it.restEndsAt) }
        } else moved.copy(phase = Phase.READY)
        WorkoutNotifications.updateOngoing(ctx, _state.value)
    }

    fun skipRest() = update {
        cancelRestEnd()
        it.copy(phase = Phase.READY)
    }

    fun addRest(seconds: Int) = update {
        if (it.phase != Phase.RESTING) it
        else it.copy(restEndsAt = it.restEndsAt + seconds * 1000L, restTotalMs = it.restTotalMs + seconds * 1000L).also { s -> scheduleRestEnd(s.restEndsAt) }
    }

    /** Called by the screen's ticker and by the rest alarm. Returns true if the rest just ended. */
    fun tick(): Boolean {
        val s = _state.value ?: return false
        if (s.phase == Phase.RESTING && System.currentTimeMillis() >= s.restEndsAt) {
            _state.value = s.copy(phase = Phase.READY)
            WorkoutNotifications.updateOngoing(ctx, _state.value)
            return true
        }
        return false
    }

    /** Ends the workout and keeps it in the history (or drops it when no set was done). */
    fun finish() {
        val s = _state.value ?: return
        _state.value = null
        cancelRestEnd()
        WorkoutNotifications.cancelRestAlert(ctx)
        WorkoutService.stop(ctx)
        app.appScope.launch {
            if (s.completedSets == 0) app.gym.deleteSession(s.sessionId) else app.gym.endSession(s.sessionId)
        }
    }

    private inline fun update(change: (WorkoutState) -> WorkoutState) {
        val s = _state.value ?: return
        _state.value = change(s)
        WorkoutNotifications.updateOngoing(ctx, _state.value)
    }

    private fun restIntent(flags: Int) = PendingIntent.getBroadcast(
        ctx, 7, Intent(ctx, RestEndReceiver::class.java), flags or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun scheduleRestEnd(at: Long) {
        val am = ctx.getSystemService(AlarmManager::class.java)
        val pi = restIntent(PendingIntent.FLAG_UPDATE_CURRENT)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        } else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
    }

    private fun cancelRestEnd() {
        restIntent(PendingIntent.FLAG_NO_CREATE)?.let {
            ctx.getSystemService(AlarmManager::class.java).cancel(it)
            it.cancel()
        }
    }
}
