package id.tsi.workcalendar.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.LocalDate

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class SettingsStore(private val context: Context) {

    private object K {
        val name = stringPreferencesKey("employee_name")
        val company = stringPreferencesKey("company")
        val location = stringPreferencesKey("location")
        val startDate = stringPreferencesKey("start_date")
        val offDays = stringPreferencesKey("off_days")
        val holidayOff = booleanPreferencesKey("holiday_off")
        val cbOff = booleanPreferencesKey("cuti_bersama_off")
        val annualQuota = intPreferencesKey("annual_quota")
        val annualMaxPer = intPreferencesKey("annual_max_per_period")
        val annualMaxPeriods = intPreferencesKey("annual_max_periods")
        val annualMode = stringPreferencesKey("annual_year_mode")
        val annualWait = intPreferencesKey("annual_wait_months")
        val exOff = booleanPreferencesKey("count_ex_off")
        val exNat = booleanPreferencesKey("count_ex_national")
        val exCb = booleanPreferencesKey("count_ex_cb")
        val exCompany = booleanPreferencesKey("count_ex_company")
        val famQuota = intPreferencesKey("family_quota")
        val famCycle = intPreferencesKey("family_cycle_months")
        val famStart = stringPreferencesKey("family_cycle_start")
        val famRenew = booleanPreferencesKey("family_renew")
        val famConfirmed = booleanPreferencesKey("family_confirmed")
        val famCountMode = stringPreferencesKey("family_count_mode")
        val nOff = booleanPreferencesKey("n_off")
        val nSpl = booleanPreferencesKey("n_spl")
        val nHoliday = booleanPreferencesKey("n_holiday")
        val nLeave = booleanPreferencesKey("n_leave")
        val nFamily = booleanPreferencesKey("n_family")
        val nLow = booleanPreferencesKey("n_low")
        val lowThreshold = intPreferencesKey("low_threshold")
        val reminderHour = intPreferencesKey("reminder_hour")
        val theme = stringPreferencesKey("theme")

        // Status internal (bukan pengaturan pengguna)
        val holidayDataVersion = intPreferencesKey("holiday_data_version")
        val lowLeaveNotifiedKey = stringPreferencesKey("low_leave_notified")
    }

    val settings: Flow<AppSettings> = context.dataStore.data.map { it.toSettings() }

    suspend fun current(): AppSettings = settings.first()

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        context.dataStore.edit { prefs ->
            val updated = transform(prefs.toSettings())
            prefs.write(updated)
        }
    }

    suspend fun replaceAll(settings: AppSettings) {
        context.dataStore.edit { it.write(settings) }
    }

    suspend fun holidayDataVersion(): Int = context.dataStore.data.first()[K.holidayDataVersion] ?: 0

    suspend fun setHolidayDataVersion(v: Int) {
        context.dataStore.edit { it[K.holidayDataVersion] = v }
    }

    suspend fun lowLeaveNotifiedKey(): String = context.dataStore.data.first()[K.lowLeaveNotifiedKey] ?: ""

    suspend fun setLowLeaveNotifiedKey(v: String) {
        context.dataStore.edit { it[K.lowLeaveNotifiedKey] = v }
    }

    private fun Preferences.toSettings(): AppSettings {
        val d = AppSettings()
        return AppSettings(
            employeeName = this[K.name] ?: d.employeeName,
            company = this[K.company] ?: d.company,
            location = this[K.location] ?: d.location,
            startDate = this[K.startDate]?.let { parseDate(it) },
            offDays = this[K.offDays]?.let { decodeDays(it) } ?: d.offDays,
            holidayIsDayOff = this[K.holidayOff] ?: d.holidayIsDayOff,
            cutiBersamaIsDayOff = this[K.cbOff] ?: d.cutiBersamaIsDayOff,
            annualQuota = this[K.annualQuota] ?: d.annualQuota,
            annualMaxPerPeriod = this[K.annualMaxPer] ?: d.annualMaxPerPeriod,
            annualMaxPeriods = this[K.annualMaxPeriods] ?: d.annualMaxPeriods,
            annualYearMode = enumOr(this[K.annualMode], d.annualYearMode),
            annualWaitMonths = this[K.annualWait] ?: d.annualWaitMonths,
            countExcludeOff = this[K.exOff] ?: d.countExcludeOff,
            countExcludeNational = this[K.exNat] ?: d.countExcludeNational,
            countExcludeCutiBersama = this[K.exCb] ?: d.countExcludeCutiBersama,
            countExcludeCompany = this[K.exCompany] ?: d.countExcludeCompany,
            familyQuota = this[K.famQuota] ?: d.familyQuota,
            familyCycleMonths = this[K.famCycle] ?: d.familyCycleMonths,
            familyCycleStart = this[K.famStart]?.let { parseDate(it) },
            familyRenewEachCycle = this[K.famRenew] ?: d.familyRenewEachCycle,
            familyPolicyConfirmed = this[K.famConfirmed] ?: d.familyPolicyConfirmed,
            familyCountMode = enumOr(this[K.famCountMode], d.familyCountMode),
            notifOff = this[K.nOff] ?: d.notifOff,
            notifSpl = this[K.nSpl] ?: d.notifSpl,
            notifHoliday = this[K.nHoliday] ?: d.notifHoliday,
            notifLeave = this[K.nLeave] ?: d.notifLeave,
            notifFamily = this[K.nFamily] ?: d.notifFamily,
            notifLowLeave = this[K.nLow] ?: d.notifLowLeave,
            lowLeaveThreshold = this[K.lowThreshold] ?: d.lowLeaveThreshold,
            reminderHour = this[K.reminderHour] ?: d.reminderHour,
            themeMode = enumOr(this[K.theme], d.themeMode),
        )
    }

    private fun MutablePreferences.write(s: AppSettings) {
        this[K.name] = s.employeeName
        this[K.company] = s.company
        this[K.location] = s.location
        if (s.startDate != null) this[K.startDate] = s.startDate.toString() else remove(K.startDate)
        this[K.offDays] = encodeDays(s.offDays)
        this[K.holidayOff] = s.holidayIsDayOff
        this[K.cbOff] = s.cutiBersamaIsDayOff
        this[K.annualQuota] = s.annualQuota
        this[K.annualMaxPer] = s.annualMaxPerPeriod
        this[K.annualMaxPeriods] = s.annualMaxPeriods
        this[K.annualMode] = s.annualYearMode.name
        this[K.annualWait] = s.annualWaitMonths
        this[K.exOff] = s.countExcludeOff
        this[K.exNat] = s.countExcludeNational
        this[K.exCb] = s.countExcludeCutiBersama
        this[K.exCompany] = s.countExcludeCompany
        this[K.famQuota] = s.familyQuota
        this[K.famCycle] = s.familyCycleMonths
        if (s.familyCycleStart != null) this[K.famStart] = s.familyCycleStart.toString() else remove(K.famStart)
        this[K.famRenew] = s.familyRenewEachCycle
        this[K.famConfirmed] = s.familyPolicyConfirmed
        this[K.famCountMode] = s.familyCountMode.name
        this[K.nOff] = s.notifOff
        this[K.nSpl] = s.notifSpl
        this[K.nHoliday] = s.notifHoliday
        this[K.nLeave] = s.notifLeave
        this[K.nFamily] = s.notifFamily
        this[K.nLow] = s.notifLowLeave
        this[K.lowThreshold] = s.lowLeaveThreshold
        this[K.reminderHour] = s.reminderHour
        this[K.theme] = s.themeMode.name
    }

    companion object {
        fun encodeDays(days: Set<DayOfWeek>): String = days.map { it.value }.sorted().joinToString(",")

        fun decodeDays(raw: String): Set<DayOfWeek> =
            raw.split(",").mapNotNull { it.trim().toIntOrNull() }
                .filter { it in 1..7 }.map { DayOfWeek.of(it) }.toSet()

        fun parseDate(raw: String): LocalDate? = runCatching { LocalDate.parse(raw) }.getOrNull()

        inline fun <reified E : Enum<E>> enumOr(raw: String?, default: E): E =
            raw?.let { r -> enumValues<E>().firstOrNull { it.name == r } } ?: default

        /** Serialisasi pengaturan untuk backup. */
        fun toJson(s: AppSettings): JSONObject = JSONObject().apply {
            put("employeeName", s.employeeName)
            put("company", s.company)
            put("location", s.location)
            put("startDate", s.startDate?.toString() ?: "")
            put("offDays", encodeDays(s.offDays))
            put("holidayIsDayOff", s.holidayIsDayOff)
            put("cutiBersamaIsDayOff", s.cutiBersamaIsDayOff)
            put("annualQuota", s.annualQuota)
            put("annualMaxPerPeriod", s.annualMaxPerPeriod)
            put("annualMaxPeriods", s.annualMaxPeriods)
            put("annualYearMode", s.annualYearMode.name)
            put("annualWaitMonths", s.annualWaitMonths)
            put("countExcludeOff", s.countExcludeOff)
            put("countExcludeNational", s.countExcludeNational)
            put("countExcludeCutiBersama", s.countExcludeCutiBersama)
            put("countExcludeCompany", s.countExcludeCompany)
            put("familyQuota", s.familyQuota)
            put("familyCycleMonths", s.familyCycleMonths)
            put("familyCycleStart", s.familyCycleStart?.toString() ?: "")
            put("familyRenewEachCycle", s.familyRenewEachCycle)
            put("familyPolicyConfirmed", s.familyPolicyConfirmed)
            put("familyCountMode", s.familyCountMode.name)
            put("notifOff", s.notifOff)
            put("notifSpl", s.notifSpl)
            put("notifHoliday", s.notifHoliday)
            put("notifLeave", s.notifLeave)
            put("notifFamily", s.notifFamily)
            put("notifLowLeave", s.notifLowLeave)
            put("lowLeaveThreshold", s.lowLeaveThreshold)
            put("reminderHour", s.reminderHour)
            put("themeMode", s.themeMode.name)
        }

        fun fromJson(o: JSONObject): AppSettings {
            val d = AppSettings()
            return AppSettings(
                employeeName = o.optString("employeeName", d.employeeName),
                company = o.optString("company", d.company),
                location = o.optString("location", d.location),
                startDate = o.optString("startDate", "").takeIf { it.isNotBlank() }?.let { parseDate(it) },
                offDays = o.optString("offDays", "").takeIf { it.isNotBlank() }?.let { decodeDays(it) } ?: d.offDays,
                holidayIsDayOff = o.optBoolean("holidayIsDayOff", d.holidayIsDayOff),
                cutiBersamaIsDayOff = o.optBoolean("cutiBersamaIsDayOff", d.cutiBersamaIsDayOff),
                annualQuota = o.optInt("annualQuota", d.annualQuota),
                annualMaxPerPeriod = o.optInt("annualMaxPerPeriod", d.annualMaxPerPeriod),
                annualMaxPeriods = o.optInt("annualMaxPeriods", d.annualMaxPeriods),
                annualYearMode = enumOr(o.optString("annualYearMode"), d.annualYearMode),
                annualWaitMonths = o.optInt("annualWaitMonths", d.annualWaitMonths),
                countExcludeOff = o.optBoolean("countExcludeOff", d.countExcludeOff),
                countExcludeNational = o.optBoolean("countExcludeNational", d.countExcludeNational),
                countExcludeCutiBersama = o.optBoolean("countExcludeCutiBersama", d.countExcludeCutiBersama),
                countExcludeCompany = o.optBoolean("countExcludeCompany", d.countExcludeCompany),
                familyQuota = o.optInt("familyQuota", d.familyQuota),
                familyCycleMonths = o.optInt("familyCycleMonths", d.familyCycleMonths),
                familyCycleStart = o.optString("familyCycleStart", "").takeIf { it.isNotBlank() }?.let { parseDate(it) },
                familyRenewEachCycle = o.optBoolean("familyRenewEachCycle", d.familyRenewEachCycle),
                familyPolicyConfirmed = o.optBoolean("familyPolicyConfirmed", d.familyPolicyConfirmed),
                familyCountMode = enumOr(o.optString("familyCountMode"), d.familyCountMode),
                notifOff = o.optBoolean("notifOff", d.notifOff),
                notifSpl = o.optBoolean("notifSpl", d.notifSpl),
                notifHoliday = o.optBoolean("notifHoliday", d.notifHoliday),
                notifLeave = o.optBoolean("notifLeave", d.notifLeave),
                notifFamily = o.optBoolean("notifFamily", d.notifFamily),
                notifLowLeave = o.optBoolean("notifLowLeave", d.notifLowLeave),
                lowLeaveThreshold = o.optInt("lowLeaveThreshold", d.lowLeaveThreshold),
                reminderHour = o.optInt("reminderHour", d.reminderHour),
                themeMode = enumOr(o.optString("themeMode"), d.themeMode),
            )
        }
    }
}
