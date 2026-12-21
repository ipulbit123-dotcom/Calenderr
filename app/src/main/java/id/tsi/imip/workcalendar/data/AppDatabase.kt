package id.tsi.imip.workcalendar.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface HolidayDao {
    @Query("SELECT * FROM holidays ORDER BY date")
    fun observeAll(): Flow<List<Holiday>>

    @Query("SELECT * FROM holidays ORDER BY date")
    suspend fun getAll(): List<Holiday>

    @Insert
    suspend fun insertAll(items: List<Holiday>)

    @Upsert
    suspend fun upsert(item: Holiday)

    @Delete
    suspend fun delete(item: Holiday)

    @Query("DELETE FROM holidays WHERE source = :source")
    suspend fun deleteBySource(source: String)

    @Query("DELETE FROM holidays WHERE source != 'USER' AND substr(date, 1, 4) IN (:years)")
    suspend fun deleteNonUserInYears(years: List<String>)

    @Query("SELECT DISTINCT substr(date, 1, 4) FROM holidays WHERE source = :source")
    suspend fun yearsWithSource(source: String): List<String>

    @Query("DELETE FROM holidays")
    suspend fun clear()
}

@Dao
interface ScheduleDao {
    @Query("SELECT * FROM schedules ORDER BY date, id")
    fun observeAll(): Flow<List<ScheduleEntry>>

    @Query("SELECT * FROM schedules ORDER BY date, id")
    suspend fun getAll(): List<ScheduleEntry>

    @Upsert
    suspend fun upsert(item: ScheduleEntry)

    @Insert
    suspend fun insertAll(items: List<ScheduleEntry>)

    @Delete
    suspend fun delete(item: ScheduleEntry)

    @Query("DELETE FROM schedules WHERE date = :date AND type IN ('OFF_CHANGE', 'WORK_EXTRA')")
    suspend fun clearOverrides(date: String)

    @Query("DELETE FROM schedules")
    suspend fun clear()
}

@Dao
interface NoteDao {
    @Query("SELECT * FROM notes ORDER BY date, createdAt")
    fun observeAll(): Flow<List<DayNote>>

    @Query("SELECT * FROM notes ORDER BY date, createdAt")
    suspend fun getAll(): List<DayNote>

    @Upsert
    suspend fun upsert(item: DayNote)

    @Insert
    suspend fun insertAll(items: List<DayNote>)

    @Delete
    suspend fun delete(item: DayNote)

    @Query("DELETE FROM notes")
    suspend fun clear()
}

@Dao
interface LeaveDao {
    @Query("SELECT * FROM leaves ORDER BY startDate")
    fun observeAll(): Flow<List<LeaveRecord>>

    @Query("SELECT * FROM leaves ORDER BY startDate")
    suspend fun getAll(): List<LeaveRecord>

    @Upsert
    suspend fun upsert(item: LeaveRecord)

    @Insert
    suspend fun insertAll(items: List<LeaveRecord>)

    @Delete
    suspend fun delete(item: LeaveRecord)

    @Query("DELETE FROM leaves")
    suspend fun clear()
}

@Database(
    entities = [Holiday::class, ScheduleEntry::class, DayNote::class, LeaveRecord::class],
    version = 1,
    exportSchema = false,
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun holidayDao(): HolidayDao
    abstract fun scheduleDao(): ScheduleDao
    abstract fun noteDao(): NoteDao
    abstract fun leaveDao(): LeaveDao

    companion object {
        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "work_calendar.db").build()
    }
}
