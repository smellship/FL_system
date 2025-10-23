package com.example.fl_system.data

import android.content.Context
import androidx.room.*
import com.example.fl_system.util.DateConverter
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

@Entity(tableName = "day_entries")
data class DayEntry(
    @PrimaryKey val date: LocalDate,
    val content: String = "",
    val isMenstruation: Boolean = false
)

@Entity(tableName = "memos")
data class Memo(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: LocalDate,
    val text: String,
    val reminderTime: Long
)

@Entity(tableName = "anniversaries")
data class Anniversary(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val startDate: LocalDate,
    val periodValue: Int,
    val periodUnit: PeriodUnit,
    val color: Int
)

enum class PeriodUnit { WEEK, MONTH, YEAR }


@Dao
interface DayEntryDao {
    @Query("SELECT * FROM day_entries WHERE date = :date")
    fun getEntryByDate(date: LocalDate): Flow<DayEntry?>
    @Query("SELECT * FROM day_entries WHERE date >= :startDate AND date <= :endDate")
    fun getEntriesInRange(startDate: LocalDate, endDate: LocalDate): Flow<List<DayEntry>>
    @Query("SELECT * FROM day_entries WHERE isMenstruation = 1 ORDER BY date ASC")
    fun getAllMenstruationEntries(): Flow<List<DayEntry>>
    @Upsert suspend fun upsertEntry(entry: DayEntry)
}

@Dao
interface MemoDao {
    @Query("SELECT * FROM memos WHERE date = :date ORDER BY reminderTime ASC")
    fun getMemosForDate(date: LocalDate): Flow<List<Memo>>
    @Query("SELECT * FROM memos WHERE date >= :startDate AND date <= :endDate")
    fun getMemosInRange(startDate: LocalDate, endDate: LocalDate): Flow<List<Memo>>
    @Insert suspend fun insert(memo: Memo): Long
    @Delete suspend fun delete(memo: Memo)
}

@Dao
interface AnniversaryDao {
    @Query("SELECT * FROM anniversaries")
    fun getAllAnniversaries(): Flow<List<Anniversary>>
    @Insert suspend fun insert(anniversary: Anniversary): Long
    @Delete suspend fun delete(anniversary: Anniversary)
}

class PeriodUnitConverter {
    @TypeConverter fun fromPeriodUnit(value: PeriodUnit): String = value.name
    @TypeConverter fun toPeriodUnit(value: String): PeriodUnit = PeriodUnit.valueOf(value)
}

@Database(
    entities = [DayEntry::class, Memo::class, Anniversary::class],
    version = 3,
    exportSchema = false
)
@TypeConverters(DateConverter::class, PeriodUnitConverter::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dayEntryDao(): DayEntryDao
    abstract fun memoDao(): MemoDao
    abstract fun anniversaryDao(): AnniversaryDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "app.db"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}