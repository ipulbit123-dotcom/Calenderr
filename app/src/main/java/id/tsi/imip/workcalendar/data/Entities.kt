package id.tsi.imip.workcalendar.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.TypeConverter
import id.tsi.imip.workcalendar.domain.HolidayCategory
import id.tsi.imip.workcalendar.domain.HolidaySource
import id.tsi.imip.workcalendar.domain.HolidayStatus
import id.tsi.imip.workcalendar.domain.LeaveType
import id.tsi.imip.workcalendar.domain.ScheduleType
import java.time.LocalDate

@Entity(tableName = "holidays")
data class Holiday(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: LocalDate,
    val name: String,
    val category: HolidayCategory,
    val status: HolidayStatus = HolidayStatus.OFFICIAL,
    val source: HolidaySource = HolidaySource.BUNDLED,
)

@Entity(tableName = "schedules")
data class ScheduleEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: LocalDate,
    val type: ScheduleType,
    val title: String = "",
    val note: String = "",
    val startTime: String = "",
    val endTime: String = "",
)

@Entity(tableName = "notes")
data class DayNote(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: LocalDate,
    val text: String,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "leaves")
data class LeaveRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: LeaveType,
    val startDate: LocalDate,
    val endDate: LocalDate,
    /** Jumlah hari cuti terpakai, dihitung saat disimpan sesuai aturan yang berlaku. */
    val days: Int,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis(),
)

class Converters {
    @TypeConverter
    fun dateToString(value: LocalDate?): String? = value?.toString()

    @TypeConverter
    fun stringToDate(value: String?): LocalDate? = value?.let { LocalDate.parse(it) }
}
