package com.orbit.app.data

import android.content.Context
import com.orbit.app.health.MedReminders
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class HealthRepository(private val context: Context, db: AppDatabase) {
    private val dao = db.healthDao()
    /** Day updates read and then write the row, so they must not overlap (fast taps on "+ water"). */
    private val dayLock = Mutex()

    val periodDays = dao.observePeriodDays()
    val cycle: Flow<CycleInfo> = periodDays.map { CycleInfo.from(it, LocalDate.now()) }

    suspend fun togglePeriodDay(date: LocalDate, logged: Boolean) {
        if (logged) dao.deletePeriodDay(date.toEpochDay()) else dao.upsertPeriodDay(PeriodDay(date.toEpochDay()))
    }

    suspend fun setFlow(date: LocalDate, flow: Int) = dao.upsertPeriodDay(PeriodDay(date.toEpochDay(), flow))

    fun day(date: LocalDate) = dao.observeDay(date.toEpochDay())
    fun days(from: LocalDate, to: LocalDate) = dao.observeDays(from.toEpochDay(), to.toEpochDay())

    private suspend fun updateDay(date: LocalDate, change: (HealthDay) -> HealthDay) = dayLock.withLock {
        val current = dao.getDay(date.toEpochDay()) ?: HealthDay(date.toEpochDay())
        dao.upsertDay(change(current))
    }

    suspend fun addWater(date: LocalDate, ml: Int) = updateDay(date) { it.copy(waterMl = (it.waterMl + ml).coerceAtLeast(0)) }
    suspend fun setMood(date: LocalDate, mood: Int?) = updateDay(date) { it.copy(mood = mood) }
    suspend fun setEnergy(date: LocalDate, energy: Int?) = updateDay(date) { it.copy(energy = energy) }
    suspend fun setNotes(date: LocalDate, notes: String) = updateDay(date) { it.copy(notes = notes) }
    suspend fun toggleSymptom(date: LocalDate, key: String) = updateDay(date) { d ->
        val set = d.symptomSet.toMutableSet().apply { if (!add(key)) remove(key) }
        d.copy(symptoms = Symptoms.ALL.filter { it in set }.joinToString(","))
    }

    val weights = dao.observeWeights()
    suspend fun addWeight(date: LocalDate, kg: Double) = dao.insertWeight(WeightEntry(date = date.toEpochDay(), kg = kg))
    suspend fun deleteWeight(w: WeightEntry) = dao.deleteWeight(w)

    fun sleepLogs(fromMillis: Long) = dao.observeSleepLogs(fromMillis)
    suspend fun addSleep(log: SleepLog) = dao.insertSleep(log)
    suspend fun deleteSleep(log: SleepLog) = dao.deleteSleep(log)

    val medications = dao.observeMedications()
    fun doses(date: LocalDate) = dao.observeDoses(date.toEpochDay())

    suspend fun saveMedication(m: Medication) {
        val old = if (m.id == 0L) null else dao.getMedication(m.id)
        old?.let { MedReminders.cancel(context, it) }
        val id = if (m.id == 0L) dao.insertMedication(m) else m.id.also { dao.updateMedication(m) }
        MedReminders.schedule(context, m.copy(id = id))
    }

    suspend fun deleteMedication(m: Medication) {
        MedReminders.cancel(context, m)
        dao.deleteMedication(m)
    }

    suspend fun getMedication(id: Long) = dao.getMedication(id)

    suspend fun setDoseTaken(medicationId: Long, date: LocalDate, minute: Int, taken: Boolean) {
        if (taken) dao.insertDose(MedicationDose(medicationId = medicationId, date = date.toEpochDay(), minute = minute))
        else dao.deleteDose(medicationId, date.toEpochDay(), minute)
    }

    suspend fun rescheduleMedications() = dao.activeMedications().forEach { MedReminders.schedule(context, it) }
}
