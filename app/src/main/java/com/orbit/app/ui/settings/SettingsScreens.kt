package com.orbit.app.ui.settings

import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.net.Uri
import com.orbit.app.BuildConfig
import com.orbit.app.R
import com.orbit.app.backup.BackupManager
import com.orbit.app.container
import com.orbit.app.data.ThemeMode
import com.orbit.app.notify.Reminders
import com.orbit.app.ui.components.ConnectedSelector
import com.orbit.app.ui.components.SectionTitle
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.runtime.rememberCoroutineScope

@Composable
fun MoreScreen(onOpenTags: () -> Unit, onOpenSettings: () -> Unit, onOpenMoney: () -> Unit, onOpenDiary: () -> Unit, onOpenGym: () -> Unit, onOpenStudies: () -> Unit) {
    Scaffold(topBar = { TopAppBar(title = { Text(stringResource(R.string.nav_more), fontWeight = FontWeight.SemiBold) }) }) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState())) {
            SectionTitle(stringResource(R.string.more_sections))
            NavItem(Icons.Outlined.AccountBalanceWallet, stringResource(R.string.module_money), onOpenMoney, stringResource(R.string.module_money_hint))
            NavItem(Icons.Outlined.FitnessCenter, stringResource(R.string.module_gym), onOpenGym, stringResource(R.string.module_gym_hint))
            NavItem(Icons.Outlined.School, stringResource(R.string.module_studies), onOpenStudies, stringResource(R.string.module_studies_hint))
            NavItem(Icons.AutoMirrored.Outlined.MenuBook, stringResource(R.string.module_diary), onOpenDiary, stringResource(R.string.module_diary_hint))
            SectionTitle(stringResource(R.string.more_tools))
            NavItem(Icons.AutoMirrored.Outlined.Label, stringResource(R.string.tags), onOpenTags)
            NavItem(Icons.Outlined.Settings, stringResource(R.string.settings), onOpenSettings)
            SectionTitle(stringResource(R.string.more_coming_soon))
            listOf(
                Icons.Outlined.FavoriteBorder to R.string.module_health,
            ).forEach { (icon, label) ->
                ListItem(
                    headlineContent = { Text(stringResource(label)) },
                    supportingContent = { Text(stringResource(R.string.coming_soon)) },
                    leadingContent = { Icon(icon, null, tint = MaterialTheme.colorScheme.outline) },
                )
            }
        }
    }
}

@Composable
private fun NavItem(icon: ImageVector, label: String, onClick: () -> Unit, supporting: String? = null) {
    ListItem(
        headlineContent = { Text(label) },
        supportingContent = supporting?.let { { Text(it) } },
        leadingContent = { Icon(icon, null, tint = MaterialTheme.colorScheme.primary) },
        modifier = Modifier.clickable(onClick = onClick),
    )
}

@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val app = context.container
    val themeMode by app.prefs.themeMode.collectAsStateWithLifecycle()
    val dynamic by app.prefs.dynamicColor.collectAsStateWithLifecycle()
    var notificationsOn by remember { mutableStateOf(Reminders.canNotify(context)) }
    LifecycleResumeEffect(Unit) {
        notificationsOn = Reminders.canNotify(context)
        onPauseOrDispose { }
    }
    val scope = rememberCoroutineScope()
    var restoreUri by remember { mutableStateOf<Uri?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) scope.launch {
            val ok = withContext(Dispatchers.IO) { runCatching { BackupManager.export(context, uri) }.isSuccess }
            Toast.makeText(context, if (ok) R.string.backup_done else R.string.backup_failed, Toast.LENGTH_LONG).show()
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        restoreUri = uri
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) } },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState())) {
            SectionTitle(stringResource(R.string.appearance))
            ListItem(
                headlineContent = { Text(stringResource(R.string.theme)) },
                leadingContent = { Icon(Icons.Outlined.Palette, null) },
            )
            ConnectedSelector(
                options = ThemeMode.entries,
                selected = themeMode,
                label = {
                    stringResource(
                        when (it) {
                            ThemeMode.SYSTEM -> R.string.theme_system
                            ThemeMode.LIGHT -> R.string.theme_light
                            ThemeMode.DARK -> R.string.theme_dark
                        }
                    )
                },
                onSelect = app.prefs::setThemeMode,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                ListItem(
                    headlineContent = { Text(stringResource(R.string.dynamic_color)) },
                    supportingContent = { Text(stringResource(R.string.dynamic_color_hint)) },
                    trailingContent = { Switch(checked = dynamic, onCheckedChange = app.prefs::setDynamicColor) },
                )
            }

            SectionTitle(stringResource(R.string.notifications))
            NavItem(
                Icons.Outlined.Notifications,
                stringResource(if (notificationsOn) R.string.notifications_on else R.string.notifications_off),
                onClick = {
                    context.startActivity(
                        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                    )
                },
            )

            MoneyDiarySettings()

            SectionTitle(stringResource(R.string.backup))
            NavItem(
                Icons.Outlined.Backup,
                stringResource(R.string.backup_create),
                onClick = { exportLauncher.launch("orbit-backup-${LocalDate.now()}.zip") },
                supporting = stringResource(R.string.backup_create_hint),
            )
            NavItem(
                Icons.Outlined.Restore,
                stringResource(R.string.backup_restore),
                onClick = { importLauncher.launch(arrayOf("application/zip", "application/octet-stream")) },
                supporting = stringResource(R.string.backup_restore_hint),
            )

            SectionTitle(stringResource(R.string.about))
            ListItem(headlineContent = { Text(stringResource(R.string.version, BuildConfig.VERSION_NAME)) })
        }
    }

    restoreUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { restoreUri = null },
            title = { Text(stringResource(R.string.backup_restore_confirm_title)) },
            text = { Text(stringResource(R.string.backup_restore_confirm_message)) },
            confirmButton = {
                TextButton(onClick = {
                    restoreUri = null
                    scope.launch {
                        val ok = withContext(Dispatchers.IO) { BackupManager.restore(context, uri) }
                        if (!ok) Toast.makeText(context, R.string.restore_failed, Toast.LENGTH_LONG).show()
                    }
                }) { Text(stringResource(R.string.restore)) }
            },
            dismissButton = { TextButton(onClick = { restoreUri = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}
