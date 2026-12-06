package com.orbit.app.data

import android.content.Context
import com.orbit.app.backup.BackupManager
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

class DiaryRepository(private val db: AppDatabase, private val context: Context) {
    private val dao = db.diaryDao()

    val entries: Flow<List<DiaryEntry>> = dao.observeEntries()
    val photoCounts: Flow<List<PhotoCount>> = dao.observePhotoCounts()

    fun entriesBetween(from: LocalDate, to: LocalDate) = dao.observeBetween(from.toEpochDay(), to.toEpochDay())
    fun photos(entryId: Long) = dao.observePhotos(entryId)

    suspend fun getByDate(date: LocalDate): DiaryEntry? = dao.getByDate(date.toEpochDay())

    /** Saves and returns the entry with its id. */
    suspend fun save(entry: DiaryEntry): DiaryEntry {
        val e = entry.copy(updatedAt = System.currentTimeMillis())
        return if (e.id == 0L) e.copy(id = dao.insert(e)) else e.also { dao.update(it) }
    }

    suspend fun delete(entry: DiaryEntry) {
        dao.photosOf(entry.id).forEach { photoFile(it).delete() }
        dao.delete(entry)
    }

    suspend fun addPhoto(entryId: Long, fileName: String) = dao.insertPhoto(DiaryPhoto(entryId = entryId, fileName = fileName))

    suspend fun deletePhoto(photo: DiaryPhoto) {
        photoFile(photo).delete()
        dao.deletePhoto(photo)
    }

    suspend fun photoCount(entryId: Long): Int = dao.photosOf(entryId).size

    fun photoFile(photo: DiaryPhoto): File = File(BackupManager.userFiles(context), photo.fileName)
}
