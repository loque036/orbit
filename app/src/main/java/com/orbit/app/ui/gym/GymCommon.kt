package com.orbit.app.ui.gym

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DirectionsRun
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.outlined.Accessibility
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material.icons.outlined.SportsGymnastics
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.orbit.app.R
import com.orbit.app.data.Exercise
import java.text.NumberFormat
import java.util.Locale

fun categoryRes(key: String): Int = when (key) {
    "strength" -> R.string.gym_cat_strength
    "cardio" -> R.string.gym_cat_cardio
    "core" -> R.string.gym_cat_core
    "flexibility" -> R.string.gym_cat_flexibility
    "mobility" -> R.string.gym_cat_mobility
    else -> R.string.gym_cat_other
}

fun categoryIcon(key: String): ImageVector = when (key) {
    "strength" -> Icons.Outlined.FitnessCenter
    "cardio" -> Icons.AutoMirrored.Outlined.DirectionsRun
    "core" -> Icons.Outlined.SportsGymnastics
    "flexibility" -> Icons.Outlined.SelfImprovement
    "mobility" -> Icons.Outlined.Accessibility
    else -> Icons.Outlined.Category
}

fun intensityRes(level: Int): Int = when (level) {
    1 -> R.string.gym_intensity_low
    3 -> R.string.gym_intensity_high
    else -> R.string.gym_intensity_medium
}

fun formatKg(kg: Double): String {
    val nf = NumberFormat.getNumberInstance(Locale.getDefault()).apply { maximumFractionDigits = 2 }
    return nf.format(kg) + " kg"
}

fun parseKg(text: String): Double? = text.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it >= 0 }

fun formatDuration(seconds: Long): String {
    val s = seconds.coerceAtLeast(0)
    return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%02d:%02d".format(s / 60, s % 60)
}

/** "3 × 10 · 40 kg · 90 s rest" */
@Composable
fun exercisePlan(e: Exercise): String = buildList {
    add(stringResource(R.string.gym_sets_reps, e.sets, e.reps))
    if (e.usesWeight && e.weightKg != null) add(formatKg(e.weightKg))
    add(stringResource(R.string.gym_rest_seconds, e.restSeconds))
}.joinToString(" · ")

@Composable
fun Stepper(label: String, value: String, onMinus: () -> Unit, onPlus: () -> Unit, modifier: Modifier = Modifier) {
    androidx.compose.foundation.layout.Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(verticalAlignment = Alignment.CenterVertically) {
            FilledTonalIconButton(onClick = onMinus) { Icon(Icons.Filled.Remove, null) }
            Spacer(Modifier.width(4.dp))
            Text(
                value,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(104.dp),
            )
            Spacer(Modifier.width(4.dp))
            FilledTonalIconButton(onClick = onPlus) { Icon(Icons.Filled.Add, null) }
        }
    }
}
