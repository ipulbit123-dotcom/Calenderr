package id.tsi.imip.workcalendar.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

enum class ShiftPattern(val label: String, val summary: String) {
    REGULAR("Reguler", "07.30–17.30, OFF sesuai hari yang dipilih"),
    THREE_SHIFT("3 Shift 3 Regu", "Pagi 08–16, Sore 16–00, Malam 00–08; rotasi mingguan setelah overshift"),
    TWO_SHIFT("2 Shift 3 Regu", "Pagi 07.30–19.30, Malam 19.30–07.30, lalu OFF; rotasi harian"),
}

/** Satu jenis jam kerja dalam sehari. [code] tampil kecil di sel kalender. */
enum class ShiftSlot(val label: String, val code: String, val start: String, val end: String, val isOff: Boolean = false) {
    REGULAR("Reguler", "R", "07.30", "17.30"),
    PAGI_3("Shift Pagi", "P", "08.00", "16.00"),
    SORE_3("Shift Sore", "S", "16.00", "00.00"),
    MALAM_3("Shift Malam", "M", "00.00", "08.00"),
    PAGI_OVER("Pagi Overshift", "P12", "08.00", "20.00"),
    SORE_OVER("Sore Overshift", "S12", "20.00", "08.00"),
    PAGI_2("Shift Pagi", "P", "07.30", "19.30"),
    MALAM_2("Shift Malam", "M", "19.30", "07.30"),
    OFF("OFF", "", "", "", isOff = true);

    val timeText: String get() = if (isOff) "" else "$start–$end"
}

/**
 * Jadwal shift yang berlaku mulai [startDate] sampai jadwal berikutnya.
 * [refPosition] = posisi pengguna pada [startDate]:
 *  - 3 Shift: 0 Pagi, 1 Sore, 2 Malam
 *  - 2 Shift: 0 Pagi, 1 Malam, 2 OFF
 */
data class ShiftPlan(
    val id: Long,
    val startDate: LocalDate,
    val pattern: ShiftPattern,
    val offDays: Set<DayOfWeek> = setOf(DayOfWeek.TUESDAY),
    val refPosition: Int = 0,
    val overshiftDay: DayOfWeek = DayOfWeek.WEDNESDAY,
) {
    fun describe(): String = when (pattern) {
        ShiftPattern.REGULAR -> "Reguler • OFF ${offDays.sorted().joinToString(", ") { dayShort(it) }.ifEmpty { "-" }}"
        ShiftPattern.THREE_SHIFT -> "3 Shift 3 Regu • mulai ${ShiftCalculator.positionLabels(pattern)[refPosition]} • overshift ${dayShort(overshiftDay)}"
        ShiftPattern.TWO_SHIFT -> "2 Shift 3 Regu • mulai ${ShiftCalculator.positionLabels(pattern)[refPosition]}"
    }
}

data class ShiftInfo(val plan: ShiftPlan, val slot: ShiftSlot, val note: String? = null)

fun dayShort(d: DayOfWeek): String = when (d) {
    DayOfWeek.MONDAY -> "Sen"; DayOfWeek.TUESDAY -> "Sel"; DayOfWeek.WEDNESDAY -> "Rab"
    DayOfWeek.THURSDAY -> "Kam"; DayOfWeek.FRIDAY -> "Jum"; DayOfWeek.SATURDAY -> "Sab"; DayOfWeek.SUNDAY -> "Min"
}

object ShiftCalculator {

    fun positionLabels(p: ShiftPattern): List<String> = when (p) {
        ShiftPattern.THREE_SHIFT -> listOf("Pagi", "Sore", "Malam")
        ShiftPattern.TWO_SHIFT -> listOf("Pagi", "Malam", "OFF")
        ShiftPattern.REGULAR -> listOf("Reguler")
    }

    fun slotFor(plan: ShiftPlan, date: LocalDate): ShiftInfo = when (plan.pattern) {
        ShiftPattern.REGULAR ->
            ShiftInfo(plan, if (date.dayOfWeek in plan.offDays) ShiftSlot.OFF else ShiftSlot.REGULAR)

        ShiftPattern.TWO_SHIFT -> {
            val days = ChronoUnit.DAYS.between(plan.startDate, date)
            val pos = Math.floorMod(plan.refPosition + days, 3L).toInt()
            ShiftInfo(plan, listOf(ShiftSlot.PAGI_2, ShiftSlot.MALAM_2, ShiftSlot.OFF)[pos])
        }

        ShiftPattern.THREE_SHIFT -> {
            // Rotasi terjadi pada hari setelah overshift (default Kamis).
            val rotationDay = plan.overshiftDay.plus(1)
            val firstRotation = plan.startDate.plusDays(1).with(TemporalAdjusters.nextOrSame(rotationDay))
            val weeks = if (date.isBefore(firstRotation)) 0L
            else ChronoUnit.DAYS.between(firstRotation, date) / 7 + 1
            val pos = Math.floorMod(plan.refPosition + weeks, 3L).toInt()
            if (date.dayOfWeek == plan.overshiftDay) {
                when (pos) {
                    0 -> ShiftInfo(plan, ShiftSlot.PAGI_OVER, "Overshift 12 jam")
                    1 -> ShiftInfo(plan, ShiftSlot.SORE_OVER, "Overshift 12 jam (sampai 08.00 besok)")
                    else -> ShiftInfo(plan, ShiftSlot.OFF, "OFF hari overshift")
                }
            } else {
                val slot = listOf(ShiftSlot.PAGI_3, ShiftSlot.SORE_3, ShiftSlot.MALAM_3)[pos]
                val note = if (pos == 2 && date.dayOfWeek == rotationDay && !date.isBefore(firstRotation)) {
                    "Jam 00.00–08.00 hari ini adalah sambungan overshift kemarin"
                } else null
                ShiftInfo(plan, slot, note)
            }
        }
    }
}
