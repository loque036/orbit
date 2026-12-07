package com.orbit.app.ui.health

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.orbit.app.AppContainer
import com.orbit.app.health.HcStatus
import com.orbit.app.health.HeartSummary
import com.orbit.app.health.SleepNight
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** What Health Connect gave us on the last refresh. */
data class HcData(
    val status: HcStatus = HcStatus.NOT_INSTALLED,
    val granted: Set<String> = emptySet(),
    val loaded: Boolean = false,
    val steps: Map<LocalDate, Long> = emptyMap(),
    val heart: HeartSummary? = null,
    val sleep: List<SleepNight> = emptyList(),
) {
    val connected get() = status == HcStatus.AVAILABLE && granted.isNotEmpty()
}

class HealthViewModel(private val app: AppContainer) : ViewModel() {
    private val _hc = MutableStateFlow(HcData())
    val hc: StateFlow<HcData> = _hc

    val cycle = app.health.cycle.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val sleepFrom = LocalDate.now().minusDays(SLEEP_DAYS.toLong()).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

    /** Health Connect nights plus the ones logged by hand; a logged night only counts where Health Connect has none. */
    val nights: StateFlow<List<SleepNight>> = combine(_hc, app.health.sleepLogs(sleepFrom)) { hc, logs ->
        val zone = ZoneId.systemDefault()
        val manual = logs.map {
            SleepNight(
                date = Instant.ofEpochMilli(it.end).atZone(zone).toLocalDate(),
                start = Instant.ofEpochMilli(it.start),
                end = Instant.ofEpochMilli(it.end),
                minutesAsleep = ((it.end - it.start) / 60_000).toInt(),
                quality = it.quality,
                fromHealthConnect = false,
                logId = it.id,
            )
        }
        (hc.sleep + manual).sortedByDescending { it.end }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun refresh() {
        viewModelScope.launch {
            val source = app.healthConnect
            val status = source.status()
            val granted = source.granted()
            _hc.value = HcData(
                status = status,
                granted = granted,
                loaded = true,
                steps = source.stepsPerDay(granted, 7),
                heart = source.heartRateToday(granted),
                sleep = source.sleep(granted, SLEEP_DAYS),
            )
        }
    }

    companion object {
        const val SLEEP_DAYS = 30

        /** Minutes asleep per wake-up day; Health Connect wins over a hand-logged night on the same day. */
        fun sleepPerDay(nights: List<SleepNight>): Map<LocalDate, Int> {
            val hc = nights.filter { it.fromHealthConnect }.groupBy { it.date }.mapValues { (_, n) -> n.sumOf { it.minutesAsleep } }
            val manual = nights.filter { !it.fromHealthConnect }.groupBy { it.date }.mapValues { (_, n) -> n.sumOf { it.minutesAsleep } }
            return manual + hc
        }
    }
}
