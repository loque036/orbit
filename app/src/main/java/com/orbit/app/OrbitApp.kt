package com.orbit.app

import android.app.Application
import android.content.Context
import com.orbit.app.data.AppDatabase
import com.orbit.app.data.Prefs
import com.orbit.app.data.Repository
import com.orbit.app.notify.Reminders
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class OrbitApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        Reminders.createChannel(this)
        container.appScope.launch { container.repo.rescheduleAllReminders() }
    }
}

class AppContainer(context: Context) {
    val db = AppDatabase.build(context)
    val repo = Repository(db, context)
    val prefs = Prefs(context)
    /** Scope for writes that must finish even if the screen that started them closes. */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
}

val Context.container: AppContainer get() = (applicationContext as OrbitApp).container
