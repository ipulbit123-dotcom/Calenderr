package id.tsi.workcalendar.domain

import id.tsi.workcalendar.data.AppSettings
import id.tsi.workcalendar.data.DayNote
import id.tsi.workcalendar.data.Holiday
import id.tsi.workcalendar.data.HolidayCategory
import id.tsi.workcalendar.data.HolidaySource
import id.tsi.workcalendar.data.LeaveRecord
import id.tsi.workcalendar.data.LeaveType
import id.tsi.workcalendar.data.ScheduleEntry
import id.tsi.workcalendar.data.ScheduleType
import java.time.LocalDate
import java.time.YearMonth

/** Status sebuah tanggal. Urutan enum = prioritas tampilan warna (paling atas menang). */
enum class DayStatus(val label: String, val argb: Long) {
    CUTI_TAHUNAN("Cuti Tahunan", 0xFFF2B705),
    CUTI_FAMILY("Cuti Family", 0xFFE0468C),
    SPL("SPL", 0xFF7B3FC4),
    HARI_RAYA("Hari Raya", 0xFFEF6C00),
    LIBUR_NASIONAL("Libur Nasional", 0xFFD32F2F),
    CUTI_BERSAMA("Cuti Bersama", 0xFFE57373),
    LIBUR_PERUSAHAAN("Libur Perusahaan", 0xFFC62828),
    OFF("OFF", 0xFF1E66D0),
    KERJA("Kerja", 0xFF2E7D32),
}

data class DayInfo(
    val date: LocalDate,
    val statuses: List<DayStatus>,
    val holidays: List<Holiday>,
    val schedules: List<ScheduleEntry>,
    val leave: LeaveRecord?,
    val note: String?,
    /** OFF reguler sesuai hari OFF mingguan. */
    val isRegularOff: Boolean,
    /** OFF efektif setelah memperhitungkan jadwal tukar (KERJA) / OFF tambahan. */
    val isOff: Boolean,
    /** Ada SPL pada tanggal ini. */
    val hasSpl: Boolean,
    /** Pengguna masuk kerja (bukan OFF, bukan cuti, bukan libur yang diliburkan); SPL dihitung kerja. */
    val isWorking: Boolean,
) {
    val primary: DayStatus get() = statuses.first()
    val hasNational get() = holidays.any { it.category == HolidayCategory.NASIONAL }
    val hasCutiBersama get() = holidays.any { it.category == HolidayCategory.CUTI_BERSAMA }
    val hasCompanyHoliday get() = holidays.any { it.category == HolidayCategory.PERUSAHAAN }
    val hasEstimate get() = holidays.any { it.estimate }
}

/**
 * Snapshot data kalender yang sudah diindeks. Semua perhitungan status hari ada di sini
 * (murni Kotlin, bisa diuji unit test tanpa Android).
 */
class CalendarData(
    val settings: AppSettings,
    holidays: List<Holiday>,
    val schedules: List<ScheduleEntry>,
    val leaves: List<LeaveRecord>,
    notes: List<DayNote>,
) {
    val storedHolidays: List<Holiday> = holidays
    private val holidaysByDate: Map<LocalDate, List<Holiday>> = holidays.groupBy { it.date }
    private val schedulesByDate: Map<LocalDate, List<ScheduleEntry>> = schedules.groupBy { it.date }
    private val notesByDate: Map<LocalDate, String> = notes.associate { it.date to it.text }

    /** Tahun yang memiliki data libur nasional resmi/impor (bukan perkiraan, bukan input manual). */
    val officialYears: Set<Int> = holidays
        .filter { it.category == HolidayCategory.NASIONAL && !it.estimate && it.source != HolidaySource.MANUAL }
        .map { it.date.year }.toSet()

    private val estimateCache = HashMap<Int, Map<LocalDate, List<Holiday>>>()

    private fun estimatesFor(year: Int): Map<LocalDate, List<Holiday>> =
        if (year in officialYears) emptyMap()
        else estimateCache.getOrPut(year) { HolidayEstimator.estimate(year).groupBy { it.date } }

    fun isYearOfficial(year: Int) = year in officialYears

    fun holidaysOn(date: LocalDate): List<Holiday> {
        val stored = holidaysByDate[date].orEmpty()
        val est = if (stored.any { it.category == HolidayCategory.NASIONAL }) emptyList()
        else estimatesFor(date.year)[date].orEmpty()
        return stored + est
    }

    fun leaveOn(date: LocalDate): LeaveRecord? = leaves.firstOrNull { it.contains(date) }

    fun info(date: LocalDate): DayInfo {
        val s = settings
        val hol = holidaysOn(date)
        val sch = schedulesByDate[date].orEmpty()
        val leave = leaveOn(date)
        val regularOff = date.dayOfWeek in s.offDays
        val workSwap = sch.any { it.type == ScheduleType.KERJA }
        val extraOff = sch.any { it.type == ScheduleType.OFF }
        val hasSpl = sch.any { it.type == ScheduleType.SPL }
        val isOff = (regularOff && !workSwap) || extraOff

        val national = hol.any { it.category == HolidayCategory.NASIONAL }
        val religious = hol.any { it.category == HolidayCategory.NASIONAL && it.religious }
        val cutiBersama = hol.any { it.category == HolidayCategory.CUTI_BERSAMA }
        val company = hol.any { it.category == HolidayCategory.PERUSAHAAN }

        val holidayOff = isHolidayOff(national, cutiBersama, company)
        val working = hasSpl || (leave == null && !isOff && !holidayOff)

        val statuses = buildList {
            if (leave != null) add(if (leave.type == LeaveType.ANNUAL) DayStatus.CUTI_TAHUNAN else DayStatus.CUTI_FAMILY)
            if (hasSpl) add(DayStatus.SPL)
            if (religious) add(DayStatus.HARI_RAYA)
            if (hol.any { it.category == HolidayCategory.NASIONAL && !it.religious }) add(DayStatus.LIBUR_NASIONAL)
            if (cutiBersama) add(DayStatus.CUTI_BERSAMA)
            if (company) add(DayStatus.LIBUR_PERUSAHAAN)
            if (isOff) add(DayStatus.OFF)
            if (working && !hasSpl) add(DayStatus.KERJA)
            if (isEmpty()) add(DayStatus.KERJA)
        }.distinct().sortedBy { it.ordinal }

        return DayInfo(
            date = date,
            statuses = statuses,
            holidays = hol,
            schedules = sch,
            leave = leave,
            note = notesByDate[date],
            isRegularOff = regularOff,
            isOff = isOff,
            hasSpl = hasSpl,
            isWorking = working,
        )
    }

    private fun isHolidayOff(national: Boolean, cutiBersama: Boolean, company: Boolean): Boolean =
        (national && settings.holidayIsDayOff) || (cutiBersama && settings.cutiBersamaIsDayOff) || company

    fun monthDays(month: YearMonth): List<DayInfo> =
        (1..month.lengthOfMonth()).map { info(month.atDay(it)) }

    data class MonthStats(
        val workDays: Int,
        val offDays: Int,
        val splDays: Int,
        val holidayDays: Int,
        val leaveDays: Int,
    )

    fun monthStats(month: YearMonth): MonthStats {
        val days = monthDays(month)
        return MonthStats(
            workDays = days.count { it.isWorking && !it.hasSpl },
            offDays = days.count { it.isOff && it.leave == null },
            splDays = days.count { it.hasSpl },
            holidayDays = days.count { it.hasNational || it.hasCutiBersama || it.hasCompanyHoliday },
            leaveDays = days.count { it.leave != null },
        )
    }

    /** Tanggal berikutnya (setelah [from]) yang statusnya bukan hari kerja biasa. */
    fun nextNotable(from: LocalDate, maxDays: Int = 90): DayInfo? {
        var d = from.plusDays(1)
        repeat(maxDays) {
            val i = info(d)
            if (i.primary != DayStatus.KERJA || i.schedules.isNotEmpty()) return i
            d = d.plusDays(1)
        }
        return null
    }

    /** Semua hari libur (tersimpan + perkiraan) dalam rentang. */
    fun holidaysBetween(from: LocalDate, to: LocalDate): List<Holiday> {
        val result = ArrayList<Holiday>()
        var d = from
        while (!d.isAfter(to)) {
            result += holidaysOn(d)
            d = d.plusDays(1)
        }
        return result
    }
}
