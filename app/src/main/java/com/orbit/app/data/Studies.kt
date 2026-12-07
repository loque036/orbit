package com.orbit.app.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import com.orbit.app.backup.BackupManager
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

@Entity(tableName = "subjects")
data class Subject(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val color: Int,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "courses",
    foreignKeys = [ForeignKey(entity = Subject::class, parentColumns = ["id"], childColumns = ["subjectId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("subjectId")],
)
data class Course(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val subjectId: Long,
    val name: String,
    val color: Int,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)

/** A file copied into the app. [courseId] is null when it belongs to the subject itself. */
@Entity(
    tableName = "study_documents",
    foreignKeys = [
        ForeignKey(entity = Subject::class, parentColumns = ["id"], childColumns = ["subjectId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = Course::class, parentColumns = ["id"], childColumns = ["courseId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("subjectId"), Index("courseId")],
)
data class StudyDocument(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val subjectId: Long,
    val courseId: Long? = null,
    val name: String,
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val addedAt: Long = System.currentTimeMillis(),
)

data class SubjectSummary(
    val id: Long,
    val name: String,
    val color: Int,
    @ColumnInfo(name = "courseCount") val courseCount: Int,
    @ColumnInfo(name = "documentCount") val documentCount: Int,
)

data class CourseSummary(
    val id: Long,
    val subjectId: Long,
    val name: String,
    val color: Int,
    val notes: String,
    @ColumnInfo(name = "documentCount") val documentCount: Int,
)

@Dao
interface StudiesDao {
    @Query(
        """SELECT s.id, s.name, s.color,
           (SELECT COUNT(*) FROM courses c WHERE c.subjectId = s.id) AS courseCount,
           (SELECT COUNT(*) FROM study_documents d WHERE d.subjectId = s.id) AS documentCount
           FROM subjects s ORDER BY s.name COLLATE NOCASE"""
    )
    fun observeSubjects(): Flow<List<SubjectSummary>>

    @Query("SELECT * FROM subjects WHERE id = :id")
    fun observeSubject(id: Long): Flow<Subject?>

    @Query("SELECT * FROM courses WHERE id = :id")
    fun observeCourse(id: Long): Flow<Course?>

    @Query(
        """SELECT c.id, c.subjectId, c.name, c.color, c.notes,
           (SELECT COUNT(*) FROM study_documents d WHERE d.courseId = c.id) AS documentCount
           FROM courses c WHERE c.subjectId = :subjectId ORDER BY c.createdAt"""
    )
    fun observeCourses(subjectId: Long): Flow<List<CourseSummary>>

    @Query("SELECT * FROM study_documents WHERE subjectId = :subjectId AND courseId IS NULL ORDER BY addedAt DESC")
    fun observeSubjectDocuments(subjectId: Long): Flow<List<StudyDocument>>

    @Query("SELECT * FROM study_documents WHERE courseId = :courseId ORDER BY addedAt DESC")
    fun observeCourseDocuments(courseId: Long): Flow<List<StudyDocument>>

    @Query("SELECT * FROM study_documents WHERE subjectId = :subjectId")
    suspend fun allDocumentsOfSubject(subjectId: Long): List<StudyDocument>

    @Query("SELECT * FROM study_documents WHERE courseId = :courseId")
    suspend fun documentsOfCourse(courseId: Long): List<StudyDocument>

    @Query("SELECT * FROM subjects WHERE id = :id")
    suspend fun getSubject(id: Long): Subject?

    @Query("SELECT * FROM courses WHERE id = :id")
    suspend fun getCourse(id: Long): Course?

    @Insert suspend fun insertSubject(s: Subject): Long
    @Update suspend fun updateSubject(s: Subject)
    @Delete suspend fun deleteSubject(s: Subject)

    @Insert suspend fun insertCourse(c: Course): Long
    @Update suspend fun updateCourse(c: Course)
    @Delete suspend fun deleteCourse(c: Course)

    @Insert suspend fun insertDocument(d: StudyDocument): Long
    @Update suspend fun updateDocument(d: StudyDocument)
    @Delete suspend fun deleteDocument(d: StudyDocument)
}

class StudiesRepository(private val context: Context, private val db: AppDatabase) {
    private val dao = db.studiesDao()

    val subjects = dao.observeSubjects()
    fun subject(id: Long) = dao.observeSubject(id)
    fun course(id: Long) = dao.observeCourse(id)
    fun courses(subjectId: Long) = dao.observeCourses(subjectId)
    fun subjectDocuments(subjectId: Long) = dao.observeSubjectDocuments(subjectId)
    fun courseDocuments(courseId: Long) = dao.observeCourseDocuments(courseId)

    suspend fun getSubject(id: Long) = dao.getSubject(id)
    suspend fun getCourse(id: Long) = dao.getCourse(id)

    suspend fun saveSubject(s: Subject): Long = if (s.id == 0L) dao.insertSubject(s) else s.id.also { dao.updateSubject(s) }
    suspend fun saveCourse(c: Course): Long = if (c.id == 0L) dao.insertCourse(c) else c.id.also { dao.updateCourse(c) }

    /** Deletes the subject, its courses and every document file under it. */
    suspend fun deleteSubject(s: Subject) {
        val docs = dao.allDocumentsOfSubject(s.id)
        dao.deleteSubject(s)
        docs.forEach { file(it).delete() }
    }

    suspend fun deleteCourse(c: Course) {
        val docs = dao.documentsOfCourse(c.id)
        dao.deleteCourse(c)
        docs.forEach { file(it).delete() }
    }

    suspend fun renameDocument(d: StudyDocument, name: String) = dao.updateDocument(d.copy(name = name))

    suspend fun deleteDocument(d: StudyDocument) {
        dao.deleteDocument(d)
        file(d).delete()
    }

    fun file(d: StudyDocument): File = File(BackupManager.userFiles(context), d.fileName)

    /**
     * Copies picked files into the app, so they keep working if the originals move or are deleted.
     * Returns how many could not be copied.
     */
    suspend fun importDocuments(subjectId: Long, courseId: Long?, uris: List<Uri>): Int = withContext(Dispatchers.IO) {
        var failed = 0
        for (uri in uris) {
            val doc = runCatching { copyIn(subjectId, courseId, uri) }.getOrNull()
            if (doc == null) failed++ else dao.insertDocument(doc)
        }
        failed
    }

    private fun copyIn(subjectId: Long, courseId: Long?, uri: Uri): StudyDocument? {
        val resolver = context.contentResolver
        var displayName: String? = null
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst() && !c.isNull(0)) displayName = c.getString(0)
        }
        val mime = resolver.getType(uri) ?: "application/octet-stream"
        val ext = displayName?.substringAfterLast('.', "")?.takeIf { it.isNotEmpty() && it.length <= 8 }
            ?: MimeTypeMap.getSingleton().getExtensionFromMimeType(mime)
        val relative = "studies/${UUID.randomUUID()}" + (ext?.let { ".${it.lowercase()}" } ?: "")
        val target = File(BackupManager.userFiles(context), relative).apply { parentFile?.mkdirs() }
        val copied = resolver.openInputStream(uri)?.use { input -> target.outputStream().use { input.copyTo(it) } }
        if (copied == null) {
            target.delete()
            return null
        }
        return StudyDocument(
            subjectId = subjectId,
            courseId = courseId,
            name = displayName ?: target.name,
            fileName = relative,
            mimeType = mime,
            sizeBytes = target.length(),
        )
    }
}
