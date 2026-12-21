package id.tsi.workcalendar.domain

import id.tsi.workcalendar.data.AnnualYearMode
import id.tsi.workcalendar.data.FamilyCountMode
import id.tsi.workcalendar.data.LeaveRecord
import id.tsi.workcalendar.data.LeaveType
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Rincian hasil penghitungan hari cuti untuk rentang tanggal. */
data class LeaveCount(
    val calendarDays: Int,
    val counted: Int,
    val excludedOff: Int,
    val excludedNational: Int,
    val excludedCutiBersama: Int,
    val excludedCompany: Int,
)

data class AnnualPeriod(val start: LocalDate, val end: LocalDate, val label: String) {
    fun contains(d: LocalDate) = !d.isBefore(start) && !d.isAfter(end)
}

data class AnnualSummary(
    val period: AnnualPeriod,
    val quota: Int,
    val used: Int,
    val remaining: Int,
    val periodsUsed: Int,
    val maxPeriods: Int,
    val eligibleFrom: LocalDate?,
    val eligible: Boolean,
    val leaves: List<LeaveRecord>,
)

data class FamilyCycle(
    /** Nomor hak (1 = hak pertama). */
    val index: Int,
    /** Tanggal hak cuti family diperoleh. */
    val entitlementDate: LocalDate,
    /** Tanggal hak berikutnya (null bila jatah tidak diperbarui). */
    val nextEntitlement: LocalDate?,
)

data class FamilySummary(
    val configured: Boolean,
    val confirmed: Boolean,
    val quota: Int,
    val current: FamilyCycle?,
    /** Bila hak pertama belum diperoleh: tanggal hak pertama. */
    val firstEntitlement: LocalDate?,
    val used: Int,
    val remaining: Int,
    val nextEntitlement: LocalDate?,
    val upcomingEntitlements: List<LocalDate>,
    val leaves: List<LeaveRecord>,
)

object LeaveCalculator {

    fun count(start: LocalDate, end: LocalDate, type: LeaveType, data: CalendarData): LeaveCount {
        val s = data.settings
        if (end.isBefore(start)) return LeaveCount(0, 0, 0, 0, 0, 0)
        val total = ChronoUnit.DAYS.between(start, end).toInt() + 1
        if (type == LeaveType.FAMILY && s.familyCountMode == FamilyCountMode.CALENDAR_DAYS) {
            return LeaveCount(total, total, 0, 0, 0, 0)
        }
        var counted = 0
        var exOff = 0
        var exNat = 0
        var exCb = 0
        var exCo = 0
        var d = start
        while (!d.isAfter(end)) {
            val info = data.info(d)
            when {
                s.countExcludeOff && info.isOff -> exOff++
                s.countExcludeNational && info.hasNational -> exNat++
                s.countExcludeCutiBersama && info.hasCutiBersama -> exCb++
                s.countExcludeCompany && info.hasCompanyHoliday -> exCo++
                else -> counted++
            }
            d = d.plusDays(1)
        }
        return LeaveCount(total, counted, exOff, exNat, exCb, exCo)
    }

    // ---------------- Cuti tahunan ----------------

    fun annualPeriodOf(date: LocalDate, data: CalendarData): AnnualPeriod {
        val s = data.settings
        val start = s.startDate
        return if (s.annualYearMode == AnnualYearMode.ANNIVERSARY && start != null) {
            var years = ChronoUnit.YEARS.between(start, date)
            if (date.isBefore(start)) years = -1 + years
            val pStart = start.plusYears(years)
            val pEnd = pStart.plusYears(1).minusDays(1)
            AnnualPeriod(pStart, pEnd, "Masa kerja ${pStart.year}/${pEnd.year}")
        } else {
            AnnualPeriod(
                LocalDate.of(date.year, 1, 1),
                LocalDate.of(date.year, 12, 31),
                "Tahun ${date.year}",
            )
        }
    }

    fun annualSummary(today: LocalDate, data: CalendarData): AnnualSummary {
        val s = data.settings
        val period = annualPeriodOf(today, data)
        val inPeriod = data.leaves.filter { it.type == LeaveType.ANNUAL && period.contains(it.startDate) }
        val used = inPeriod.sumOf { it.days }
        val eligibleFrom = s.startDate?.plusMonths(s.annualWaitMonths.toLong())
        val eligible = s.annualWaitMonths == 0 || (eligibleFrom != null && !today.isBefore(eligibleFrom))
        return AnnualSummary(
            period = period,
            quota = s.annualQuota,
            used = used,
            remaining = (s.annualQuota - used).coerceAtLeast(0),
            periodsUsed = inPeriod.size,
            maxPeriods = s.annualMaxPeriods,
            eligibleFrom = eligibleFrom,
            eligible = eligible,
            leaves = inPeriod.sortedBy { it.startDate },
        )
    }

    // ---------------- Cuti family ----------------

    /** Daftar tanggal hak cuti family ke-1..n (n dibatasi agar aman). */
    fun familyEntitlements(data: CalendarData, until: LocalDate): List<LocalDate> {
        val s = data.settings
        val base = s.effectiveFamilyCycleStart ?: return emptyList()
        val months = s.familyCycleMonths.coerceAtLeast(1).toLong()
        if (!s.familyRenewEachCycle) return listOf(base.plusMonths(months))
        val result = ArrayList<LocalDate>()
        var k = 1L
        while (k < 500) {
            val d = base.plusMonths(months * k)
            if (d.isAfter(until)) {
                result += d
                break
            }
            result += d
            k++
        }
        return result
    }

    fun familyCycleOf(date: LocalDate, data: CalendarData): FamilyCycle? {
        val ents = familyEntitlements(data, date)
        if (ents.isEmpty()) return null
        val idx = ents.indexOfLast { !it.isAfter(date) }
        if (idx < 0) return null
        val next = if (data.settings.familyRenewEachCycle) ents.getOrNull(idx + 1) else null
        return FamilyCycle(idx + 1, ents[idx], next)
    }

    fun familySummary(today: LocalDate, data: CalendarData): FamilySummary {
        val s = data.settings
        val allFamily = data.leaves.filter { it.type == LeaveType.FAMILY }
        val base = s.effectiveFamilyCycleStart
        if (base == null) {
            return FamilySummary(false, s.familyPolicyConfirmed, s.familyQuota, null, null, 0, 0, null, emptyList(), emptyList())
        }
        val cycle = familyCycleOf(today, data)
        val ents = familyEntitlements(data, today.plusYears(2))
        val upcoming = ents.filter { it.isAfter(today) }.take(4)
        if (cycle == null) {
            return FamilySummary(
                configured = true,
                confirmed = s.familyPolicyConfirmed,
                quota = s.familyQuota,
                current = null,
                firstEntitlement = ents.firstOrNull(),
                used = 0,
                remaining = 0,
                nextEntitlement = ents.firstOrNull(),
                upcomingEntitlements = upcoming,
                leaves = emptyList(),
            )
        }
        val inCycle = allFamily.filter { inFamilyWindow(it.startDate, cycle) }
        val used = inCycle.sumOf { it.days }
        return FamilySummary(
            configured = true,
            confirmed = s.familyPolicyConfirmed,
            quota = s.familyQuota,
            current = cycle,
            firstEntitlement = ents.firstOrNull(),
            used = used,
            remaining = (s.familyQuota - used).coerceAtLeast(0),
            nextEntitlement = cycle.nextEntitlement,
            upcomingEntitlements = upcoming,
            leaves = inCycle.sortedBy { it.startDate },
        )
    }

    private fun inFamilyWindow(date: LocalDate, cycle: FamilyCycle): Boolean =
        !date.isBefore(cycle.entitlementDate) && (cycle.nextEntitlement == null || date.isBefore(cycle.nextEntitlement))

    // ---------------- Validasi ----------------

    /**
     * Mengembalikan pesan kesalahan, atau null bila cuti boleh disimpan.
     * [editingId] = id cuti yang sedang diedit (diabaikan dari pengecekan).
     */
    fun validate(
        type: LeaveType,
        start: LocalDate,
        end: LocalDate,
        data: CalendarData,
        editingId: Long = 0,
    ): String? {
        val s = data.settings
        if (end.isBefore(start)) return "Tanggal selesai tidak boleh sebelum tanggal mulai."
        val others = data.leaves.filter { it.id != editingId }
        others.firstOrNull { !(end.isBefore(it.startDate) || start.isAfter(it.endDate)) }?.let {
            return "Tanggal bertabrakan dengan ${it.type.label} ${it.startDate} s/d ${it.endDate}."
        }
        val days = count(start, end, type, data).counted
        if (days <= 0) return "Rentang ini tidak mengandung hari yang dihitung sebagai cuti."

        when (type) {
            LeaveType.ANNUAL -> {
                val eligibleFrom = s.startDate?.plusMonths(s.annualWaitMonths.toLong())
                if (s.annualWaitMonths > 0) {
                    if (eligibleFrom == null) return "Isi tanggal mulai bekerja terlebih dahulu (ada masa tunggu cuti)."
                    if (start.isBefore(eligibleFrom)) return "Cuti tahunan baru bisa dipakai mulai $eligibleFrom (masa tunggu ${s.annualWaitMonths} bulan)."
                }
                val period = annualPeriodOf(start, data)
                if (!period.contains(end)) return "Satu pengambilan cuti tahunan harus berada dalam periode yang sama (${period.label})."
                if (days > s.annualMaxPerPeriod) {
                    return "Maksimal ${s.annualMaxPerPeriod} hari per pengambilan. Rentang ini dihitung $days hari."
                }
                val inPeriod = others.filter { it.type == LeaveType.ANNUAL && period.contains(it.startDate) }
                if (inPeriod.size >= s.annualMaxPeriods) {
                    return "Cuti tahunan hanya bisa diambil ${s.annualMaxPeriods} kali per periode (${period.label}). Sudah ${inPeriod.size} kali."
                }
                val used = inPeriod.sumOf { it.days }
                if (used + days > s.annualQuota) {
                    return "Sisa cuti tahunan ${s.annualQuota - used} hari, sedangkan rentang ini $days hari."
                }
            }
            LeaveType.FAMILY -> {
                if (s.effectiveFamilyCycleStart == null) return "Isi tanggal mulai bekerja / awal siklus cuti family terlebih dahulu."
                val cycle = familyCycleOf(start, data)
                    ?: return "Hak cuti family belum diperoleh pada tanggal tersebut."
                if (cycle.nextEntitlement != null && !end.isBefore(cycle.nextEntitlement)) {
                    return "Cuti melewati batas siklus (hak berikutnya ${cycle.nextEntitlement}). Pisahkan menjadi dua catatan."
                }
                val used = others.filter { it.type == LeaveType.FAMILY && inFamilyWindow(it.startDate, cycle) }.sumOf { it.days }
                if (used + days > s.familyQuota) {
                    return "Sisa cuti family ${s.familyQuota - used} hari, sedangkan rentang ini $days hari."
                }
            }
        }
        return null
    }
}
