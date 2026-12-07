package com.orbit.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.orbit.app.R
import com.orbit.app.ui.calendar.CalendarScreen
import com.orbit.app.ui.diary.DiaryEditorScreen
import com.orbit.app.ui.diary.DiaryGate
import com.orbit.app.ui.diary.DiaryListScreen
import com.orbit.app.ui.money.CompareScreen
import com.orbit.app.ui.money.MoneyCategoriesScreen
import com.orbit.app.ui.money.MoneyScreen
import com.orbit.app.ui.money.RecurringScreen
import com.orbit.app.ui.event.EventEditorScreen
import com.orbit.app.ui.gym.ExerciseDetailScreen
import com.orbit.app.ui.gym.ExerciseEditorScreen
import com.orbit.app.ui.gym.GymScreen
import com.orbit.app.ui.gym.RoutineEditorScreen
import com.orbit.app.ui.gym.SessionDetailScreen
import com.orbit.app.ui.gym.WorkoutScreen
import com.orbit.app.ui.health.CycleScreen
import com.orbit.app.ui.health.HealthConnectScreen
import com.orbit.app.ui.health.HealthScreen
import com.orbit.app.ui.health.MedicationsScreen
import com.orbit.app.ui.health.SleepScreen
import com.orbit.app.ui.health.WeightScreen
import com.orbit.app.ui.studies.CourseScreen
import com.orbit.app.ui.studies.StudiesScreen
import com.orbit.app.ui.studies.SubjectScreen
import com.orbit.app.ui.home.HomeScreen
import com.orbit.app.ui.settings.MoreScreen
import com.orbit.app.ui.settings.SettingsScreen
import com.orbit.app.ui.tags.TagsScreen
import com.orbit.app.ui.todo.TodoScreen
import java.time.LocalDate

private data class TopLevel(val route: String, val label: Int, val icon: ImageVector, val selectedIcon: ImageVector)

private val TOP_LEVEL = listOf(
    TopLevel("home", R.string.nav_home, Icons.Outlined.Home, Icons.Filled.Home),
    TopLevel("calendar", R.string.nav_calendar, Icons.Outlined.CalendarMonth, Icons.Filled.CalendarMonth),
    TopLevel("todo", R.string.nav_todo, Icons.Outlined.CheckBox, Icons.Filled.CheckBox),
    TopLevel("more", R.string.nav_more, Icons.Outlined.MoreHoriz, Icons.Filled.MoreHoriz),
)

private fun eventRoute(id: Long, date: LocalDate) = "event?id=$id&date=${date.toEpochDay()}"

private fun NavHostController.switchTab(route: String) = navigate(route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}

@Composable
fun OrbitNavHost(pendingRoute: String?, onRouteHandled: () -> Unit) {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    val showBar = TOP_LEVEL.any { it.route == currentRoute }

    LaunchedEffect(pendingRoute) {
        if (pendingRoute != null) {
            if (TOP_LEVEL.any { it.route == pendingRoute }) nav.switchTab(pendingRoute) else nav.navigate(pendingRoute)
            onRouteHandled()
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            if (showBar) ShortNavigationBar {
                TOP_LEVEL.forEach { item ->
                    val selected = currentRoute == item.route
                    ShortNavigationBarItem(
                        selected = selected,
                        onClick = { nav.switchTab(item.route) },
                        icon = { Icon(if (selected) item.selectedIcon else item.icon, null) },
                        label = { Text(stringResource(item.label)) },
                    )
                }
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding).consumeWindowInsets(padding)) {
            NavHost(nav, startDestination = "home") {
                composable("home") {
                    HomeScreen(
                        onOpenEvent = { id, date -> nav.navigate(eventRoute(id, date)) },
                        onOpenTodos = { nav.switchTab("todo") },
                        onOpenCalendar = { nav.switchTab("calendar") },
                        onOpenMoney = { nav.navigate("money") },
                        onOpenWorkout = { nav.navigate("gym/workout") { launchSingleTop = true } },
                        onOpenHealth = { nav.navigate("health") },
                    )
                }
                composable("calendar") {
                    CalendarScreen(
                        onOpenEvent = { id, date -> nav.navigate(eventRoute(id, date)) },
                        onOpenTags = { nav.navigate("tags") },
                        onOpenDiary = { nav.navigate("diary/${it.toEpochDay()}") },
                        onOpenWorkoutSession = { nav.navigate("gym/session/$it") },
                        onOpenCycle = { nav.navigate("health/cycle") },
                    )
                }
                composable("todo") { TodoScreen() }
                composable("more") {
                    MoreScreen(
                        onOpenTags = { nav.navigate("tags") },
                        onOpenSettings = { nav.navigate("settings") },
                        onOpenMoney = { nav.navigate("money") },
                        onOpenDiary = { nav.navigate("diary") },
                        onOpenGym = { nav.navigate("gym") },
                        onOpenStudies = { nav.navigate("studies") },
                        onOpenHealth = { nav.navigate("health") },
                    )
                }
                composable(
                    "event?id={id}&date={date}",
                    arguments = listOf(
                        navArgument("id") { type = NavType.LongType; defaultValue = 0L },
                        navArgument("date") { type = NavType.LongType; defaultValue = LocalDate.now().toEpochDay() },
                    ),
                ) { entry ->
                    val args = entry.arguments!!
                    EventEditorScreen(
                        eventId = args.getLong("id"),
                        date = LocalDate.ofEpochDay(args.getLong("date")),
                        onClose = { nav.popBackStack() },
                        onManageTags = { nav.navigate("tags") },
                    )
                }
                composable("tags") { TagsScreen(onBack = { nav.popBackStack() }) }
                composable("settings") { SettingsScreen(onBack = { nav.popBackStack() }) }
                composable("money") {
                    MoneyScreen(
                        onBack = { nav.popBackStack() },
                        onCompare = { nav.navigate("money/compare") },
                        onRecurring = { nav.navigate("money/recurring") },
                        onCategories = { nav.navigate("money/categories") },
                    )
                }
                composable("money/compare") { CompareScreen(onBack = { nav.popBackStack() }) }
                composable("money/recurring") { RecurringScreen(onBack = { nav.popBackStack() }) }
                composable("money/categories") { MoneyCategoriesScreen(onBack = { nav.popBackStack() }) }
                composable("gym") {
                    GymScreen(
                        onBack = { nav.popBackStack() },
                        onOpenExercise = { nav.navigate("gym/exercise/$it") },
                        onEditExercise = { nav.navigate("gym/exercise/edit/$it") },
                        onEditRoutine = { nav.navigate("gym/routine/$it") },
                        onOpenSession = { nav.navigate("gym/session/$it") },
                        onOpenWorkout = { nav.navigate("gym/workout") { launchSingleTop = true } },
                    )
                }
                composable("gym/exercise/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) { e ->
                    val id = e.arguments!!.getLong("id")
                    ExerciseDetailScreen(
                        id,
                        onBack = { nav.popBackStack() },
                        onEdit = { nav.navigate("gym/exercise/edit/$id") },
                        onOpenWorkout = { nav.navigate("gym/workout") { launchSingleTop = true } },
                    )
                }
                composable("gym/exercise/edit/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) { e ->
                    ExerciseEditorScreen(e.arguments!!.getLong("id"), onClose = { nav.popBackStack() })
                }
                composable("gym/routine/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) { e ->
                    RoutineEditorScreen(
                        e.arguments!!.getLong("id"),
                        onClose = { nav.popBackStack() },
                        onOpenWorkout = { nav.navigate("gym/workout") { popUpTo("gym"); launchSingleTop = true } },
                    )
                }
                composable("gym/session/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) { e ->
                    SessionDetailScreen(e.arguments!!.getLong("id"), onBack = { nav.popBackStack() })
                }
                composable("gym/workout") { WorkoutScreen(onBack = { nav.popBackStack() }) }
                composable("health") {
                    HealthScreen(
                        onBack = { nav.popBackStack() },
                        onOpenCycle = { nav.navigate("health/cycle") },
                        onOpenSleep = { nav.navigate("health/sleep") },
                        onOpenWeight = { nav.navigate("health/weight") },
                        onOpenMedications = { nav.navigate("health/meds") },
                        onOpenConnect = { nav.navigate("health/connect") },
                    )
                }
                composable("health/cycle") { CycleScreen(onBack = { nav.popBackStack() }) }
                composable("health/sleep") { SleepScreen(onBack = { nav.popBackStack() }, onOpenConnect = { nav.navigate("health/connect") }) }
                composable("health/weight") { WeightScreen(onBack = { nav.popBackStack() }) }
                composable("health/meds") { MedicationsScreen(onBack = { nav.popBackStack() }) }
                composable("health/connect") { HealthConnectScreen(onBack = { nav.popBackStack() }) }
                composable("studies") {
                    StudiesScreen(onBack = { nav.popBackStack() }, onOpenSubject = { nav.navigate("studies/subject/$it") })
                }
                composable("studies/subject/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) { e ->
                    SubjectScreen(
                        subjectId = e.arguments!!.getLong("id"),
                        onBack = { nav.popBackStack() },
                        onOpenCourse = { nav.navigate("studies/course/$it") },
                    )
                }
                composable("studies/course/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) { e ->
                    CourseScreen(courseId = e.arguments!!.getLong("id"), onBack = { nav.popBackStack() })
                }
                composable("diary") {
                    DiaryGate(onBack = { nav.popBackStack() }) {
                        DiaryListScreen(onBack = { nav.popBackStack() }, onOpen = { nav.navigate("diary/${it.toEpochDay()}") })
                    }
                }
                composable("diary/{date}", arguments = listOf(navArgument("date") { type = NavType.LongType })) { entry ->
                    DiaryGate(onBack = { nav.popBackStack() }) {
                        DiaryEditorScreen(LocalDate.ofEpochDay(entry.arguments!!.getLong("date")), onBack = { nav.popBackStack() })
                    }
                }
            }
        }
    }
}
