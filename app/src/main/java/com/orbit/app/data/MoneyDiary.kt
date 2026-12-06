package com.orbit.app.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.Flow

/** Months are stored as a single number: year * 12 + (month - 1). */
fun YearMonth.index(): Int = year * 12 + monthValue - 1
fun monthOf(index: Int): YearMonth = YearMonth.of(index / 12, index % 12 + 1)

@Entity(tableName = "money_categories")
data class MoneyCategory(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** Custom name; built-in categories use [builtInKey] and a translated label instead. */
    val name: String = "",
    val builtInKey: String? = null,
    val isIncome: Boolean,
    val color: Int,
)

@Entity(
    tableName = "transactions",
    indices = [Index("date"), Index("categoryId"), Index("recurringId")],
    foreignKeys = [
        ForeignKey(entity = MoneyCategory::class, parentColumns = ["id"], childColumns = ["categoryId"], onDelete = ForeignKey.SET_NULL),
    ],
)
data class MoneyTransaction(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val isIncome: Boolean,
    /** Always positive, in cents. */
    val amountCents: Long,
    /** Epoch day. */
    val date: Long,
    val categoryId: Long? = null,
    /** Where the money was spent, or where income came from. */
    val place: String = "",
    val note: String = "",
    val recurringId: Long? = null,
) {
    val localDate: LocalDate get() = LocalDate.ofEpochDay(date)
}

/** A monthly repeating income or expense (rent, salary...). Generates a transaction each month. */
@Entity(
    tableName = "recurring",
    indices = [Index("categoryId")],
    foreignKeys = [
        ForeignKey(entity = MoneyCategory::class, parentColumns = ["id"], childColumns = ["categoryId"], onDelete = ForeignKey.SET_NULL),
    ],
)
data class RecurringRule(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val isIncome: Boolean,
    val amountCents: Long,
    val categoryId: Long? = null,
    val place: String = "",
    val note: String = "",
    val dayOfMonth: Int,
    val startMonth: Int,
    /** Last month (index) a transaction was created for. */
    val lastGeneratedMonth: Int,
    val active: Boolean = true,
)

@Entity(tableName = "diary_entries", indices = [Index(value = ["date"], unique = true)])
data class DiaryEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: Long,
    /** 1 (awful) to 5 (great), or null. */
    val mood: Int? = null,
    val text: String = "",
    val updatedAt: Long = System.currentTimeMillis(),
) {
    val localDate: LocalDate get() = LocalDate.ofEpochDay(date)
}

@Entity(
    tableName = "diary_photos",
    indices = [Index("entryId")],
    foreignKeys = [
        ForeignKey(entity = DiaryEntry::class, parentColumns = ["id"], childColumns = ["entryId"], onDelete = ForeignKey.CASCADE),
    ],
)
data class DiaryPhoto(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val entryId: Long,
    /** Path relative to the user files folder. */
    val fileName: String,
    val addedAt: Long = System.currentTimeMillis(),
)

data class PhotoCount(val entryId: Long, val count: Int)

@Dao
interface MoneyDao {
    @Query("SELECT * FROM money_categories ORDER BY isIncome, builtInKey IS NULL, id")
    fun observeCategories(): Flow<List<MoneyCategory>>

    @Query("SELECT COUNT(*) FROM money_categories")
    suspend fun countCategories(): Int

    @Insert suspend fun insertCategories(categories: List<MoneyCategory>)
    @Insert suspend fun insertCategory(category: MoneyCategory): Long
    @Update suspend fun updateCategory(category: MoneyCategory)
    @Delete suspend fun deleteCategory(category: MoneyCategory)

    @Query("SELECT * FROM transactions WHERE date BETWEEN :from AND :to ORDER BY date DESC, id DESC")
    fun observeBetween(from: Long, to: Long): Flow<List<MoneyTransaction>>

    @Insert suspend fun insert(t: MoneyTransaction): Long
    @Update suspend fun update(t: MoneyTransaction)
    @Delete suspend fun delete(t: MoneyTransaction)

    @Query("SELECT * FROM recurring ORDER BY isIncome DESC, dayOfMonth")
    fun observeRules(): Flow<List<RecurringRule>>

    @Query("SELECT * FROM recurring WHERE active = 1")
    suspend fun activeRules(): List<RecurringRule>

    @Insert suspend fun insertRule(rule: RecurringRule): Long
    @Update suspend fun updateRule(rule: RecurringRule)
    @Delete suspend fun deleteRule(rule: RecurringRule)
}

@Dao
interface DiaryDao {
    @Query("SELECT * FROM diary_entries ORDER BY date DESC")
    fun observeEntries(): Flow<List<DiaryEntry>>

    @Query("SELECT * FROM diary_entries WHERE date BETWEEN :from AND :to")
    fun observeBetween(from: Long, to: Long): Flow<List<DiaryEntry>>

    @Query("SELECT * FROM diary_entries WHERE date = :date")
    suspend fun getByDate(date: Long): DiaryEntry?

    @Insert suspend fun insert(entry: DiaryEntry): Long
    @Update suspend fun update(entry: DiaryEntry)
    @Delete suspend fun delete(entry: DiaryEntry)

    @Query("SELECT * FROM diary_photos WHERE entryId = :entryId ORDER BY addedAt")
    fun observePhotos(entryId: Long): Flow<List<DiaryPhoto>>

    @Query("SELECT * FROM diary_photos WHERE entryId = :entryId")
    suspend fun photosOf(entryId: Long): List<DiaryPhoto>

    @Query("SELECT entryId, COUNT(*) AS count FROM diary_photos GROUP BY entryId")
    fun observePhotoCounts(): Flow<List<PhotoCount>>

    @Insert suspend fun insertPhoto(photo: DiaryPhoto): Long
    @Delete suspend fun deletePhoto(photo: DiaryPhoto)
}
