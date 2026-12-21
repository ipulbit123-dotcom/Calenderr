package id.tsi.imip.workcalendar.domain

import id.tsi.imip.workcalendar.data.Holiday
import id.tsi.imip.workcalendar.data.LeaveRecord
import id.tsi.imip.workcalendar.data.ScheduleEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class CalendarEngineTest {

    private fun d(s: String) = LocalDate.parse(s)

    private val holidays2026 = listOf(
        Holiday(1, d("2026-12-25"), "Natal", HolidayCategory.RELIGIOUS),
        Holiday(2, d("2026-12-24"), "Cuti Bersama Natal", HolidayCategory.CUTI_BERSAMA),
        Holiday(3, d("2026-08-17"), "Kemerdekaan", HolidayCategory.NATIONAL),
    )

    private fun engine(
        settings: AppSettings = AppSettings(workStartDate = d("2026-01-16")),
        holidays: List<Holiday> = holidays2026,
        schedules: List<ScheduleEntry> = emptyList(),
        leaves: List<LeaveRecord> = emptyList(),
    ) = CalendarEngine(settings, holidays, schedules, emptyList(), leaves)

    @Test
    fun tuesdayIsRegularOff() {
        val e = engine()
        // 22 Des 2026 = Selasa
        assertEquals(DayStatus.OFF, e.dayInfo(d("2026-12-22")).status)
        assertEquals(DayStatus.WORK, e.dayInfo(d("2026-12-21")).status)
    }

    @Test
    fun splIsNotOff() {
        val e = engine(schedules = listOf(ScheduleEntry(1, d("2026-12-22"), ScheduleType.SPL, "SPL")))
        val info = e.dayInfo(d("2026-12-22"))
        assertEquals(DayStatus.SPL, info.status)
        assertTrue(info.isWorkingDay)
        assertEquals(CountCategory.SPL, info.countCategory)
    }

    @Test
    fun overridesChangeOffDay() {
        val e = engine(
            schedules = listOf(
                ScheduleEntry(1, d("2026-12-22"), ScheduleType.WORK_EXTRA),
                ScheduleEntry(2, d("2026-12-23"), ScheduleType.OFF_CHANGE),
            )
        )
        assertEquals(DayStatus.WORK, e.dayInfo(d("2026-12-22")).status)
        assertEquals(DayStatus.OFF, e.dayInfo(d("2026-12-23")).status)
    }

    @Test
    fun holidayColorsAndWorkingFlag() {
        val e = engine()
        assertEquals(DayStatus.RELIGIOUS_HOLIDAY, e.dayInfo(d("2026-12-25")).status)
        assertEquals(DayStatus.NATIONAL_HOLIDAY, e.dayInfo(d("2026-08-17")).status)
        // cuti bersama default: tetap masuk kerja
        assertTrue(e.dayInfo(d("2026-12-24")).isWorkingDay)
        assertFalse(e.dayInfo(d("2026-12-25")).isWorkingDay)
    }

    @Test
    fun leaveCountExcludesOffAndHolidaysByDefault() {
        val e = engine()
        // 21–27 Des 2026: Sen..Min. Selasa 22 OFF, Jumat 25 Natal -> 7 - 2 = 5 (24 cuti bersama tetap dihitung)
        assertEquals(5, e.countLeaveDays(d("2026-12-21"), d("2026-12-27"), e.settings.annual.rules))
        // semua hari kalender
        assertEquals(7, e.countLeaveDays(d("2026-12-21"), d("2026-12-27"), LeaveCountRules(false, false, false)))
    }

    @Test
    fun annualMaxSixPerPeriodAndTwoPeriods() {
        val e = engine()
        val tooLong = e.validateLeave(LeaveType.ANNUAL, d("2026-03-02"), d("2026-03-10"))
        assertFalse(tooLong.ok) // 9 hari kalender, 7 hari dihitung (tanpa 2 Selasa) > 6

        val l1 = LeaveRecord(1, LeaveType.ANNUAL, d("2026-03-02"), d("2026-03-08"), 6)
        val l2 = LeaveRecord(2, LeaveType.ANNUAL, d("2026-06-01"), d("2026-06-08"), 6)
        val e2 = engine(leaves = listOf(l1, l2))
        val s = e2.annualSummary(d("2026-07-01"))
        assertEquals(12, s.used)
        assertEquals(0, s.remaining)
        assertEquals(2, s.periodsUsed)
        val third = e2.validateLeave(LeaveType.ANNUAL, d("2026-09-07"), d("2026-09-07"))
        assertFalse(third.ok)
    }

    @Test
    fun annualExampleFromSpec() {
        val l1 = LeaveRecord(1, LeaveType.ANNUAL, d("2026-03-02"), d("2026-03-08"), 6)
        val e = engine(leaves = listOf(l1))
        assertEquals(6, e.annualSummary(d("2026-04-01")).remaining)
        val v = e.validateLeave(LeaveType.ANNUAL, d("2026-06-01"), d("2026-06-08"))
        // 1 Juni libur Pancasila tidak ada di data uji ini; 2 Juni Selasa OFF -> 7 hari dihitung > 6
        assertFalse(v.ok)
        val v2 = e.validateLeave(LeaveType.ANNUAL, d("2026-06-03"), d("2026-06-08"))
        assertEquals(6, v2.days) // 3..8 Juni (Rab..Sen), tidak ada Selasa
        assertTrue(v2.ok)
    }

    @Test
    fun overlapRejected() {
        val l1 = LeaveRecord(1, LeaveType.ANNUAL, d("2026-03-02"), d("2026-03-05"), 3)
        val e = engine(leaves = listOf(l1))
        assertFalse(e.validateLeave(LeaveType.FAMILY, d("2026-03-04"), d("2026-03-06")).ok)
    }

    @Test
    fun familyCycleEveryFiveMonthsFromWorkStart() {
        val e = engine() // mulai 16 Jan 2026
        assertNull(e.familyWindowIndex(d("2026-06-15")))
        assertEquals(1, e.familyWindowIndex(d("2026-06-16")))
        assertEquals(d("2026-06-16"), e.familyEntitlementDate(1))
        assertEquals(d("2026-11-16"), e.familyEntitlementDate(2))
        assertEquals(d("2027-04-16"), e.familyEntitlementDate(3))
        assertTrue(e.isFamilyEntitlementDate(d("2026-11-16")))

        val sum = e.familySummary(d("2026-12-21"))
        assertEquals(d("2026-11-16"), sum.windowStart)
        assertEquals(d("2027-04-15"), sum.windowEnd)
        assertEquals(d("2027-04-16"), sum.nextEntitlement)
        assertEquals(12, sum.remaining)
    }

    @Test
    fun familyNotAvailableBeforeFirstCycle() {
        val e = engine()
        val v = e.validateLeave(LeaveType.FAMILY, d("2026-03-02"), d("2026-03-04"))
        assertFalse(v.ok)
        val s = e.familySummary(d("2026-03-01"))
        assertFalse(s.available)
        assertEquals(d("2026-06-16"), s.nextEntitlement)
    }

    @Test
    fun familyUsageReducesRemainingWithinCycle() {
        val l = LeaveRecord(1, LeaveType.FAMILY, d("2026-12-01"), d("2026-12-10"), 10)
        val e = engine(leaves = listOf(l))
        assertEquals(2, e.familySummary(d("2026-12-21")).remaining)
        assertFalse(e.validateLeave(LeaveType.FAMILY, d("2027-01-04"), d("2027-01-06")).ok) // 3 > 2
        assertEquals(12, e.familySummary(d("2027-04-16")).remaining) // siklus baru
    }

    @Test
    fun serviceYearBasis() {
        val s = AppSettings(workStartDate = d("2026-01-16"), annual = AnnualLeaveConfig(yearBasis = LeaveYearBasis.SERVICE))
        val e = engine(settings = s)
        assertEquals(d("2026-01-16") to d("2027-01-15"), e.annualPeriodRange(d("2026-12-21")))
        assertEquals(d("2025-01-16") to d("2026-01-15"), e.annualPeriodRange(d("2026-01-10")))
    }

    @Test
    fun estimatesOnlyForYearsWithoutOfficialData() {
        val e = engine()
        assertTrue(e.holidaysOn(d("2026-01-01")).isEmpty()) // 2026 punya data resmi (uji) tanpa 1 Jan
        val est = e.holidaysOn(d("2030-08-17"))
        assertEquals(1, est.size)
        assertEquals(HolidayStatus.ESTIMATE, est.first().status)
        assertTrue(e.holidaysOn(d("2030-03-01")).isEmpty())
    }

    @Test
    fun monthStatsDecember2026() {
        val e = engine()
        val st = e.monthStats(YearMonth.of(2026, 12))
        // Selasa Des 2026: 1, 8, 15, 22, 29 = 5 OFF; 25 Natal libur; sisanya kerja
        assertEquals(5, st.off)
        assertEquals(1, st.holidayOff)
        assertEquals(31 - 5 - 1, st.work)
    }

    @Test
    fun payrollPeriodCutoff20() {
        val e = engine()
        assertEquals(d("2026-11-21") to d("2026-12-20"), e.payrollPeriod(d("2026-12-20")))
        assertEquals(d("2026-12-21") to d("2027-01-20"), e.payrollPeriod(d("2026-12-21")))
        assertEquals(d("2026-12-21") to d("2027-01-20"), e.payrollPeriod(d("2027-01-05")))
        assertEquals(d("2027-01-21") to d("2027-02-20"), e.payrollPeriodFor(YearMonth.of(2027, 2)))
    }

    @Test
    fun payrollSplTotals() {
        val spl = listOf(
            ScheduleEntry(1, d("2026-12-20"), ScheduleType.SPL, "SPL", startTime = "07.00", endTime = "15.00"), // periode lalu
            ScheduleEntry(2, d("2026-12-22"), ScheduleType.SPL, "SPL", startTime = "07.30", endTime = "16.00"), // 8j30
            ScheduleEntry(3, d("2027-01-05"), ScheduleType.SPL, "SPL", startTime = "19:00", endTime = "07:00"), // 12j lewat malam
            ScheduleEntry(4, d("2027-01-20"), ScheduleType.SPL, "SPL"), // tanpa jam
        )
        val p = engine(schedules = spl).payrollSummary(d("2026-12-25"))
        assertEquals(3, p.splDays)
        assertEquals(8 * 60 + 30 + 12 * 60, p.totalMinutes)
        assertEquals(1, p.entriesWithoutTime)
        assertEquals(YearMonth.of(2027, 1), p.payMonth)
    }

    @Test
    fun splTimeParsing() {
        assertEquals("07.30", SplTime.normalize("7.30"))
        assertEquals("07.30", SplTime.normalize("07:30"))
        assertEquals("07.30", SplTime.normalize("0730"))
        assertEquals("16.00", SplTime.normalize("16"))
        assertEquals("08.05", SplTime.normalize("8,05"))
        assertNull(SplTime.parse("25.00"))
        assertNull(SplTime.parse("7.75"))
        assertEquals(90, SplTime.durationMinutes("07.00", "08.30"))
    }

    @Test
    fun threeShiftRotationWithWednesdayOvershift() {
        // Kamis 17 Des 2026: saya shift Pagi
        val plan = ShiftPlan(1, d("2026-12-17"), ShiftPattern.THREE_SHIFT, refPosition = 0)
        val e = engine(settings = AppSettings(workStartDate = d("2026-01-16"), shiftPlans = listOf(plan)), holidays = emptyList())
        assertEquals(ShiftSlot.PAGI_3, e.shiftFor(d("2026-12-22")).slot)      // Selasa: bukan OFF lagi
        assertEquals(ShiftSlot.PAGI_OVER, e.shiftFor(d("2026-12-23")).slot)   // Rabu overshift pagi 08-20
        assertEquals(ShiftSlot.SORE_3, e.shiftFor(d("2026-12-24")).slot)      // Kamis pagi -> sore
        assertEquals(ShiftSlot.SORE_OVER, e.shiftFor(d("2026-12-30")).slot)   // Rabu overshift sore 20-08
        assertEquals(ShiftSlot.MALAM_3, e.shiftFor(d("2026-12-31")).slot)     // sore -> malam
        assertEquals(ShiftSlot.OFF, e.shiftFor(d("2027-01-06")).slot)         // malam OFF di hari overshift
        assertEquals(ShiftSlot.PAGI_3, e.shiftFor(d("2027-01-07")).slot)      // malam -> pagi
        assertEquals(DayStatus.OFF, e.dayInfo(d("2027-01-06")).status)
        assertEquals(DayStatus.WORK, e.dayInfo(d("2026-12-22")).status)
    }

    @Test
    fun twoShiftThreeTeamDailyRotation() {
        val plan = ShiftPlan(1, d("2026-12-21"), ShiftPattern.TWO_SHIFT, refPosition = 0)
        val e = engine(settings = AppSettings(shiftPlans = listOf(plan)), holidays = emptyList())
        val slots = (0L..5L).map { e.shiftFor(d("2026-12-21").plusDays(it)).slot }
        assertEquals(listOf(ShiftSlot.PAGI_2, ShiftSlot.MALAM_2, ShiftSlot.OFF, ShiftSlot.PAGI_2, ShiftSlot.MALAM_2, ShiftSlot.OFF), slots)
        assertEquals(ShiftSlot.REGULAR, e.shiftFor(d("2026-12-20")).slot) // sebelum jadwal: memakai jadwal bawaan
    }

    @Test
    fun plansChangeMidPeriod() {
        val reg = ShiftPlan(1, d("2026-12-01"), ShiftPattern.REGULAR, offDays = setOf(java.time.DayOfWeek.SUNDAY))
        val two = ShiftPlan(2, d("2026-12-28"), ShiftPattern.TWO_SHIFT, refPosition = 2)
        val e = engine(settings = AppSettings(shiftPlans = listOf(two, reg)), holidays = emptyList())
        assertEquals(ShiftSlot.REGULAR, e.shiftFor(d("2026-12-22")).slot)   // Selasa kerja (OFF Minggu)
        assertEquals(ShiftSlot.OFF, e.shiftFor(d("2026-12-27")).slot)       // Minggu
        assertEquals(ShiftSlot.OFF, e.shiftFor(d("2026-12-28")).slot)       // mulai 2 shift dalam posisi OFF
        assertEquals(ShiftSlot.PAGI_2, e.shiftFor(d("2026-12-29")).slot)
        assertEquals(ShiftSlot.REGULAR, e.shiftFor(d("2026-11-30")).slot)   // sebelum jadwal pertama: bawaan (OFF Selasa)
    }

    @Test
    fun sickLeaveDoesNotUseQuota() {
        val sks = LeaveRecord(1, LeaveType.SICK, d("2026-12-21"), d("2026-12-23"), 3)
        val annual = LeaveRecord(2, LeaveType.ANNUAL, d("2026-03-02"), d("2026-03-08"), 6)
        val e = engine(leaves = listOf(sks, annual))
        assertEquals(DayStatus.SICK_LEAVE, e.dayInfo(d("2026-12-22")).status)   // Selasa OFF tertimpa SKS
        assertEquals(6, e.annualSummary(d("2026-12-22")).remaining)            // jatah tahunan tidak berkurang
        assertEquals(3, e.countLeaveDays(d("2026-12-21"), d("2026-12-23"), e.rulesFor(LeaveType.SICK))) // hari kalender
        assertTrue(e.validateLeave(LeaveType.SICK, d("2026-12-28"), d("2026-12-29")).ok)
        assertFalse(e.validateLeave(LeaveType.SICK, d("2026-12-23"), d("2026-12-24")).ok)  // bentrok
        assertEquals(3, e.payrollSummary(d("2026-12-22")).sickDays)
    }
}
