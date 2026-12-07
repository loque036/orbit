package com.orbit.app.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

/** One day of a period. [date] is an epoch day. [flow] is 1 light, 2 medium, 3 heavy. */
@Entity(tableName = "period_days")
data class PeriodDay(@PrimaryKey val date: Long, val flow: Int = 2)

/** Everything logged by hand for one day, except periods, weight and sleep. */
@Entity(tableName = "health_days")
data class HealthDay(
    @PrimaryKey val date: Long,
    val waterMl: Int = 0,
    /** 1 to 5, or null if not logged. */
    val mood: Int? = null,
    val energy: Int? = null,
    /** Comma-separated keys from [Symptoms.ALL]. */
    val symptoms: String = "",
    val notes: String = "",
) {
    val symptomSet: Set<String> get() = symptoms.split(',').filter { it.isNotBlank() }.toSet()
    val localDate: LocalDate get() = LocalDate.ofEpochDay(date)
}

object Symptoms {
    val ALL = listOf(
        "cramps", "headache", "bloating", "back_pain", "tiredness",
        "acne", "nausea", "breast_tenderness", "cravings", "bad_sleep",
    )
}

@Entity(tableName = "weights", indices = [Index("date")])
data class WeightEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: Long,
    val kg: Double,
)

/** Sleep logged by hand. Sleep from Health Connect is read live and not stored. */
@Entity(tableName = "sleep_logs", indices = [Index("end")])
data class SleepLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val start: Long,
    val end: Long,
    /** 1 to 5, or null. */
    val quality: Int? = null,
)

@Entity(tableName = "medications")
data class Medication(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val dose: String = "",
    /** Reminder times as minutes of the day, comma-separated and sorted. */
    val times: String = "",
    val active: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
) {
    val minutes: List<Int> get() = times.split(',').mapNotNull { it.trim().toIntOrNull() }.sorted()
}

@Entity(
    tableName = "medication_doses",
    foreignKeys = [ForeignKey(entity = Medication::class, parentColumns = ["id"], childColumns = ["medicationId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index(value = ["medicationId", "date", "minute"], unique = true), Index("date")],
)
data class MedicationDose(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val medicationId: Long,
    val date: Long,
    val minute: Int,
    val takenAt: Long = System.currentTimeMillis(),
)

@Dao
interface HealthDao {
    @Query("SELECT * FROM period_days ORDER BY date")
    fun observePeriodDays(): Flow<List<PeriodDay>>

    @Upsert suspend fun upsertPeriodDay(d: PeriodDay)

    @Query("DELETE FROM period_days WHERE date = :date")
    suspend fun deletePeriodDay(date: Long)

    @Query("SELECT * FROM health_days WHERE date = :date")
    fun observeDay(date: Long): Flow<HealthDay?>

    @Query("SELECT * FROM health_days WHERE date = :date")
    suspend fun getDay(date: Long): HealthDay?

    @Query("SELECT * FROM health_days WHERE date BETWEEN :from AND :to ORDER BY date")
    fun observeDays(from: Long, to: Long): Flow<List<HealthDay>>

    @Upsert suspend fun upsertDay(d: HealthDay)

    @Query("SELECT * FROM weights ORDER BY date, id")
    fun observeWeights(): Flow<List<WeightEntry>>

    @Insert suspend fun insertWeight(w: WeightEntry): Long
    @Delete suspend fun deleteWeight(w: WeightEntry)

    @Query("SELECT * FROM sleep_logs WHERE `end` >= :from ORDER BY `end` DESC")
    fun observeSleepLogs(from: Long): Flow<List<SleepLog>>

    @Insert suspend fun insertSleep(s: SleepLog): Long
    @Delete suspend fun deleteSleep(s: SleepLog)

    @Query("SELECT * FROM medications ORDER BY active DESC, name COLLATE NOCASE")
    fun observeMedications(): Flow<List<Medication>>

    @Query("SELECT * FROM medications WHERE active = 1")
    suspend fun activeMedications(): List<Medication>

    @Query("SELECT * FROM medications WHERE id = :id")
    suspend fun getMedication(id: Long): Medication?

    @Insert suspend fun insertMedication(m: Medication): Long
    @Update suspend fun updateMedication(m: Medication)
    @Delete suspend fun deleteMedication(m: Medication)

    @Query("SELECT * FROM medication_doses WHERE date = :date")
    fun observeDoses(date: Long): Flow<List<MedicationDose>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertDose(d: MedicationDose): Long

    @Query("DELETE FROM medication_doses WHERE medicationId = :medicationId AND date = :date AND minute = :minute")
    suspend fun deleteDose(medicationId: Long, date: Long, minute: Int)
}

/** What a calendar day means for the cycle. */
enum class CycleDayKind { PERIOD, PREDICTED_PERIOD, FERTILE, OVULATION }

data class CycleInfo(
    /** Logged periods, oldest first, as first and last day. */
    val periods: List<ClosedRange<LocalDate>>,
    val averageCycle: Int,
    val averagePeriod: Int,
    /** True when the averages come from your own data (2 or more periods). */
    val personal: Boolean,
    /** Day of the current cycle, starting at 1, or null with no data. */
    val cycleDay: Int?,
    val nextPeriod: LocalDate?,
    /** Days the period is late, 0 if not. */
    val lateDays: Int,
    val ovulation: LocalDate?,
    val fertile: ClosedRange<LocalDate>?,
    private val kinds: Map<LocalDate, CycleDayKind>,
) {
    fun kindOf(date: LocalDate): CycleDayKind? = kinds[date]

    companion object {
        const val DEFAULT_CYCLE = 28
        const val DEFAULT_PERIOD = 5
        private const val LUTEAL = 14

        /**
         * Groups logged days into periods (a gap of one day still counts as the same period),
         * averages the last six cycles and predicts the next three.
         */
        fun from(days: List<PeriodDay>, today: LocalDate): CycleInfo {
            val dates = days.map { LocalDate.ofEpochDay(it.date) }.sorted()
            val periods = mutableListOf<ClosedRange<LocalDate>>()
            for (d in dates) {
                val last = periods.lastOrNull()
                if (last != null && !d.isAfter(last.endInclusive.plusDays(2))) {
                    periods[periods.lastIndex] = last.start..d
                } else {
                    periods += d..d
                }
            }
            val kinds = HashMap<LocalDate, CycleDayKind>()
            dates.forEach { kinds[it] = CycleDayKind.PERIOD }
            if (periods.isEmpty()) {
                return CycleInfo(periods, DEFAULT_CYCLE, DEFAULT_PERIOD, false, null, null, 0, null, null, kinds)
            }
            val gaps = periods.zipWithNext { a, b -> (b.start.toEpochDay() - a.start.toEpochDay()).toInt() }
                .filter { it in 15..60 }
                .takeLast(6)
            val avgCycle = if (gaps.isEmpty()) DEFAULT_CYCLE else gaps.average().let { Math.round(it).toInt() }
            val lengths = periods.takeLast(6).map { (it.endInclusive.toEpochDay() - it.start.toEpochDay() + 1).toInt() }
            val avgPeriod = if (periods.size < 2) maxOf(lengths.last(), DEFAULT_PERIOD).coerceAtMost(10)
            else lengths.average().let { Math.round(it).toInt() }.coerceIn(1, 10)

            val lastStart = periods.last().start
            val expected = lastStart.plusDays(avgCycle.toLong())
            val late = if (today.isAfter(expected)) (today.toEpochDay() - expected.toEpochDay()).toInt() else 0
            // When late, keep predicting from today so the calendar still shows something useful.
            val next = if (late > 0) today else expected
            val cycleDay = (today.toEpochDay() - lastStart.toEpochDay() + 1).toInt().takeIf { it >= 1 }

            // A period that is still going on: show its remaining days as expected.
            val lastLogged = periods.last().endInclusive
            if (!lastLogged.isBefore(today.minusDays(1))) {
                for (k in 0 until avgPeriod) {
                    val d = lastStart.plusDays(k.toLong())
                    if (d.isAfter(lastLogged)) kinds.putIfAbsent(d, CycleDayKind.PREDICTED_PERIOD)
                }
            }

            var ovulation: LocalDate? = null
            var fertile: ClosedRange<LocalDate>? = null
            // Fertile window of the current cycle, then three predicted cycles.
            for (i in 0..2) {
                val start = next.plusDays(avgCycle.toLong() * i)
                for (k in 0 until avgPeriod) kinds.putIfAbsent(start.plusDays(k.toLong()), CycleDayKind.PREDICTED_PERIOD)
                val ov = start.minusDays(LUTEAL.toLong())
                if (ov.isAfter(lastStart.plusDays(avgPeriod.toLong()))) {
                    for (k in -5..1) {
                        val d = ov.plusDays(k.toLong())
                        if (kinds[d] == null) kinds[d] = if (k == 0) CycleDayKind.OVULATION else CycleDayKind.FERTILE
                    }
                    if (ovulation == null && !ov.plusDays(1).isBefore(today)) {
                        ovulation = ov
                        fertile = ov.minusDays(5)..ov.plusDays(1)
                    }
                }
            }
            return CycleInfo(
                periods = periods,
                averageCycle = avgCycle,
                averagePeriod = avgPeriod,
                personal = gaps.isNotEmpty(),
                cycleDay = cycleDay,
                nextPeriod = next,
                lateDays = late,
                ovulation = ovulation,
                fertile = fertile,
                kinds = kinds,
            )
        }
    }
}
