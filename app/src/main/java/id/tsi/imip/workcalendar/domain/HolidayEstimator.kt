package id.tsi.imip.workcalendar.domain

import id.tsi.imip.workcalendar.data.Holiday
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Perkiraan untuk tahun yang belum memiliki data resmi.
 * HANYA hari libur bertanggal tetap (Masehi). Hari raya yang mengikuti kalender
 * Hijriah, Imlek, Saka, atau Paskah sengaja tidak diperkirakan.
 */
object HolidayEstimator {
    fun fixedDateEstimates(year: Int): List<Holiday> = listOf(
        est(year, 1, 1, "Tahun Baru $year Masehi", HolidayCategory.NATIONAL),
        est(year, 5, 1, "Hari Buruh Internasional", HolidayCategory.NATIONAL),
        est(year, 6, 1, "Hari Lahir Pancasila", HolidayCategory.NATIONAL),
        est(year, 8, 17, "Proklamasi Kemerdekaan RI", HolidayCategory.NATIONAL),
        est(year, 12, 25, "Kelahiran Yesus Kristus (Natal)", HolidayCategory.RELIGIOUS),
    )

    private fun est(y: Int, m: Int, d: Int, name: String, c: HolidayCategory) = Holiday(
        id = -(y * 10000L + m * 100L + d),
        date = LocalDate.of(y, m, d),
        name = name,
        category = c,
        status = HolidayStatus.ESTIMATE,
        source = HolidaySource.ESTIMATED,
    )
}

val ID_LOCALE: Locale = Locale.forLanguageTag("id-ID")
private val FULL = DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", ID_LOCALE)
private val SHORT = DateTimeFormatter.ofPattern("EEE, d MMM yyyy", ID_LOCALE)
private val DAY_MONTH = DateTimeFormatter.ofPattern("d MMM", ID_LOCALE)
private val MONTH_YEAR = DateTimeFormatter.ofPattern("MMMM yyyy", ID_LOCALE)

fun LocalDate.fullDate(): String = format(FULL)
fun LocalDate.shortDate(): String = format(SHORT)
fun LocalDate.dayMonth(): String = format(DAY_MONTH)
fun java.time.YearMonth.label(): String = format(MONTH_YEAR).replaceFirstChar { it.uppercase() }
