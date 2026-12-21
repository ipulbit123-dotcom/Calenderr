package id.tsi.imip.workcalendar.domain

import id.tsi.imip.workcalendar.data.DayNote
import id.tsi.imip.workcalendar.data.Holiday
import id.tsi.imip.workcalendar.data.LeaveRecord
import id.tsi.imip.workcalendar.data.ScheduleEntry
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/** Kategori untuk statistik (setiap tanggal masuk tepat satu kategori). */
enum class CountCategory { WORK, OFF, SPL, HOLIDAY_OFF, LEAVE }

data class DayInfo(
    val date: LocalDate,
    val status: DayStatus,
    val isWorkingDay: Boolean,
    val countCategory: CountCategory,
    val holidays: List<Holiday>,
    val schedules: List<ScheduleEntry>,
    val leave: LeaveRecord?,
    val notes: List<DayNote>,
    val isRegularOff: Boolean,
    val isFamilyEntitlementDate: Boolean,
    val shift: ShiftInfo,
) {
    /** Teks shift singkat, mis. "Shift Pagi 08.00–16.00". */
    val shiftText: String get() = if (shift.slot.isOff) "OFF" else "${shift.slot.label} ${shift.slot.timeText}"

    val hasSpl: Boolean get() = schedules.any { it.type == ScheduleType.SPL }
    val hasExtraMarkers: Boolean get() = notes.isNotEmpty() || isFamilyEntitlementDate ||
        (holidays.isNotEmpty() && status !in HOLIDAY_STATUSES)

    /** Kalimat keterangan singkat untuk tanggal ini. */
    fun description(settings: AppSettings): String {
        val parts = mutableListOf<String>()
        when {
            leave != null -> parts += "${leave.type.label} (${leave.startDate.dayMonth()} – ${leave.endDate.dayMonth()})"
            hasSpl -> {
                val s = schedules.first { it.type == ScheduleType.SPL }
                val time = if (s.startTime.isNotBlank()) " ${s.startTime}${if (s.endTime.isNotBlank()) "–${s.endTime}" else ""}" else ""
                parts += "Jadwal SPL$time" + if (s.title.isNotBlank()) ": ${s.title}" else ""
            }
            schedules.any { it.type == ScheduleType.WORK_EXTRA } -> parts += "Jadwal kerja tambahan"
            schedules.any { it.type == ScheduleType.OFF_CHANGE } -> parts += "OFF (perubahan jadwal)"
            isRegularOff && holidays.isEmpty() ->
                parts += if (shift.plan.pattern == ShiftPattern.REGULAR) "OFF reguler" else "OFF (jadwal ${shift.plan.pattern.label})"
            holidays.isEmpty() -> parts += shiftText
        }
        holidays.forEach { h ->
            val est = if (h.status == HolidayStatus.ESTIMATE) " (perkiraan)" else ""
            parts += "${h.name}$est"
        }
        if (holidays.isNotEmpty() && leave == null && !hasSpl) {
            parts += if (isWorkingDay) "Tetap masuk kerja (sesuai pengaturan)" else "Tidak masuk kerja"
        }
        if (holidays.isNotEmpty() && isWorkingDay && leave == null && !shift.slot.isOff) parts += shiftText
        shift.note?.let { if (leave == null) parts += it }
        if (isFamilyEntitlementDate) parts += "Hak cuti family baru tersedia"
        if (settings.workStartDate == date) parts += "Tanggal mulai bekerja"
        return parts.joinToString(" • ")
    }

    companion object {
        val HOLIDAY_STATUSES = setOf(
            DayStatus.NATIONAL_HOLIDAY, DayStatus.RELIGIOUS_HOLIDAY,
            DayStatus.CUTI_BERSAMA, DayStatus.COMPANY_HOLIDAY,
        )
    }
}

data class MonthStats(val work: Int, val off: Int, val spl: Int, val holidayOff: Int, val leave: Int)

data class AnnualSummary(
    val periodStart: LocalDate,
    val periodEnd: LocalDate,
    val quota: Int,
    val used: Int,
    val periodsUsed: Int,
    val maxPeriods: Int,
    val maxDaysPerPeriod: Int,
    val records: List<LeaveRecord>,
) {
    val remaining: Int get() = (quota - used).coerceAtLeast(0)
}

data class FamilySummary(
    val cycleStart: LocalDate?,
    val windowStart: LocalDate?,
    val windowEnd: LocalDate?,
    val quota: Int,
    val used: Int,
    val nextEntitlement: LocalDate?,
    val policyConfirmed: Boolean,
    val records: List<LeaveRecord>,
) {
    val available: Boolean get() = windowStart != null
    val remaining: Int get() = if (available) (quota - used).coerceAtLeast(0) else 0
}

/** Ringkasan SPL dalam satu periode gaji (tutup buku). */
data class PayrollSummary(
    val start: LocalDate,
    val end: LocalDate,
    val splEntries: List<ScheduleEntry>,
    val splDays: Int,
    val totalMinutes: Int,
    val entriesWithoutTime: Int,
    val sickDays: Int = 0,
) {
    /** Periode diberi nama sesuai bulan tutup buku (bulan tanggal akhir). */
    val payMonth: YearMonth get() = YearMonth.from(end)
}

data class LeaveValidation(val days: Int, val errors: List<String>, val warnings: List<String>) {
    val ok: Boolean get() = errors.isEmpty()
}

/**
 * Mesin perhitungan murni (tanpa Android) untuk status hari, statistik,
 * dan perhitungan cuti. Dibuat ulang setiap kali data berubah.
 */
class CalendarEngine(
    val settings: AppSettings,
    val holidays: List<Holiday>,
    val schedules: List<ScheduleEntry>,
    val notes: List<DayNote>,
    val leaves: List<LeaveRecord>,
) {
    private val holidaysByDate: Map<LocalDate, List<Holiday>> = holidays.groupBy { it.date }
    private val schedulesByDate: Map<LocalDate, List<ScheduleEntry>> = schedules.groupBy { it.date }
    private val notesByDate: Map<LocalDate, List<DayNote>> = notes.groupBy { it.date }
    private val officialYears: Set<Int> = holidays
        .filter { it.status == HolidayStatus.OFFICIAL && it.source != HolidaySource.USER }
        .map { it.date.year }
        .toSet()
    private val estimateCache = java.util.concurrent.ConcurrentHashMap<Int, Map<LocalDate, List<Holiday>>>()

    // ---------------------------------------------------------------- Libur

    fun yearHasOfficialData(year: Int): Boolean = year in officialYears

    fun holidaysOn(date: LocalDate): List<Holiday> {
        val stored = holidaysByDate[date].orEmpty()
        if (date.year in officialYears) return stored
        val estimates = estimateCache.getOrPut(date.year) {
            HolidayEstimator.fixedDateEstimates(date.year).groupBy { it.date }
        }[date].orEmpty()
        return stored + estimates.filter { e -> stored.none { it.name == e.name } }
    }

    private fun holidayIsOff(h: Holiday): Boolean = when (h.category) {
        HolidayCategory.CUTI_BERSAMA -> settings.cutiBersamaIsOff
        HolidayCategory.COMPANY -> true
        HolidayCategory.NATIONAL, HolidayCategory.RELIGIOUS -> settings.nationalHolidayIsOff
    }

    private fun holidayStatus(c: HolidayCategory): DayStatus = when (c) {
        HolidayCategory.NATIONAL -> DayStatus.NATIONAL_HOLIDAY
        HolidayCategory.RELIGIOUS -> DayStatus.RELIGIOUS_HOLIDAY
        HolidayCategory.CUTI_BERSAMA -> DayStatus.CUTI_BERSAMA
        HolidayCategory.COMPANY -> DayStatus.COMPANY_HOLIDAY
    }

    // ---------------------------------------------------------------- Shift

    private val plans: List<ShiftPlan> = settings.shiftPlans.sortedBy { it.startDate }
    private val fallbackPlan = ShiftPlan(0, LocalDate.of(1970, 1, 1), ShiftPattern.REGULAR, offDays = settings.offDays)

    fun planFor(date: LocalDate): ShiftPlan = plans.lastOrNull { !it.startDate.isAfter(date) } ?: fallbackPlan

    fun shiftFor(date: LocalDate): ShiftInfo = ShiftCalculator.slotFor(planFor(date), date)

    // ---------------------------------------------------------------- Status hari

    fun leaveOn(date: LocalDate): LeaveRecord? =
        leaves.firstOrNull { !date.isBefore(it.startDate) && !date.isAfter(it.endDate) }

    /** OFF berdasarkan jadwal saja (hari OFF reguler + perubahan jadwal), tanpa libur & cuti. */
    fun isScheduledOff(date: LocalDate): Boolean {
        val override = schedulesByDate[date].orEmpty()
            .lastOrNull { it.type == ScheduleType.OFF_CHANGE || it.type == ScheduleType.WORK_EXTRA }
        return when (override?.type) {
            ScheduleType.OFF_CHANGE -> true
            ScheduleType.WORK_EXTRA -> false
            else -> shiftFor(date).slot.isOff
        }
    }

    fun dayInfo(date: LocalDate): DayInfo {
        val hol = holidaysOn(date)
        val sch = schedulesByDate[date].orEmpty()
        val leave = leaveOn(date)
        val hasSpl = sch.any { it.type == ScheduleType.SPL }
        val override = sch.lastOrNull { it.type == ScheduleType.OFF_CHANGE || it.type == ScheduleType.WORK_EXTRA }
        val shift = shiftFor(date)
        val regularOff = shift.slot.isOff
        val primaryHoliday = hol.minByOrNull { categoryPriority(it.category) }
        val holidayOff = hol.any { holidayIsOff(it) }

        val status = when {
            leave != null -> when (leave.type) {
                LeaveType.ANNUAL -> DayStatus.ANNUAL_LEAVE
                LeaveType.FAMILY -> DayStatus.FAMILY_LEAVE
                LeaveType.SICK -> DayStatus.SICK_LEAVE
            }
            hasSpl -> DayStatus.SPL
            override?.type == ScheduleType.WORK_EXTRA -> DayStatus.WORK
            override?.type == ScheduleType.OFF_CHANGE -> DayStatus.OFF
            primaryHoliday != null -> holidayStatus(primaryHoliday.category)
            regularOff -> DayStatus.OFF
            else -> DayStatus.WORK
        }
        val category = when {
            leave != null -> CountCategory.LEAVE
            hasSpl -> CountCategory.SPL
            override?.type == ScheduleType.WORK_EXTRA -> CountCategory.WORK
            override?.type == ScheduleType.OFF_CHANGE -> CountCategory.OFF
            holidayOff -> CountCategory.HOLIDAY_OFF
            regularOff -> CountCategory.OFF
            else -> CountCategory.WORK
        }
        return DayInfo(
            date = date,
            status = status,
            isWorkingDay = category == CountCategory.WORK || category == CountCategory.SPL,
            countCategory = category,
            holidays = hol,
            schedules = sch,
            leave = leave,
            notes = notesByDate[date].orEmpty(),
            isRegularOff = regularOff,
            isFamilyEntitlementDate = isFamilyEntitlementDate(date),
            shift = shift,
        )
    }

    private fun categoryPriority(c: HolidayCategory): Int = when (c) {
        HolidayCategory.NATIONAL -> 0
        HolidayCategory.RELIGIOUS -> 1
        HolidayCategory.COMPANY -> 2
        HolidayCategory.CUTI_BERSAMA -> 3
    }

    fun monthStats(month: YearMonth): MonthStats = statsBetween(month.atDay(1), month.atEndOfMonth())

    /** Statistik untuk rentang tanggal (inklusif), mis. satu periode gaji 21–20. */
    fun statsBetween(start: LocalDate, end: LocalDate): MonthStats {
        var work = 0; var off = 0; var spl = 0; var hol = 0; var leave = 0
        var d = start
        while (!d.isAfter(end)) {
            when (dayInfo(d).countCategory) {
                CountCategory.WORK -> work++
                CountCategory.OFF -> off++
                CountCategory.SPL -> spl++
                CountCategory.HOLIDAY_OFF -> hol++
                CountCategory.LEAVE -> leave++
            }
            d = d.plusDays(1)
        }
        return MonthStats(work, off, spl, hol, leave)
    }

    /** Hari berikutnya (setelah [from]) yang bukan hari kerja biasa atau punya jadwal. */
    fun nextNotableDay(from: LocalDate, maxDays: Int = 90): DayInfo? {
        for (i in 1..maxDays) {
            val info = dayInfo(from.plusDays(i.toLong()))
            if (info.status != DayStatus.WORK || info.schedules.isNotEmpty() || info.isFamilyEntitlementDate) return info
        }
        return null
    }

    fun upcomingHolidays(from: LocalDate, limit: Int = 5, maxDays: Int = 400): List<Holiday> {
        val result = mutableListOf<Holiday>()
        var d = from
        var i = 0
        while (result.size < limit && i < maxDays) {
            result += holidaysOn(d)
            d = d.plusDays(1); i++
        }
        return result.take(limit)
    }

    fun upcomingLeaves(from: LocalDate): List<LeaveRecord> =
        leaves.filter { !it.endDate.isBefore(from) }.sortedBy { it.startDate }

    // ---------------------------------------------------------------- Periode gaji (tutup buku)

    private fun cutoff(): Int = settings.payrollCutoffDay.coerceIn(1, 28)

    /** Periode gaji yang memuat [date]. Contoh tutup buku 20: 21 Des – 20 Jan. */
    fun payrollPeriod(date: LocalDate): Pair<LocalDate, LocalDate> {
        val c = cutoff()
        val endMonth = if (date.dayOfMonth > c) YearMonth.from(date).plusMonths(1) else YearMonth.from(date)
        val end = endMonth.atDay(c)
        val start = endMonth.minusMonths(1).atDay(c).plusDays(1)
        return start to end
    }

    /** Periode gaji yang ditutup pada bulan [payMonth]. */
    fun payrollPeriodFor(payMonth: YearMonth): Pair<LocalDate, LocalDate> = payrollPeriod(payMonth.atDay(cutoff()))

    fun payrollSummary(date: LocalDate): PayrollSummary {
        val (s, e) = payrollPeriod(date)
        val spl = schedules.filter { it.type == ScheduleType.SPL && !it.date.isBefore(s) && !it.date.isAfter(e) }
            .sortedWith(compareBy({ it.date }, { it.startTime }))
        var minutes = 0
        var noTime = 0
        spl.forEach { entry ->
            val m = SplTime.durationMinutes(entry.startTime, entry.endTime)
            if (m == null) noTime++ else minutes += m
        }
        val sick = (0..ChronoUnit.DAYS.between(s, e)).count { i -> leaveOn(s.plusDays(i))?.type == LeaveType.SICK }
        return PayrollSummary(s, e, spl, spl.map { it.date }.distinct().size, minutes, noTime, sick)
    }

    // ---------------------------------------------------------------- Hitung hari cuti

    fun countLeaveDays(start: LocalDate, end: LocalDate, rules: LeaveCountRules): Int {
        if (end.isBefore(start)) return 0
        var n = 0
        var d = start
        while (!d.isAfter(end)) {
            val hol = holidaysOn(d)
            val skip = (rules.excludeOffDays && isScheduledOff(d)) ||
                (rules.excludeHolidays && hol.any { it.category != HolidayCategory.CUTI_BERSAMA }) ||
                (rules.excludeCutiBersama && hol.any { it.category == HolidayCategory.CUTI_BERSAMA })
            if (!skip) n++
            d = d.plusDays(1)
        }
        return n
    }

    fun rulesFor(type: LeaveType): LeaveCountRules =
        when (type) {
            LeaveType.ANNUAL -> settings.annual.rules
            LeaveType.FAMILY -> settings.family.rules
            // SKS dihitung sesuai jumlah hari kalender di surat.
            LeaveType.SICK -> LeaveCountRules(excludeOffDays = false, excludeHolidays = false, excludeCutiBersama = false)
        }

    // ---------------------------------------------------------------- Cuti tahunan

    fun annualPeriodRange(date: LocalDate): Pair<LocalDate, LocalDate> {
        val ws = settings.workStartDate
        if (settings.annual.yearBasis == LeaveYearBasis.SERVICE && ws != null) {
            var years = ChronoUnit.YEARS.between(ws, date)
            if (ws.plusYears(years).isAfter(date)) years--
            val start = ws.plusYears(years)
            return start to ws.plusYears(years + 1).minusDays(1)
        }
        return LocalDate.of(date.year, 1, 1) to LocalDate.of(date.year, 12, 31)
    }

    fun annualSummary(date: LocalDate): AnnualSummary {
        val (s, e) = annualPeriodRange(date)
        val recs = leaves.filter { it.type == LeaveType.ANNUAL && !it.startDate.isBefore(s) && !it.startDate.isAfter(e) }
        val cfg = settings.annual
        return AnnualSummary(s, e, cfg.quota, recs.sumOf { it.days }, recs.size, cfg.maxPeriods, cfg.maxDaysPerPeriod, recs)
    }

    // ---------------------------------------------------------------- Cuti family

    fun familyCycleStart(): LocalDate? = settings.family.cycleStart ?: settings.workStartDate

    private fun cycleMonths(): Int = settings.family.cycleMonths.coerceAtLeast(1)

    fun familyEntitlementDate(index: Int): LocalDate? =
        familyCycleStart()?.plusMonths(index.toLong() * cycleMonths())

    private fun firstFamilyIndex(): Int = if (settings.family.firstAfterFullCycle) 1 else 0

    /** Indeks siklus yang memuat [date]; null jika hak belum tersedia. */
    fun familyWindowIndex(date: LocalDate): Int? {
        val cs = familyCycleStart() ?: return null
        val m = cycleMonths()
        var k = (ChronoUnit.MONTHS.between(cs, date) / m).toInt()
        while (cs.plusMonths(k.toLong() * m).isAfter(date)) k--
        while (!cs.plusMonths((k + 1).toLong() * m).isAfter(date)) k++
        return if (k >= firstFamilyIndex()) k else null
    }

    fun isFamilyEntitlementDate(date: LocalDate): Boolean {
        val k = familyWindowIndex(date) ?: return false
        return familyEntitlementDate(k) == date
    }

    fun upcomingFamilyEntitlements(from: LocalDate, count: Int = 4): List<LocalDate> {
        familyCycleStart() ?: return emptyList()
        val k = familyWindowIndex(from)
        val startIndex = if (k == null) firstFamilyIndex() else k + 1
        return (0 until count).mapNotNull { familyEntitlementDate(startIndex + it) }
    }

    fun familySummary(date: LocalDate): FamilySummary {
        val cfg = settings.family
        val cs = familyCycleStart()
            ?: return FamilySummary(null, null, null, cfg.quota, 0, null, cfg.policyConfirmed, emptyList())
        val k = familyWindowIndex(date)
        if (k == null) {
            return FamilySummary(cs, null, null, cfg.quota, 0, familyEntitlementDate(firstFamilyIndex()), cfg.policyConfirmed, emptyList())
        }
        val ws = familyEntitlementDate(k)!!
        val next = familyEntitlementDate(k + 1)!!
        val we = next.minusDays(1)
        val recs = leaves.filter { it.type == LeaveType.FAMILY && !it.startDate.isBefore(ws) && !it.startDate.isAfter(we) }
        return FamilySummary(cs, ws, we, cfg.quota, recs.sumOf { it.days }, next, cfg.policyConfirmed, recs)
    }

    // ---------------------------------------------------------------- Validasi cuti

    fun validateLeave(type: LeaveType, start: LocalDate, end: LocalDate, editingId: Long? = null): LeaveValidation {
        val errors = mutableListOf<String>()
        val warnings = mutableListOf<String>()
        if (end.isBefore(start)) {
            return LeaveValidation(0, listOf("Tanggal selesai tidak boleh sebelum tanggal mulai."), emptyList())
        }
        val days = countLeaveDays(start, end, rulesFor(type))
        if (days == 0) errors += "Rentang ini tidak berisi hari yang dihitung sebagai cuti (sesuai aturan perhitungan)."

        val overlap = leaves.firstOrNull { it.id != editingId && !(end.isBefore(it.startDate) || start.isAfter(it.endDate)) }
        if (overlap != null) {
            errors += "Bentrok dengan ${overlap.type.label} ${overlap.startDate.dayMonth()} – ${overlap.endDate.dayMonth()}."
        }

        when (type) {
            LeaveType.ANNUAL -> {
                val cfg = settings.annual
                val (ps, pe) = annualPeriodRange(start)
                if (end.isAfter(pe)) errors += "Cuti tidak boleh melewati akhir periode cuti tahunan (${pe.fullDate()})."
                val others = leaves.filter {
                    it.type == LeaveType.ANNUAL && it.id != editingId &&
                        !it.startDate.isBefore(ps) && !it.startDate.isAfter(pe)
                }
                if (days > cfg.maxDaysPerPeriod) errors += "Maksimal ${cfg.maxDaysPerPeriod} hari per periode pengambilan (dihitung $days hari)."
                if (others.size >= cfg.maxPeriods) errors += "Periode pengambilan cuti tahun ini sudah ${others.size}× (maksimal ${cfg.maxPeriods}×)."
                val remaining = cfg.quota - others.sumOf { it.days }
                if (days > remaining) errors += "Melebihi sisa cuti tahunan (sisa ${remaining.coerceAtLeast(0)} hari)."
            }
            LeaveType.FAMILY -> {
                val cfg = settings.family
                if (familyCycleStart() == null) {
                    errors += "Atur tanggal mulai bekerja atau awal siklus cuti family di Pengaturan."
                } else {
                    val k = familyWindowIndex(start)
                    if (k == null) {
                        errors += "Hak cuti family belum tersedia. Hak pertama: ${familyEntitlementDate(firstFamilyIndex())?.fullDate()}."
                    } else {
                        val ws = familyEntitlementDate(k)!!
                        val we = familyEntitlementDate(k + 1)!!.minusDays(1)
                        if (end.isAfter(we)) warnings += "Sebagian cuti melewati akhir siklus (${we.fullDate()}); seluruhnya dihitung pada siklus saat ini."
                        val used = leaves.filter {
                            it.type == LeaveType.FAMILY && it.id != editingId &&
                                !it.startDate.isBefore(ws) && !it.startDate.isAfter(we)
                        }.sumOf { it.days }
                        val remaining = cfg.quota - used
                        if (days > remaining) errors += "Melebihi sisa cuti family siklus ini (sisa ${remaining.coerceAtLeast(0)} hari)."
                    }
                }
                if (!cfg.policyConfirmed) warnings += "Kebijakan siklus cuti family belum dikonfirmasi. Perhitungan bersifat perkiraan."
            }
            LeaveType.SICK -> {
                // Tidak ada batas jatah; SKS tidak mengurangi cuti tahunan/family.
                if (days > 14) warnings += "SKS lebih dari 14 hari — pastikan tanggal sudah benar."
            }
        }
        return LeaveValidation(days, errors, warnings)
    }
}
