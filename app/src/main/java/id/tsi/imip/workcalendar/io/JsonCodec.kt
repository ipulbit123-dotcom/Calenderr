package id.tsi.imip.workcalendar.io

import id.tsi.imip.workcalendar.data.DayNote
import id.tsi.imip.workcalendar.data.Holiday
import id.tsi.imip.workcalendar.data.LeaveRecord
import id.tsi.imip.workcalendar.data.ScheduleEntry
import id.tsi.imip.workcalendar.domain.AnnualLeaveConfig
import id.tsi.imip.workcalendar.domain.AppSettings
import id.tsi.imip.workcalendar.domain.FamilyLeaveConfig
import id.tsi.imip.workcalendar.domain.HolidayCategory
import id.tsi.imip.workcalendar.domain.HolidaySource
import id.tsi.imip.workcalendar.domain.HolidayStatus
import id.tsi.imip.workcalendar.domain.LeaveCountRules
import id.tsi.imip.workcalendar.domain.LeaveType
import id.tsi.imip.workcalendar.domain.LeaveYearBasis
import id.tsi.imip.workcalendar.domain.NotificationConfig
import id.tsi.imip.workcalendar.domain.ScheduleType
import id.tsi.imip.workcalendar.domain.ShiftPattern
import id.tsi.imip.workcalendar.domain.ShiftPlan
import id.tsi.imip.workcalendar.domain.ThemeMode
import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.LocalDate

data class HolidayFile(val version: Int, val source: String, val holidays: List<Holiday>)

data class BackupData(
    val settings: AppSettings,
    val holidays: List<Holiday>,
    val schedules: List<ScheduleEntry>,
    val notes: List<DayNote>,
    val leaves: List<LeaveRecord>,
    /** Foto profil (JPEG) dalam Base64, null jika tidak ada. */
    val photoBase64: String? = null,
)

/** Serialisasi JSON memakai org.json bawaan Android. */
object JsonCodec {

    // ------------------------------------------------------------ File data libur

    /**
     * Format:
     * {"version":1,"source":"...","holidays":[{"date":"2027-01-01","name":"...","category":"NATIONAL","status":"OFFICIAL"}]}
     * category: NATIONAL | RELIGIOUS | CUTI_BERSAMA | COMPANY ; status: OFFICIAL | ESTIMATE
     */
    fun parseHolidayFile(text: String, source: HolidaySource): HolidayFile {
        val root = JSONObject(text)
        val arr = root.getJSONArray("holidays")
        val list = (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            Holiday(
                date = LocalDate.parse(o.getString("date")),
                name = o.getString("name"),
                category = HolidayCategory.valueOf(o.optString("category", "NATIONAL")),
                status = HolidayStatus.valueOf(o.optString("status", "OFFICIAL")),
                source = source,
            )
        }
        return HolidayFile(root.optInt("version", 1), root.optString("source", ""), list)
    }

    // ------------------------------------------------------------ Jadwal shift

    fun encodeShiftPlans(plans: List<ShiftPlan>): String = JSONArray().apply {
        plans.forEach { p ->
            put(
                JSONObject().put("id", p.id).put("startDate", p.startDate.toString()).put("pattern", p.pattern.name)
                    .put("offDays", JSONArray(p.offDays.map { it.name })).put("refPosition", p.refPosition)
                    .put("overshiftDay", p.overshiftDay.name)
            )
        }
    }.toString()

    fun decodeShiftPlans(text: String?): List<ShiftPlan> {
        if (text.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(text)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                val off = o.optJSONArray("offDays")
                ShiftPlan(
                    id = o.optLong("id"),
                    startDate = LocalDate.parse(o.getString("startDate")),
                    pattern = ShiftPattern.valueOf(o.getString("pattern")),
                    offDays = off?.let { a -> (0 until a.length()).map { DayOfWeek.valueOf(a.getString(it)) }.toSet() } ?: emptySet(),
                    refPosition = o.optInt("refPosition", 0).coerceIn(0, 2),
                    overshiftDay = runCatching { DayOfWeek.valueOf(o.optString("overshiftDay")) }.getOrDefault(DayOfWeek.WEDNESDAY),
                )
            }
        }.getOrDefault(emptyList())
    }

    // ------------------------------------------------------------ Backup

    fun encodeBackup(b: BackupData): String {
        val root = JSONObject()
        root.put("app", "my-work-calendar-tsi-imip")
        root.put("schema", 1)
        root.put("exportedAt", System.currentTimeMillis())
        root.put("settings", encodeSettings(b.settings))
        if (b.photoBase64 != null) root.put("profilePhoto", b.photoBase64)
        root.put("holidays", JSONArray().apply {
            b.holidays.forEach {
                put(JSONObject().put("date", it.date.toString()).put("name", it.name)
                    .put("category", it.category.name).put("status", it.status.name).put("source", it.source.name))
            }
        })
        root.put("schedules", JSONArray().apply {
            b.schedules.forEach {
                put(JSONObject().put("date", it.date.toString()).put("type", it.type.name).put("title", it.title)
                    .put("note", it.note).put("startTime", it.startTime).put("endTime", it.endTime))
            }
        })
        root.put("notes", JSONArray().apply {
            b.notes.forEach { put(JSONObject().put("date", it.date.toString()).put("text", it.text).put("createdAt", it.createdAt)) }
        })
        root.put("leaves", JSONArray().apply {
            b.leaves.forEach {
                put(JSONObject().put("type", it.type.name).put("startDate", it.startDate.toString())
                    .put("endDate", it.endDate.toString()).put("days", it.days).put("note", it.note).put("createdAt", it.createdAt))
            }
        })
        return root.toString(2)
    }

    fun decodeBackup(text: String): BackupData {
        val root = JSONObject(text)
        require(root.optString("app") == "my-work-calendar-tsi-imip") { "Bukan file backup My Work Calendar." }
        val hol = root.optJSONArray("holidays") ?: JSONArray()
        val sch = root.optJSONArray("schedules") ?: JSONArray()
        val nts = root.optJSONArray("notes") ?: JSONArray()
        val lvs = root.optJSONArray("leaves") ?: JSONArray()
        return BackupData(
            settings = decodeSettings(root.optJSONObject("settings") ?: JSONObject()),
            holidays = (0 until hol.length()).map { i ->
                val o = hol.getJSONObject(i)
                Holiday(
                    date = LocalDate.parse(o.getString("date")), name = o.getString("name"),
                    category = HolidayCategory.valueOf(o.getString("category")),
                    status = HolidayStatus.valueOf(o.optString("status", "OFFICIAL")),
                    source = HolidaySource.valueOf(o.optString("source", "USER")),
                )
            },
            schedules = (0 until sch.length()).map { i ->
                val o = sch.getJSONObject(i)
                ScheduleEntry(
                    date = LocalDate.parse(o.getString("date")), type = ScheduleType.valueOf(o.getString("type")),
                    title = o.optString("title"), note = o.optString("note"),
                    startTime = o.optString("startTime"), endTime = o.optString("endTime"),
                )
            },
            notes = (0 until nts.length()).map { i ->
                val o = nts.getJSONObject(i)
                DayNote(date = LocalDate.parse(o.getString("date")), text = o.getString("text"), createdAt = o.optLong("createdAt"))
            },
            leaves = (0 until lvs.length()).map { i ->
                val o = lvs.getJSONObject(i)
                LeaveRecord(
                    type = LeaveType.valueOf(o.getString("type")),
                    startDate = LocalDate.parse(o.getString("startDate")), endDate = LocalDate.parse(o.getString("endDate")),
                    days = o.getInt("days"), note = o.optString("note"), createdAt = o.optLong("createdAt"),
                )
            },
            photoBase64 = root.optString("profilePhoto").takeIf { it.isNotBlank() },
        )
    }

    private fun rules(r: LeaveCountRules) = JSONObject()
        .put("excludeOffDays", r.excludeOffDays).put("excludeHolidays", r.excludeHolidays).put("excludeCutiBersama", r.excludeCutiBersama)

    private fun rules(o: JSONObject?, d: LeaveCountRules) = if (o == null) d else LeaveCountRules(
        o.optBoolean("excludeOffDays", d.excludeOffDays), o.optBoolean("excludeHolidays", d.excludeHolidays),
        o.optBoolean("excludeCutiBersama", d.excludeCutiBersama),
    )

    private fun encodeSettings(s: AppSettings): JSONObject = JSONObject()
        .put("employeeName", s.employeeName)
        .put("employeeId", s.employeeId)
        .put("department", s.department)
        .put("division", s.division)
        .put("company", s.company)
        .put("location", s.location)
        .put("workStartDate", s.workStartDate?.toString() ?: "")
        .put("offDays", JSONArray(s.offDays.map { it.name }))
        .put("shiftPlans", encodeShiftPlans(s.shiftPlans))
        .put("payrollCutoffDay", s.payrollCutoffDay)
        .put("nationalHolidayIsOff", s.nationalHolidayIsOff)
        .put("cutiBersamaIsOff", s.cutiBersamaIsOff)
        .put("themeMode", s.themeMode.name)
        .put("annual", JSONObject().put("quota", s.annual.quota).put("maxPeriods", s.annual.maxPeriods)
            .put("maxDaysPerPeriod", s.annual.maxDaysPerPeriod).put("yearBasis", s.annual.yearBasis.name)
            .put("rules", rules(s.annual.rules)))
        .put("family", JSONObject().put("quota", s.family.quota).put("cycleMonths", s.family.cycleMonths)
            .put("cycleStart", s.family.cycleStart?.toString() ?: "").put("firstAfterFullCycle", s.family.firstAfterFullCycle)
            .put("policyConfirmed", s.family.policyConfirmed).put("rules", rules(s.family.rules)))
        .put("notif", JSONObject().put("offDay", s.notif.offDay).put("spl", s.notif.spl).put("holiday", s.notif.holiday)
            .put("leave", s.notif.leave).put("familyCycle", s.notif.familyCycle).put("lowBalance", s.notif.lowBalance)
            .put("hour", s.notif.hour).put("lowThreshold", s.notif.lowThreshold))
        .put("holidayUpdateUrl", s.holidayUpdateUrl)

    private fun decodeSettings(o: JSONObject): AppSettings {
        val d = AppSettings()
        val a = o.optJSONObject("annual")
        val f = o.optJSONObject("family")
        val n = o.optJSONObject("notif")
        val off = o.optJSONArray("offDays")
        fun date(s: String?): LocalDate? = s?.takeIf { it.isNotBlank() }?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        return AppSettings(
            employeeName = o.optString("employeeName", d.employeeName),
            employeeId = o.optString("employeeId", d.employeeId),
            department = o.optString("department", d.department),
            division = o.optString("division", d.division),
            company = o.optString("company").ifBlank { d.company },
            location = o.optString("location").ifBlank { d.location },
            workStartDate = date(o.optString("workStartDate")),
            offDays = off?.let { arr -> (0 until arr.length()).mapNotNull { runCatching { DayOfWeek.valueOf(arr.getString(it)) }.getOrNull() }.toSet() } ?: d.offDays,
            payrollCutoffDay = o.optInt("payrollCutoffDay", d.payrollCutoffDay),
            shiftPlans = decodeShiftPlans(o.optString("shiftPlans")),
            nationalHolidayIsOff = o.optBoolean("nationalHolidayIsOff", d.nationalHolidayIsOff),
            cutiBersamaIsOff = o.optBoolean("cutiBersamaIsOff", d.cutiBersamaIsOff),
            themeMode = runCatching { ThemeMode.valueOf(o.optString("themeMode")) }.getOrDefault(d.themeMode),
            annual = if (a == null) d.annual else AnnualLeaveConfig(
                quota = a.optInt("quota", d.annual.quota), maxPeriods = a.optInt("maxPeriods", d.annual.maxPeriods),
                maxDaysPerPeriod = a.optInt("maxDaysPerPeriod", d.annual.maxDaysPerPeriod),
                yearBasis = runCatching { LeaveYearBasis.valueOf(a.optString("yearBasis")) }.getOrDefault(d.annual.yearBasis),
                rules = rules(a.optJSONObject("rules"), d.annual.rules),
            ),
            family = if (f == null) d.family else FamilyLeaveConfig(
                quota = f.optInt("quota", d.family.quota), cycleMonths = f.optInt("cycleMonths", d.family.cycleMonths),
                cycleStart = date(f.optString("cycleStart")),
                firstAfterFullCycle = f.optBoolean("firstAfterFullCycle", d.family.firstAfterFullCycle),
                policyConfirmed = f.optBoolean("policyConfirmed", d.family.policyConfirmed),
                rules = rules(f.optJSONObject("rules"), d.family.rules),
            ),
            notif = if (n == null) d.notif else NotificationConfig(
                offDay = n.optBoolean("offDay", true), spl = n.optBoolean("spl", true), holiday = n.optBoolean("holiday", true),
                leave = n.optBoolean("leave", true), familyCycle = n.optBoolean("familyCycle", true),
                lowBalance = n.optBoolean("lowBalance", true), hour = n.optInt("hour", d.notif.hour),
                lowThreshold = n.optInt("lowThreshold", d.notif.lowThreshold),
            ),
            holidayUpdateUrl = o.optString("holidayUpdateUrl", ""),
        )
    }
}
