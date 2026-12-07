package com.orbit.app.ui.calendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.orbit.app.AppContainer
import com.orbit.app.data.DiaryEntry
import com.orbit.app.data.EventWithTags
import com.orbit.app.data.Todo
import com.orbit.app.data.WorkoutSession
import java.time.LocalDate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class CalendarMode { MONTH, WEEK, DAY }

/**
 * Everything shown on one calendar day. Later sections (gym sessions, period days,
 * diary entries) plug in here as extra lists.
 */
data class DayItems(
    val events: List<EventWithTags> = emptyList(),
    val todos: List<Todo> = emptyList(),
    val diary: DiaryEntry? = null,
    val workouts: List<WorkoutSession> = emptyList(),
) {
    val isEmpty get() = events.isEmpty() && todos.isEmpty() && diary == null && workouts.isEmpty()
}

class CalendarViewModel(private val app: AppContainer) : ViewModel() {
    val mode = MutableStateFlow(CalendarMode.MONTH)
    val selected = MutableStateFlow(LocalDate.now())

    private val window = MutableStateFlow(LocalDate.now().minusMonths(2) to LocalDate.now().plusMonths(2))

    /** Makes sure data for [from]..[to] is loaded; widens the window generously so swiping stays smooth. */
    fun ensureLoaded(from: LocalDate, to: LocalDate) {
        val (a, b) = window.value
        if (from < a || to > b) window.value = from.minusMonths(2) to to.plusMonths(2)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val items: StateFlow<Map<LocalDate, DayItems>> = window.flatMapLatest { (from, to) ->
        combine(app.repo.eventsBetween(from, to), app.repo.todosBetween(from, to), app.diary.entriesBetween(from, to), app.gym.sessionsBetween(from, to)) { events, todos, diary, workouts ->
            val byDayEvents = events.groupBy { it.event.localDate }
            val byDayTodos = todos.groupBy { it.localDueDate!! }
            val byDayDiary = diary.associateBy { it.localDate }
            val byDayWorkouts = workouts.groupBy { it.localDate }
            (byDayEvents.keys + byDayTodos.keys + byDayDiary.keys + byDayWorkouts.keys).associateWith {
                DayItems(byDayEvents[it].orEmpty(), byDayTodos[it].orEmpty(), byDayDiary[it], byDayWorkouts[it].orEmpty())
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val cycle: StateFlow<com.orbit.app.data.CycleInfo?> = app.health.cycle.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun toggleTodo(todo: Todo) {
        app.appScope.launch { app.repo.setTodoDone(todo, !todo.done) }
    }
}
