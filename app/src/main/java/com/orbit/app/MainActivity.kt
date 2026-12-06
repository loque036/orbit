package com.orbit.app

import android.Manifest
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.orbit.app.notify.Reminders
import androidx.fragment.app.FragmentActivity
import com.orbit.app.ui.OrbitNavHost
import com.orbit.app.ui.money.LocalCurrency
import com.orbit.app.ui.theme.OrbitTheme
import com.orbit.app.ui.theme.isDark

class MainActivity : FragmentActivity() {
    /** Screen to open when the app is launched from a notification. */
    private val pendingRoute = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) pendingRoute.value = intent.getStringExtra(Reminders.EXTRA_ROUTE)
        val prefs = container.prefs
        setContent {
            val themeMode by prefs.themeMode.collectAsStateWithLifecycle()
            val dynamic by prefs.dynamicColor.collectAsStateWithLifecycle()
            val currency by prefs.currency.collectAsStateWithLifecycle()
            val dark = isDark(themeMode)
            DisposableEffect(dark) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark },
                    navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark },
                )
                onDispose {}
            }

            val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
            LaunchedEffect(Unit) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !prefs.askedNotificationPermission) {
                    prefs.askedNotificationPermission = true
                    permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }

            OrbitTheme(dark = dark, dynamicColor = dynamic) {
                CompositionLocalProvider(LocalCurrency provides currency) {
                    OrbitNavHost(pendingRoute = pendingRoute.value, onRouteHandled = { pendingRoute.value = null })
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        container.diaryLock.onAppStarted()
    }

    override fun onStop() {
        super.onStop()
        container.diaryLock.onAppStopped()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.getStringExtra(Reminders.EXTRA_ROUTE)?.let { pendingRoute.value = it }
    }
}
