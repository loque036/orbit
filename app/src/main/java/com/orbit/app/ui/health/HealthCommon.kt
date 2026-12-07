package com.orbit.app.ui.health

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.orbit.app.R
import com.orbit.app.ui.diary.MOODS
import java.text.NumberFormat
import java.time.LocalDate
import kotlin.math.max
import kotlin.math.round

/** Colours for the cycle. Pink and teal stay apart for the common kinds of colour blindness. */
object CycleColors {
    @Composable private fun dark() = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    @Composable fun period(): Color = if (dark()) Color(0xFFF06595) else Color(0xFFD6336C)
    @Composable fun fertile(): Color = if (dark()) Color(0xFF38D9A9) else Color(0xFF0C8F6F)
}

/** Single-series bar colour (same validated blue as the money and weight charts). */
@Composable
fun barColor(): Color = if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) Color(0xFF338CED) else Color(0xFF257DE0)

fun formatMinutes(context: Context, minutes: Int): String {
    val h = minutes / 60
    val m = minutes % 60
    return if (h == 0) context.getString(R.string.health_min, m) else context.getString(R.string.health_h_min, h, m)
}

fun formatLitres(ml: Int): String = NumberFormat.getNumberInstance().apply {
    minimumFractionDigits = 0
    maximumFractionDigits = 2
}.format(ml / 1000.0) + " L"

fun formatKg(kg: Double): String = NumberFormat.getNumberInstance().apply {
    minimumFractionDigits = 0
    maximumFractionDigits = 1
}.format(kg) + " kg"

fun formatCount(n: Long): String = NumberFormat.getIntegerInstance().format(n)

fun symptomLabel(key: String): Int = when (key) {
    "cramps" -> R.string.health_symptom_cramps
    "headache" -> R.string.health_symptom_headache
    "bloating" -> R.string.health_symptom_bloating
    "back_pain" -> R.string.health_symptom_back_pain
    "tiredness" -> R.string.health_symptom_tiredness
    "acne" -> R.string.health_symptom_acne
    "nausea" -> R.string.health_symptom_nausea
    "breast_tenderness" -> R.string.health_symptom_breast_tenderness
    "cravings" -> R.string.health_symptom_cravings
    else -> R.string.health_symptom_bad_sleep
}

@Composable
fun HealthCard(
    title: String,
    action: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Card(
        modifier = modifier.padding(horizontal = 16.dp, vertical = 6.dp).fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                if (action != null && onAction != null) TextButton(onClick = onAction) { Text(action) }
                else Spacer(Modifier.height(48.dp))
            }
            Column(Modifier.padding(end = 8.dp)) { content() }
        }
    }
}

/** Five choices, 1 to 5. Tapping the selected one clears it. Emoji for mood, numbers for energy. */
@Composable
fun ScalePicker(value: Int?, labels: List<String>, emoji: Boolean, onChange: (Int?) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        for (v in 1..5) {
            val selected = value == v
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                Box(
                    Modifier
                        .size(48.dp)
                        .clip(if (selected) MaterialShapes.Cookie7Sided.toShape() else CircleShape)
                        .background(if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest)
                        .clickable { onChange(if (selected) null else v) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        if (emoji) MOODS[v - 1] else v.toString(),
                        style = if (emoji) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                    )
                }
                Text(
                    labels[v - 1],
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun SymptomChips(selected: Set<String>, onToggle: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        com.orbit.app.data.Symptoms.ALL.forEach { key ->
            FilterChip(selected = key in selected, onClick = { onToggle(key) }, label = { Text(stringResource(symptomLabel(key))) })
        }
    }
}

/**
 * One series of daily values as thin bars with rounded tops. Tap a bar to read it. Days without a
 * value leave a gap. The title of the card names the series, so there is no legend.
 */
@Composable
fun DailyBarChart(
    days: List<LocalDate>,
    values: Map<LocalDate, Double>,
    format: (Double) -> String,
    dayLabel: (LocalDate) -> String,
    modifier: Modifier = Modifier,
    goal: Double? = null,
    readoutLabel: (LocalDate) -> String = dayLabel,
) {
    val bar = barColor()
    val grid = MaterialTheme.colorScheme.outlineVariant
    val axis = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val measurer = rememberTextMeasurer()
    var selected by remember(days) { mutableIntStateOf(days.lastIndex) }
    val maxV = max(values.values.maxOrNull() ?: 0.0, goal ?: 0.0).takeIf { it > 0 } ?: 1.0
    val sel = days.getOrNull(selected)
    Column(modifier) {
        Text(
            sel?.let { d -> readoutLabel(d) + ": " + (values[d]?.let(format) ?: "–") } ?: "",
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.height(8.dp))
        val description = days.joinToString("; ") { d -> readoutLabel(d) + ": " + (values[d]?.let(format) ?: "–") }
        Canvas(
            Modifier.fillMaxWidth().height(120.dp)
                .semantics { contentDescription = description }
                .pointerInput(days) {
                    detectTapGestures { pos ->
                        val slot = size.width / days.size.toFloat()
                        selected = (pos.x / slot).toInt().coerceIn(0, days.lastIndex)
                    }
                },
        ) {
            val labelH = 16.dp.toPx()
            val bottom = size.height - labelH
            val top = 4.dp.toPx()
            val slot = size.width / days.size
            val w = (slot * 0.45f).coerceAtMost(18.dp.toPx())
            drawLine(grid, Offset(0f, bottom), Offset(size.width, bottom), 1f)
            goal?.let {
                val y = bottom - (it / maxV * (bottom - top)).toFloat()
                drawLine(grid, Offset(0f, y), Offset(size.width, y), 1.5f, StrokeCap.Round, pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(8f, 8f)))
            }
            days.forEachIndexed { i, d ->
                val cx = slot * i + slot / 2
                values[d]?.takeIf { it > 0 }?.let { v ->
                    val h = (v / maxV * (bottom - top)).toFloat().coerceAtLeast(2.dp.toPx())
                    val r = 4.dp.toPx().coerceAtMost(w / 2)
                    val path = Path().apply {
                        addRoundRect(
                            RoundRect(
                                left = cx - w / 2, top = bottom - h, right = cx + w / 2, bottom = bottom,
                                topLeftCornerRadius = CornerRadius(r), topRightCornerRadius = CornerRadius(r),
                                bottomLeftCornerRadius = CornerRadius.Zero, bottomRightCornerRadius = CornerRadius.Zero,
                            )
                        )
                    }
                    drawPath(path, if (i == selected) bar else bar.copy(alpha = 0.55f))
                }
                if (i == selected || days.size <= 7 || i % 2 == days.lastIndex % 2) {
                    val t = measurer.measure(dayLabel(d).take(3), axis)
                    drawText(t, topLeft = Offset(cx - t.size.width / 2f, bottom + 2.dp.toPx()))
                }
            }
            if (selected in days.indices) {
                val cx = slot * selected + slot / 2
                drawRect(grid.copy(alpha = 0.35f), Offset(cx - slot / 2, top), Size(slot, bottom - top))
            }
        }
    }
}

/** Body weight over time as a 2dp line with markers; tap to read a point. */
@Composable
fun WeightLineChart(points: List<Pair<LocalDate, Double>>, dateLabel: (LocalDate) -> String, modifier: Modifier = Modifier) {
    val line = barColor()
    val grid = MaterialTheme.colorScheme.outlineVariant
    val surface = MaterialTheme.colorScheme.surfaceContainer
    val axis = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val measurer = rememberTextMeasurer()
    var selected by remember(points) { mutableIntStateOf(points.lastIndex) }
    val minW = points.minOf { it.second }
    val maxW = points.maxOf { it.second }
    val range = (maxW - minW).takeIf { it > 0 } ?: 1.0
    val sel = points[selected.coerceIn(0, points.lastIndex)]
    Column(modifier) {
        Text("${dateLabel(sel.first)}: ${formatKg(sel.second)}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        val description = points.joinToString("; ") { "${dateLabel(it.first)}: ${formatKg(it.second)}" }
        Canvas(
            Modifier.fillMaxWidth().height(140.dp)
                .semantics { contentDescription = description }
                .pointerInput(points) {
                    detectTapGestures { pos ->
                        val left = 56.dp.toPx()
                        val usable = size.width - left - 8.dp.toPx()
                        selected = if (points.size == 1) 0
                        else round((pos.x - left) / (usable / (points.size - 1))).toInt().coerceIn(0, points.lastIndex)
                    }
                },
        ) {
            val left = 56.dp.toPx()
            val right = size.width - 8.dp.toPx()
            val top = 10.dp.toPx()
            val bottom = size.height - 10.dp.toPx()
            listOf(minW, maxW).distinct().forEach { v ->
                val y = bottom - ((v - minW) / range * (bottom - top)).toFloat()
                drawLine(grid, Offset(left, y), Offset(right, y), 1f)
                val t = measurer.measure(formatKg(v), axis)
                drawText(t, topLeft = Offset(left - t.size.width - 6.dp.toPx(), y - t.size.height / 2f))
            }
            val step = if (points.size > 1) (right - left) / (points.size - 1) else 0f
            val pts = points.mapIndexed { i, p ->
                Offset(if (points.size == 1) (left + right) / 2 else left + step * i, bottom - ((p.second - minW) / range * (bottom - top)).toFloat())
            }
            pts.zipWithNext().forEach { (a, b) -> drawLine(line, a, b, 2.dp.toPx(), StrokeCap.Round) }
            pts.forEachIndexed { i, p ->
                val r = if (i == selected) 6.dp.toPx() else 4.dp.toPx()
                drawCircle(surface, r + 2.dp.toPx(), p)
                drawCircle(line, r, p)
            }
            pts.getOrNull(selected)?.let { drawCircle(line, 9.dp.toPx(), it, style = Stroke(2.dp.toPx())) }
        }
    }
}
