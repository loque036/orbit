package com.orbit.app.health

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.request.AggregateGroupByPeriodRequest
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.Period
import java.time.ZoneId

/** One night of sleep, from Health Connect or logged by hand. [date] is the day you woke up. */
data class SleepNight(
    val date: LocalDate,
    val start: Instant,
    val end: Instant,
    val minutesAsleep: Int,
    val quality: Int? = null,
    val fromHealthConnect: Boolean,
    val logId: Long? = null,
)

data class HeartSummary(val avg: Long, val min: Long, val max: Long)

enum class HcStatus { AVAILABLE, NOT_INSTALLED, UPDATE_REQUIRED }

/**
 * Reads sleep, steps and heart rate that other apps (Mi Fitness, for example) save to Health
 * Connect. Orbit only reads; it never writes to Health Connect.
 */
class HealthConnectSource(private val context: Context) {
    val permissions: Set<String> = setOf(
        HealthPermission.getReadPermission(SleepSessionRecord::class),
        HealthPermission.getReadPermission(StepsRecord::class),
        HealthPermission.getReadPermission(HeartRateRecord::class),
    )

    fun status(): HcStatus = when (HealthConnectClient.getSdkStatus(context)) {
        HealthConnectClient.SDK_AVAILABLE -> HcStatus.AVAILABLE
        HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> HcStatus.UPDATE_REQUIRED
        else -> HcStatus.NOT_INSTALLED
    }

    private val client by lazy { HealthConnectClient.getOrCreate(context) }

    suspend fun granted(): Set<String> =
        if (status() != HcStatus.AVAILABLE) emptySet()
        else runCatching { client.permissionController.getGrantedPermissions() }.getOrDefault(emptySet())

    private fun has(granted: Set<String>, record: kotlin.reflect.KClass<out androidx.health.connect.client.records.Record>) =
        HealthPermission.getReadPermission(record) in granted

    suspend fun sleep(granted: Set<String>, days: Int): List<SleepNight> {
        if (!has(granted, SleepSessionRecord::class)) return emptyList()
        val zone = ZoneId.systemDefault()
        val from = LocalDate.now().minusDays(days.toLong()).atStartOfDay(zone).toInstant()
        return runCatching {
            client.readRecords(
                ReadRecordsRequest(SleepSessionRecord::class, TimeRangeFilter.between(from, Instant.now()))
            ).records.map { r ->
                val total = Duration.between(r.startTime, r.endTime).toMinutes()
                val awake = r.stages
                    .filter { it.stage == SleepSessionRecord.STAGE_TYPE_AWAKE || it.stage == SleepSessionRecord.STAGE_TYPE_OUT_OF_BED }
                    .sumOf { Duration.between(it.startTime, it.endTime).toMinutes() }
                SleepNight(
                    date = r.endTime.atZone(zone).toLocalDate(),
                    start = r.startTime,
                    end = r.endTime,
                    minutesAsleep = (total - awake).toInt().coerceAtLeast(0),
                    fromHealthConnect = true,
                )
            }
        }.getOrDefault(emptyList())
    }

    suspend fun stepsPerDay(granted: Set<String>, days: Int): Map<LocalDate, Long> {
        if (!has(granted, StepsRecord::class)) return emptyMap()
        val start = LocalDate.now().minusDays(days.toLong() - 1).atStartOfDay()
        return runCatching {
            client.aggregateGroupByPeriod(
                AggregateGroupByPeriodRequest(
                    metrics = setOf(StepsRecord.COUNT_TOTAL),
                    timeRangeFilter = TimeRangeFilter.between(start, LocalDateTime.now()),
                    timeRangeSlicer = Period.ofDays(1),
                )
            ).associate { it.startTime.toLocalDate() to (it.result[StepsRecord.COUNT_TOTAL] ?: 0L) }
        }.getOrDefault(emptyMap())
    }

    suspend fun heartRateToday(granted: Set<String>): HeartSummary? {
        if (!has(granted, HeartRateRecord::class)) return null
        return runCatching {
            val r = client.aggregate(
                AggregateRequest(
                    metrics = setOf(HeartRateRecord.BPM_AVG, HeartRateRecord.BPM_MIN, HeartRateRecord.BPM_MAX),
                    timeRangeFilter = TimeRangeFilter.between(LocalDate.now().atStartOfDay(), LocalDateTime.now()),
                )
            )
            val avg = r[HeartRateRecord.BPM_AVG] ?: return@runCatching null
            HeartSummary(avg, r[HeartRateRecord.BPM_MIN] ?: avg, r[HeartRateRecord.BPM_MAX] ?: avg)
        }.getOrNull()
    }

    /** Opens Health Connect's own settings (or its Play Store page when it isn't installed). */
    fun openIntent(): Intent = when (status()) {
        HcStatus.AVAILABLE ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) Intent("android.health.connect.action.HEALTH_HOME_SETTINGS")
            else Intent(HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS)
        else -> Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$PROVIDER&url=healthconnect%3A%2F%2Fonboarding"))
    }

    companion object {
        const val PROVIDER = "com.google.android.apps.healthdata"
    }
}
