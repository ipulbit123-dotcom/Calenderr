package id.tsi.imip.workcalendar.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId

/** Zona waktu aplikasi: WITA (UTC+8). */
object AppTime {
    val zone: ZoneId = ZoneId.of("Asia/Makassar")
    fun today(): LocalDate = LocalDate.now(zone)
}

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** Dasar periode cuti tahunan. */
enum class LeaveYearBasis { CALENDAR, SERVICE }

enum class LeaveType(val label: String) {
    ANNUAL("Cuti Tahunan"),
    FAMILY("Cuti Family"),
    /** Surat Keterangan Sakit: dicatat terpisah, tidak memotong jatah cuti. */
    SICK("Sakit (SKS)"),
}

enum class HolidayCategory(val label: String) {
    NATIONAL("Libur Nasional"),
    RELIGIOUS("Hari Raya / Hari Besar"),
    CUTI_BERSAMA("Cuti Bersama"),
    COMPANY("Libur Perusahaan"),
}

enum class HolidayStatus(val label: String) { OFFICIAL("Resmi"), ESTIMATE("Perkiraan") }

enum class HolidaySource { BUNDLED, IMPORTED, USER, ESTIMATED }

enum class ScheduleType(val label: String) {
    SPL("SPL"),
    OFF_CHANGE("Perubahan OFF"),
    WORK_EXTRA("Kerja Tambahan"),
}

/** Status tampilan satu tanggal. Warna ARGB dipakai bersama oleh UI dan ekspor PDF. */
enum class DayStatus(val label: String, val argb: Long) {
    WORK("Hari Kerja", 0xFF16A34A),
    OFF("Hari OFF", 0xFF2563EB),
    SPL("SPL", 0xFF7C3AED),
    NATIONAL_HOLIDAY("Libur Nasional", 0xFFDC2626),
    RELIGIOUS_HOLIDAY("Hari Raya", 0xFFEA580C),
    CUTI_BERSAMA("Cuti Bersama", 0xFFDC2626),
    COMPANY_HOLIDAY("Libur Perusahaan", 0xFFDC2626),
    ANNUAL_LEAVE("Cuti Tahunan", 0xFFCA8A04),
    FAMILY_LEAVE("Cuti Family", 0xFFDB2777),
    SICK_LEAVE("Sakit (SKS)", 0xFF0891B2),
}

/** Aturan hari apa saja yang TIDAK dihitung sebagai hari cuti. */
data class LeaveCountRules(
    val excludeOffDays: Boolean,
    val excludeHolidays: Boolean,
    val excludeCutiBersama: Boolean,
)

data class AnnualLeaveConfig(
    val quota: Int = 12,
    val maxPeriods: Int = 2,
    val maxDaysPerPeriod: Int = 6,
    val yearBasis: LeaveYearBasis = LeaveYearBasis.CALENDAR,
    val rules: LeaveCountRules = LeaveCountRules(excludeOffDays = true, excludeHolidays = true, excludeCutiBersama = false),
)

data class FamilyLeaveConfig(
    val quota: Int = 12,
    val cycleMonths: Int = 5,
    /** null = memakai tanggal mulai bekerja. */
    val cycleStart: LocalDate? = null,
    /** true = hak pertama diperoleh setelah satu siklus penuh bekerja. */
    val firstAfterFullCycle: Boolean = true,
    /** Pengguna sudah mengonfirmasi ke HRD bahwa jatah diperbarui tiap siklus. */
    val policyConfirmed: Boolean = false,
    val rules: LeaveCountRules = LeaveCountRules(excludeOffDays = false, excludeHolidays = false, excludeCutiBersama = false),
)

data class NotificationConfig(
    val offDay: Boolean = true,
    val spl: Boolean = true,
    val holiday: Boolean = true,
    val leave: Boolean = true,
    val familyCycle: Boolean = true,
    val lowBalance: Boolean = true,
    val hour: Int = 18,
    val lowThreshold: Int = 2,
)

data class AppSettings(
    val employeeName: String = "",
    val employeeId: String = "",
    val department: String = "",
    val division: String = "",
    /** 0 = belum ada foto; selain itu penanda versi file foto profil. */
    val profilePhotoVersion: Long = 0L,
    val company: String = "PT TSI",
    val location: String = "IMIP, Morowali",
    val workStartDate: LocalDate? = null,
    /** Hari OFF bawaan (dipakai bila belum ada jadwal shift). */
    val offDays: Set<DayOfWeek> = setOf(DayOfWeek.TUESDAY),
    /** Riwayat jadwal shift; masing-masing berlaku mulai tanggalnya sampai jadwal berikutnya. */
    val shiftPlans: List<ShiftPlan> = emptyList(),
    /** Tanggal tutup buku gaji: periode = (tgl+1) bulan lalu s.d. tgl ini bulan berjalan. */
    val payrollCutoffDay: Int = 20,
    /** Libur nasional/hari raya dianggap tidak masuk kerja. */
    val nationalHolidayIsOff: Boolean = true,
    /** Cuti bersama dianggap tidak masuk kerja (untuk swasta sifatnya opsional). */
    val cutiBersamaIsOff: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val annual: AnnualLeaveConfig = AnnualLeaveConfig(),
    val family: FamilyLeaveConfig = FamilyLeaveConfig(),
    val notif: NotificationConfig = NotificationConfig(),
    val holidayUpdateUrl: String = "",
)
