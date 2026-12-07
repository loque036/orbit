package com.orbit.app

import android.app.Application
import android.content.Context
import com.orbit.app.data.AppDatabase
import com.orbit.app.data.DiaryRepository
import com.orbit.app.data.GymRepository
import com.orbit.app.data.MoneyRepository
import com.orbit.app.data.Prefs
import com.orbit.app.data.Repository
import com.orbit.app.notify.Reminders
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

class OrbitApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        Reminders.createChannel(this)
        com.orbit.app.gym.WorkoutNotifications.createChannels(this)
        com.orbit.app.health.MedReminders.createChannel(this)
        val launchedAt = System.currentTimeMillis()
        container.appScope.launch {
            container.repo.rescheduleAllReminders()
            container.health.rescheduleMedications()
            container.money.ensureDefaultCategories()
            container.money.generateRecurring()
            container.gym.closeOrphanedSessions(launchedAt)
            java.io.File(cacheDir, "shared").deleteRecursively()
        }
    }
}

class AppContainer(context: Context) {
    val db = AppDatabase.build(context)
    val repo = Repository(db, context)
    val money = MoneyRepository(db)
    val diary = DiaryRepository(db, context)
    val gym = GymRepository(db)
    val studies = com.orbit.app.data.StudiesRepository(context, db)
    val health = com.orbit.app.data.HealthRepository(context, db)
    val healthConnect = com.orbit.app.health.HealthConnectSource(context)
    val workout by lazy { com.orbit.app.gym.WorkoutEngine(context, this) }
    val prefs = Prefs(context)
    val diaryLock = DiaryLockState()
    /** Scope for writes that must finish even if the screen that started them closes. */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
}

/** The diary stays unlocked until the app has been in the background for a minute. */
class DiaryLockState {
    val unlocked = MutableStateFlow(false)
    private var stoppedAt = 0L

    fun onAppStopped() { stoppedAt = System.currentTimeMillis() }

    fun onAppStarted() {
        if (stoppedAt > 0 && System.currentTimeMillis() - stoppedAt > 60_000) unlocked.value = false
        stoppedAt = 0
    }
}

val Context.container: AppContainer get() = (applicationContext as OrbitApp).container
