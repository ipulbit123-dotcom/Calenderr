package id.tsi.workcalendar.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

class Converters {
    @TypeConverter
    fun fromDate(value: LocalDate?): String? = value?.toString()

    @TypeConverter
    fun toDate(value: String?): LocalDate? = value?.let { LocalDate.parse(it) }
}

@Dao
interface ScheduleDao {
    @Query("SELECT * FROM schedules ORDER BY date, time")
    fun observeAll(): Flow<List<ScheduleEntry>>

    @Query("SELECT * FROM schedules ORDER BY date, time")
    suspend fun getAll(): List<ScheduleEntry>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: ScheduleEntry): Long

    @Insert
    suspend fun insertAll(items: List<ScheduleEntry>)

    @Delete
    suspend fun delete(entry: ScheduleEntry)

    @Query("DELETE FROM schedules")
    suspend fun clear()
}

@Dao
interface HolidayDao {
    @Query("SELECT * FROM holidays ORDER BY date")
    fun observeAll(): Flow<List<Holiday>>

    @Query("SELECT * FROM holidays ORDER BY date")
    suspend fun getAll(): List<Holiday>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(holiday: Holiday): Long

    @Insert
    suspend fun insertAll(items: List<Holiday>)

    @Update
    suspend fun update(holiday: Holiday)

    @Delete
    suspend fun delete(holiday: Holiday)

    @Query("DELETE FROM holidays WHERE source = :source")
    suspend fun deleteBySource(source: String)

    @Query("DELETE FROM holidays WHERE source != :keepSource AND date >= :from AND date <= :to")
    suspend fun deleteNonManualInRange(keepSource: String, from: LocalDate, to: LocalDate)

    @Query("DELETE FROM holidays")
    suspend fun clear()
}

@Dao
interface LeaveDao {
    @Query("SELECT * FROM leaves ORDER BY startDate DESC")
    fun observeAll(): Flow<List<LeaveRecord>>

    @Query("SELECT * FROM leaves ORDER BY startDate DESC")
    suspend fun getAll(): List<LeaveRecord>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(leave: LeaveRecord): Long

    @Insert
    suspend fun insertAll(items: List<LeaveRecord>)

    @Delete
    suspend fun delete(leave: LeaveRecord)

    @Query("DELETE FROM leaves")
    suspend fun clear()
}

@Dao
interface NoteDao {
    @Query("SELECT * FROM notes ORDER BY date")
    fun observeAll(): Flow<List<DayNote>>

    @Query("SELECT * FROM notes ORDER BY date")
    suspend fun getAll(): List<DayNote>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(note: DayNote)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<DayNote>)

    @Query("DELETE FROM notes WHERE date = :date")
    suspend fun deleteByDate(date: LocalDate)

    @Query("DELETE FROM notes")
    suspend fun clear()
}

@Database(
    entities = [ScheduleEntry::class, Holiday::class, LeaveRecord::class, DayNote::class],
    version = 1,
    exportSchema = false,
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun scheduleDao(): ScheduleDao
    abstract fun holidayDao(): HolidayDao
    abstract fun leaveDao(): LeaveDao
    abstract fun noteDao(): NoteDao

    companion object {
        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "work_calendar.db").build()
    }
}
