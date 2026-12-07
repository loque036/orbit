package com.orbit.app.ui.gym

import android.Manifest
import android.content.pm.PackageManager
import android.media.AudioManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.orbit.app.R
import com.orbit.app.container
import com.orbit.app.gym.Phase
import kotlinx.coroutines.delay

@Composable
fun WorkoutScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val engine = context.container.workout
    val state by engine.state.collectAsStateWithLifecycle()
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var confirmFinish by rememberSaveable { mutableStateOf(false) }
    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
    var sawWorkout by remember { mutableStateOf(state != null) }

    // Keep the screen on while training.
    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            if (engine.tick()) restOverBuzz(context)
            delay(200)
        }
    }
    LaunchedEffect(state) {
        if (state != null) sawWorkout = true
        // The workout ended (finished or all sets done): go back.
        if (state == null && sawWorkout) onBack()
    }

    val s = state
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(s?.name ?: stringResource(R.string.module_gym), fontWeight = FontWeight.SemiBold)
                        s?.let {
                            Text(
                                stringResource(R.string.gym_exercise_of, it.exerciseIndex + 1, it.plan.size) + " · " +
                                    formatDuration((now - it.startedAt) / 1000),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, null) } },
                actions = { if (s != null) TextButton(onClick = { confirmFinish = true }) { Text(stringResource(R.string.gym_finish)) } },
            )
        },
    ) { padding ->
        if (s == null) {
            Box(Modifier.padding(padding).fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.gym_no_workout), style = MaterialTheme.typography.bodyLarge)
            }
            return@Scaffold
        }
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            LinearWavyProgressIndicator(
                progress = { s.completedSets.toFloat() / s.totalSets.coerceAtLeast(1) },
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            )
            Text(
                when (s.phase) {
                    Phase.RESTING -> stringResource(R.string.gym_next_up, s.current.name)
                    else -> s.current.name
                },
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Text(
                stringResource(R.string.gym_set_of, s.setNumber, s.current.sets),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(16.dp))

            // The big timer
            Box(Modifier.size(260.dp), contentAlignment = Alignment.Center) {
                when (s.phase) {
                    Phase.RESTING -> {
                        val total = s.restTotalMs.coerceAtLeast(1).toFloat()
                        val left = (s.restEndsAt - now).coerceAtLeast(0)
                        CircularWavyProgressIndicator(progress = { (left / total).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxSize())
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(stringResource(R.string.gym_rest), style = MaterialTheme.typography.titleMedium)
                            Text(formatDuration((left + 999) / 1000), style = MaterialTheme.typography.displayLarge, fontWeight = FontWeight.Bold)
                        }
                    }
                    Phase.WORKING -> {
                        val spin = rememberInfiniteTransition(label = "spin")
                        val angle by spin.animateFloat(0f, 360f, infiniteRepeatable(tween(12_000, easing = LinearEasing), RepeatMode.Restart), label = "angle")
                        Box(
                            Modifier.fillMaxSize().rotate(angle)
                                .background(MaterialTheme.colorScheme.primaryContainer, MaterialShapes.Cookie12Sided.toShape())
                        )
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(stringResource(R.string.gym_working), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                            Text(
                                formatDuration((now - s.setStartedAt) / 1000),
                                style = MaterialTheme.typography.displayLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                    Phase.READY -> {
                        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerHigh, MaterialShapes.Cookie12Sided.toShape()))
                        Text(stringResource(R.string.gym_ready), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Spacer(Modifier.height(16.dp))

            // Main action
            when (s.phase) {
                Phase.READY -> Button(
                    onClick = engine::startSet,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp),
                ) {
                    Icon(Icons.Filled.PlayArrow, null)
                    Text(stringResource(R.string.gym_start_set), style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = 8.dp))
                }
                Phase.WORKING -> Button(
                    onClick = engine::finishSet,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp),
                ) {
                    Icon(Icons.Filled.Check, null)
                    Text(stringResource(R.string.gym_finish_set), style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = 8.dp))
                }
                Phase.RESTING -> Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    FilledTonalButton(onClick = { engine.addRest(15) }, modifier = Modifier.weight(1f).heightIn(min = 64.dp)) {
                        Text(stringResource(R.string.gym_add_15s), style = MaterialTheme.typography.titleMedium)
                    }
                    Button(onClick = engine::skipRest, modifier = Modifier.weight(1f).heightIn(min = 64.dp)) {
                        Icon(Icons.Filled.SkipNext, null)
                        Text(stringResource(R.string.gym_skip_rest), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 4.dp))
                    }
                }
            }
            Spacer(Modifier.height(16.dp))

            // This set's reps and weight (for the next set while resting)
            Card(
                shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Stepper(stringResource(R.string.gym_reps), s.reps.toString(), { engine.setReps(s.reps - 1) }, { engine.setReps(s.reps + 1) })
                    if (s.current.usesWeight) {
                        val w = s.weightKg ?: 0.0
                        Stepper(stringResource(R.string.gym_weight), formatKg(w), { engine.setWeight((w - 2.5).coerceAtLeast(0.0)) }, { engine.setWeight(w + 2.5) })
                    }
                }
            }
            if (s.current.material.isNotBlank() || s.current.objective.isNotBlank()) {
                Text(
                    listOf(s.current.objective, s.current.material).filter { it.isNotBlank() }.joinToString(" · "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }
            if (s.plan.size > 1) TextButton(onClick = engine::skipExercise, modifier = Modifier.padding(top = 8.dp)) {
                Text(stringResource(R.string.gym_skip_exercise))
            }
            Spacer(Modifier.height(32.dp))
        }
    }

    if (confirmFinish) AlertDialog(
        onDismissRequest = { confirmFinish = false },
        title = { Text(stringResource(R.string.gym_finish_title)) },
        text = { Text(stringResource(if ((s?.completedSets ?: 0) > 0) R.string.gym_finish_message else R.string.gym_finish_empty_message)) },
        confirmButton = { TextButton(onClick = { confirmFinish = false; engine.finish() }) { Text(stringResource(R.string.gym_finish)) } },
        dismissButton = { TextButton(onClick = { confirmFinish = false }) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Vibrate and beep when a rest ends while the workout screen is open. */
private fun restOverBuzz(context: android.content.Context) {
    val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        context.getSystemService(VibratorManager::class.java).defaultVibrator
    } else {
        @Suppress("DEPRECATION") context.getSystemService(Vibrator::class.java)
    }
    vibrator?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 400, 200, 400), -1))
    runCatching {
        val tone = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 90)
        tone.startTone(ToneGenerator.TONE_PROP_BEEP2, 500)
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ tone.release() }, 800)
    }
}
