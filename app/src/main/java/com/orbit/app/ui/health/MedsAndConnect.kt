package com.orbit.app.ui.health

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Medication
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.orbit.app.R
import com.orbit.app.container
import com.orbit.app.data.Medication
import com.orbit.app.health.HcStatus
import com.orbit.app.ui.appViewModel
import com.orbit.app.ui.components.EmptyText
import com.orbit.app.ui.components.Fmt
import com.orbit.app.ui.components.SectionTitle
import com.orbit.app.ui.components.TimePickerModal
import kotlinx.coroutines.launch

@Composable
fun MedicationsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val app = context.container
    val meds by app.health.medications.collectAsStateWithLifecycle(initialValue = emptyList())
    var editing by remember { mutableStateOf<Medication?>(null) }
    var creating by rememberSaveable { mutableStateOf(false) }
    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}

    fun save(m: Medication) {
        app.appScope.launch { app.health.saveMedication(m) }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.health_medications)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) } },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { creating = true },
                icon = { Icon(Icons.Filled.Add, null) },
                text = { Text(stringResource(R.string.health_med_new)) },
            )
        },
    ) { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize()) {
            if (meds.isEmpty()) item { EmptyText(stringResource(R.string.health_no_medications)) }
            items(meds, key = { it.id }) { m ->
                ListItem(
                    headlineContent = { Text(m.name) },
                    supportingContent = {
                        Text(
                            (listOf(m.dose) + m.minutes.map { Fmt.time(context, it) })
                                .filter { it.isNotBlank() }
                                .joinToString(" · ")
                                .ifEmpty { stringResource(R.string.health_med_no_times) }
                        )
                    },
                    leadingContent = {
                        Icon(
                            Icons.Outlined.Medication, null,
                            tint = if (m.active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                        )
                    },
                    trailingContent = {
                        Switch(checked = m.active, onCheckedChange = { save(m.copy(active = it)) })
                    },
                    modifier = Modifier.clickable { editing = m },
                )
            }
            item { Spacer(Modifier.height(96.dp)) }
        }
    }

    if (creating || editing != null) {
        MedicationDialog(
            med = editing,
            onDismiss = { creating = false; editing = null },
            onSave = { save(it); creating = false; editing = null },
            onDelete = { m -> app.appScope.launch { app.health.deleteMedication(m) }; editing = null },
        )
    }
}

@Composable
private fun MedicationDialog(med: Medication?, onDismiss: () -> Unit, onSave: (Medication) -> Unit, onDelete: (Medication) -> Unit) {
    val context = LocalContext.current
    var name by rememberSaveable { mutableStateOf(med?.name ?: "") }
    var dose by rememberSaveable { mutableStateOf(med?.dose ?: "") }
    val times = remember { mutableStateListOf<Int>().apply { addAll(med?.minutes ?: listOf(9 * 60)) } }
    var pickTime by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (med == null) R.string.health_med_new else R.string.health_med_edit)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name, onValueChange = { name = it }, singleLine = true,
                    label = { Text(stringResource(R.string.health_med_name)) }, modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = dose, onValueChange = { dose = it }, singleLine = true,
                    label = { Text(stringResource(R.string.health_med_dose)) }, modifier = Modifier.fillMaxWidth(),
                )
                Text(stringResource(R.string.health_med_times), style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    times.sorted().forEach { t ->
                        InputChip(
                            selected = false,
                            onClick = { times.remove(t) },
                            label = { Text(Fmt.time(context, t)) },
                            trailingIcon = { Icon(Icons.Filled.Close, stringResource(R.string.delete)) },
                        )
                    }
                    AssistChip(
                        onClick = { pickTime = true },
                        label = { Text(stringResource(R.string.health_med_add_time)) },
                        leadingIcon = { Icon(Icons.Filled.Add, null) },
                    )
                }
                if (med != null) {
                    TextButton(onClick = { confirmDelete = true }) {
                        Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank(), onClick = {
                val csv = times.distinct().sorted().joinToString(",")
                onSave((med ?: Medication(name = "")).copy(name = name.trim(), dose = dose.trim(), times = csv))
            }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
    if (pickTime) TimePickerModal(9 * 60, onDismiss = { pickTime = false }) { if (it !in times) times += it; pickTime = false }
    if (confirmDelete && med != null) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text(stringResource(R.string.health_med_delete_title)) },
        text = { Text(stringResource(R.string.health_med_delete_message, med.name)) },
        confirmButton = { TextButton(onClick = { confirmDelete = false; onDelete(med) }) { Text(stringResource(R.string.delete)) } },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Connects Health Connect and explains how to get Mi Fitness data into it. */
@Composable
fun HealthConnectScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val app = context.container
    val vm = appViewModel { HealthViewModel(it) }
    LifecycleResumeEffect(Unit) {
        vm.refresh()
        onPauseOrDispose { }
    }
    val hc by vm.hc.collectAsStateWithLifecycle()
    val request = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) { vm.refresh() }
    val goal by app.prefs.waterGoalMl.collectAsStateWithLifecycle()
    val glass by app.prefs.glassMl.collectAsStateWithLifecycle()

    fun openHealthConnect() {
        try {
            context.startActivity(app.healthConnect.openIntent())
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, R.string.health_hc_cannot_open, Toast.LENGTH_SHORT).show()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.health_connect_title)) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) } },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState())) {
            val (statusText, ok) = when {
                !hc.loaded -> "" to false
                hc.status == HcStatus.NOT_INSTALLED -> stringResource(R.string.health_hc_not_installed) to false
                hc.status == HcStatus.UPDATE_REQUIRED -> stringResource(R.string.health_hc_update) to false
                hc.granted.isEmpty() -> stringResource(R.string.health_hc_not_connected) to false
                hc.granted.size < app.healthConnect.permissions.size -> stringResource(R.string.health_hc_partly) to true
                else -> stringResource(R.string.health_hc_connected) to true
            }
            if (hc.loaded) ListItem(
                headlineContent = { Text(statusText, fontWeight = FontWeight.SemiBold) },
                leadingContent = {
                    Icon(
                        if (ok) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline, null,
                        tint = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                    )
                },
            )
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                when (hc.status) {
                    HcStatus.AVAILABLE -> {
                        if (hc.granted.size < app.healthConnect.permissions.size) {
                            Button(onClick = { request.launch(app.healthConnect.permissions) }, modifier = Modifier.fillMaxWidth()) {
                                Text(stringResource(R.string.health_connect_button))
                            }
                        }
                        OutlinedButton(onClick = { openHealthConnect() }, modifier = Modifier.fillMaxWidth()) {
                            Text(stringResource(R.string.health_hc_open))
                        }
                    }
                    else -> if (hc.loaded) Button(onClick = { openHealthConnect() }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(if (hc.status == HcStatus.UPDATE_REQUIRED) R.string.health_hc_get_update else R.string.health_hc_install))
                    }
                }
            }

            SectionTitle(stringResource(R.string.health_mi_title))
            Text(
                stringResource(R.string.health_mi_steps),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            Text(
                stringResource(R.string.health_mi_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp),
            )

            SectionTitle(stringResource(R.string.health_water))
            WaterSetting(stringResource(R.string.health_water_goal), goal, listOf(1500, 2000, 2500, 3000)) { app.prefs.setWaterGoal(it) }
            WaterSetting(stringResource(R.string.health_water_glass), glass, listOf(200, 250, 330, 500)) { app.prefs.setGlass(it) }
            Spacer(Modifier.height(32.dp))
        }
    }
}

@Composable
private fun WaterSetting(label: String, value: Int, options: List<Int>, onPick: (Int) -> Unit) {
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.height(8.dp))
        com.orbit.app.ui.components.ConnectedSelector(
            options = options,
            selected = options.firstOrNull { it == value } ?: options[1],
            label = { if (it >= 1000) formatLitres(it) else "$it ml" },
            onSelect = onPick,
        )
    }
}
