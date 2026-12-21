package id.tsi.workcalendar.data

import java.time.DayOfWeek
import java.time.LocalDate

enum class ThemeMode(val label: String) { SYSTEM("Ikuti sistem"), LIGHT("Terang"), DARK("Gelap") }

/** Cara menentukan "tahun cuti" untuk jatah cuti tahunan. */
enum class AnnualYearMode(val label: String) {
    CALENDAR("Tahun kalender (Jan–Des)"),
    ANNIVERSARY("Ulang tahun masa kerja"),
}

/** Cara menghitung hari cuti family. */
enum class FamilyCountMode(val label: String) {
    SAME_AS_ANNUAL("Sama seperti cuti tahunan"),
    CALENDAR_DAYS("Semua hari kalender"),
}

/**
 * Semua pengaturan aplikasi. Nilai default mengikuti informasi dari pengguna;
 * aturan yang belum dikonfirmasi perusahaan bisa diubah di layar Pengaturan.
 */
data class AppSettings(
    // Profil
    val employeeName: String = "",
    val company: String = "PT TSI",
    val location: String = "IMIP, Morowali",
    /** Tanggal mulai bekerja. Default hari = 16, bulan & tahun diatur pengguna. */
    val startDate: LocalDate? = null,

    // Jadwal kerja
    val offDays: Set<DayOfWeek> = setOf(DayOfWeek.TUESDAY),
    /** Tanggal merah nasional dianggap libur (tidak masuk kerja). */
    val holidayIsDayOff: Boolean = true,
    /** Cuti bersama dianggap libur (bagi swasta sifatnya opsional). */
    val cutiBersamaIsDayOff: Boolean = false,

    // Cuti tahunan
    val annualQuota: Int = 12,
    val annualMaxPerPeriod: Int = 6,
    val annualMaxPeriods: Int = 2,
    val annualYearMode: AnnualYearMode = AnnualYearMode.CALENDAR,
    /** Masa tunggu (bulan) sejak mulai bekerja sebelum cuti tahunan bisa dipakai. 0 = langsung. */
    val annualWaitMonths: Int = 0,

    // Aturan penghitungan hari cuti (dipakai cuti tahunan; cuti family bisa ikut)
    val countExcludeOff: Boolean = true,
    val countExcludeNational: Boolean = true,
    val countExcludeCutiBersama: Boolean = false,
    val countExcludeCompany: Boolean = true,

    // Cuti family
    val familyQuota: Int = 12,
    val familyCycleMonths: Int = 5,
    /** Awal siklus cuti family. null = sama dengan tanggal mulai bekerja. */
    val familyCycleStart: LocalDate? = null,
    /** Jatah family diperbarui setiap siklus (perlu konfirmasi kebijakan). */
    val familyRenewEachCycle: Boolean = true,
    /** Pengguna sudah mengonfirmasi kebijakan cuti family ke perusahaan. */
    val familyPolicyConfirmed: Boolean = false,
    val familyCountMode: FamilyCountMode = FamilyCountMode.SAME_AS_ANNUAL,

    // Notifikasi
    val notifOff: Boolean = true,
    val notifSpl: Boolean = true,
    val notifHoliday: Boolean = true,
    val notifLeave: Boolean = true,
    val notifFamily: Boolean = true,
    val notifLowLeave: Boolean = true,
    val lowLeaveThreshold: Int = 2,
    /** Jam pengingat harian (WITA). */
    val reminderHour: Int = 19,

    // Tampilan
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
) {
    val effectiveFamilyCycleStart: LocalDate? get() = familyCycleStart ?: startDate
}
