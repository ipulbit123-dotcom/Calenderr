package id.tsi.workcalendar.domain

import id.tsi.workcalendar.data.Holiday
import id.tsi.workcalendar.data.HolidayCategory
import id.tsi.workcalendar.data.HolidaySource
import java.time.LocalDate

/**
 * Perkiraan hari libur untuk tahun yang data resminya (SKB 3 Menteri) belum tersedia.
 *
 * Hanya hari libur yang tanggalnya bisa dihitung pasti secara astronomis/kalender Masehi
 * yang diperkirakan. Hari raya Islam (Hijriah), Imlek, Nyepi, dan Waisak TIDAK dikarang
 * karena bergantung pada penetapan pemerintah. Semua hasil ditandai `estimate = true`.
 */
object HolidayEstimator {

    fun estimate(year: Int): List<Holiday> {
        val easter = easterSunday(year)
        fun h(date: LocalDate, name: String, religious: Boolean) = Holiday(
            id = -(date.toEpochDay()), // id negatif = tidak tersimpan di database
            date = date,
            name = "$name (perkiraan)",
            category = HolidayCategory.NASIONAL,
            religious = religious,
            estimate = true,
            source = HolidaySource.ESTIMATE,
        )
        return listOf(
            h(LocalDate.of(year, 1, 1), "Tahun Baru Masehi", false),
            h(easter.minusDays(2), "Wafat Yesus Kristus", true),
            h(easter, "Kebangkitan Yesus Kristus (Paskah)", true),
            h(LocalDate.of(year, 5, 1), "Hari Buruh Internasional", false),
            h(easter.plusDays(39), "Kenaikan Yesus Kristus", true),
            h(LocalDate.of(year, 6, 1), "Hari Lahir Pancasila", false),
            h(LocalDate.of(year, 8, 17), "Proklamasi Kemerdekaan RI", false),
            h(LocalDate.of(year, 12, 25), "Hari Raya Natal", true),
        ).sortedBy { it.date }
    }

    /** Algoritma Gregorian anonim (Meeus/Jones/Butcher) untuk Minggu Paskah. */
    fun easterSunday(year: Int): LocalDate {
        val a = year % 19
        val b = year / 100
        val c = year % 100
        val d = b / 4
        val e = b % 4
        val f = (b + 8) / 25
        val g = (b - f + 1) / 3
        val h = (19 * a + b - d - g + 15) % 30
        val i = c / 4
        val k = c % 4
        val l = (32 + 2 * e + 2 * i - h - k) % 7
        val m = (a + 11 * h + 22 * l) / 451
        val month = (h + l - 7 * m + 114) / 31
        val day = ((h + l - 7 * m + 114) % 31) + 1
        return LocalDate.of(year, month, day)
    }
}
