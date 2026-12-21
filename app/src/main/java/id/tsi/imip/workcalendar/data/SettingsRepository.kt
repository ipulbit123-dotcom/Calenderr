package id.tsi.imip.workcalendar.data

import android.content.Context
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import id.tsi.imip.workcalendar.domain.AnnualLeaveConfig
import id.tsi.imip.workcalendar.domain.AppSettings
import id.tsi.imip.workcalendar.domain.FamilyLeaveConfig
import id.tsi.imip.workcalendar.domain.LeaveCountRules
import id.tsi.imip.workcalendar.domain.LeaveYearBasis
import id.tsi.imip.workcalendar.domain.NotificationConfig
import id.tsi.imip.workcalendar.domain.ThemeMode
import id.tsi.imip.workcalendar.io.JsonCodec
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.DayOfWeek
import java.time.LocalDate

private val Context.dataStore by preferencesDataStore(name = "settings")

class SettingsRepository(private val context: Context) {

    private object K {
        val NAME = stringPreferencesKey("employee_name")
        val EMP_ID = stringPreferencesKey("employee_id")
        val DEPARTMENT = stringPreferencesKey("department")
        val DIVISION = stringPreferencesKey("division")
        val COMPANY = stringPreferencesKey("company")
        val LOCATION = stringPreferencesKey("location")
        val PHOTO_VER = longPreferencesKey("profile_photo_version")
        val WORK_START = stringPreferencesKey("work_start")
        val OFF_DAYS = stringSetPreferencesKey("off_days")
        val PAYROLL_CUTOFF = intPreferencesKey("payroll_cutoff")
        val SHIFT_PLANS = stringPreferencesKey("shift_plans")
        val HOLIDAY_OFF = booleanPreferencesKey("holiday_is_off")
        val CUTI_BERSAMA_OFF = booleanPreferencesKey("cuti_bersama_is_off")
        val THEME = stringPreferencesKey("theme")

        val A_QUOTA = intPreferencesKey("annual_quota")
        val A_PERIODS = intPreferencesKey("annual_max_periods")
        val A_PER = intPreferencesKey("annual_max_per_period")
        val A_BASIS = stringPreferencesKey("annual_basis")
        val A_EX_OFF = booleanPreferencesKey("annual_ex_off")
        val A_EX_HOL = booleanPreferencesKey("annual_ex_hol")
        val A_EX_CB = booleanPreferencesKey("annual_ex_cb")

        val F_QUOTA = intPreferencesKey("family_quota")
        val F_MONTHS = intPreferencesKey("family_cycle_months")
        val F_START = stringPreferencesKey("family_cycle_start")
        val F_FIRST_FULL = booleanPreferencesKey("family_first_after_full")
        val F_CONFIRMED = booleanPreferencesKey("family_confirmed")
        val F_EX_OFF = booleanPreferencesKey("family_ex_off")
        val F_EX_HOL = booleanPreferencesKey("family_ex_hol")
        val F_EX_CB = booleanPreferencesKey("family_ex_cb")

        val N_OFF = booleanPreferencesKey("n_off")
        val N_SPL = booleanPreferencesKey("n_spl")
        val N_HOL = booleanPreferencesKey("n_hol")
        val N_LEAVE = booleanPreferencesKey("n_leave")
        val N_FAMILY = booleanPreferencesKey("n_family")
        val N_LOW = booleanPreferencesKey("n_low")
        val N_HOUR = intPreferencesKey("n_hour")
        val N_THRESHOLD = intPreferencesKey("n_threshold")

        val HOLIDAY_URL = stringPreferencesKey("holiday_url")
        val HOLIDAY_DATA_VERSION = intPreferencesKey("holiday_data_version")
        val NOTIFIED = stringSetPreferencesKey("notified_keys")
    }

    private val prefs: Flow<Preferences> = context.dataStore.data.catch { emit(emptyPreferences()) }

    val settings: Flow<AppSettings> = prefs.map { read(it) }

    suspend fun current(): AppSettings = settings.first()

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        context.dataStore.edit { p -> write(p, transform(read(p))) }
    }

    suspend fun replace(settings: AppSettings) {
        context.dataStore.edit { p -> write(p, settings) }
    }

    suspend fun holidayDataVersion(): Int = prefs.first()[K.HOLIDAY_DATA_VERSION] ?: 0

    suspend fun setHolidayDataVersion(v: Int) {
        context.dataStore.edit { it[K.HOLIDAY_DATA_VERSION] = v }
    }

    suspend fun notifiedKeys(): Set<String> = prefs.first()[K.NOTIFIED] ?: emptySet()

    suspend fun setNotifiedKeys(keys: Set<String>) {
        context.dataStore.edit { it[K.NOTIFIED] = keys }
    }

    private fun read(p: Preferences): AppSettings {
        val d = AppSettings()
        return AppSettings(
            employeeName = p[K.NAME] ?: d.employeeName,
            employeeId = p[K.EMP_ID] ?: d.employeeId,
            department = p[K.DEPARTMENT] ?: d.department,
            division = p[K.DIVISION] ?: d.division,
            profilePhotoVersion = p[K.PHOTO_VER] ?: d.profilePhotoVersion,
            company = p[K.COMPANY]?.takeIf { it.isNotBlank() } ?: d.company,
            location = p[K.LOCATION]?.takeIf { it.isNotBlank() } ?: d.location,
            workStartDate = p[K.WORK_START]?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
            offDays = p[K.OFF_DAYS]?.mapNotNull { runCatching { DayOfWeek.valueOf(it) }.getOrNull() }?.toSet() ?: d.offDays,
            payrollCutoffDay = p[K.PAYROLL_CUTOFF] ?: d.payrollCutoffDay,
            shiftPlans = JsonCodec.decodeShiftPlans(p[K.SHIFT_PLANS]),
            nationalHolidayIsOff = p[K.HOLIDAY_OFF] ?: d.nationalHolidayIsOff,
            cutiBersamaIsOff = p[K.CUTI_BERSAMA_OFF] ?: d.cutiBersamaIsOff,
            themeMode = p[K.THEME]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: d.themeMode,
            annual = AnnualLeaveConfig(
                quota = p[K.A_QUOTA] ?: d.annual.quota,
                maxPeriods = p[K.A_PERIODS] ?: d.annual.maxPeriods,
                maxDaysPerPeriod = p[K.A_PER] ?: d.annual.maxDaysPerPeriod,
                yearBasis = p[K.A_BASIS]?.let { runCatching { LeaveYearBasis.valueOf(it) }.getOrNull() } ?: d.annual.yearBasis,
                rules = LeaveCountRules(
                    excludeOffDays = p[K.A_EX_OFF] ?: d.annual.rules.excludeOffDays,
                    excludeHolidays = p[K.A_EX_HOL] ?: d.annual.rules.excludeHolidays,
                    excludeCutiBersama = p[K.A_EX_CB] ?: d.annual.rules.excludeCutiBersama,
                ),
            ),
            family = FamilyLeaveConfig(
                quota = p[K.F_QUOTA] ?: d.family.quota,
                cycleMonths = p[K.F_MONTHS] ?: d.family.cycleMonths,
                cycleStart = p[K.F_START]?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
                firstAfterFullCycle = p[K.F_FIRST_FULL] ?: d.family.firstAfterFullCycle,
                policyConfirmed = p[K.F_CONFIRMED] ?: d.family.policyConfirmed,
                rules = LeaveCountRules(
                    excludeOffDays = p[K.F_EX_OFF] ?: d.family.rules.excludeOffDays,
                    excludeHolidays = p[K.F_EX_HOL] ?: d.family.rules.excludeHolidays,
                    excludeCutiBersama = p[K.F_EX_CB] ?: d.family.rules.excludeCutiBersama,
                ),
            ),
            notif = NotificationConfig(
                offDay = p[K.N_OFF] ?: d.notif.offDay,
                spl = p[K.N_SPL] ?: d.notif.spl,
                holiday = p[K.N_HOL] ?: d.notif.holiday,
                leave = p[K.N_LEAVE] ?: d.notif.leave,
                familyCycle = p[K.N_FAMILY] ?: d.notif.familyCycle,
                lowBalance = p[K.N_LOW] ?: d.notif.lowBalance,
                hour = p[K.N_HOUR] ?: d.notif.hour,
                lowThreshold = p[K.N_THRESHOLD] ?: d.notif.lowThreshold,
            ),
            holidayUpdateUrl = p[K.HOLIDAY_URL] ?: d.holidayUpdateUrl,
        )
    }

    private fun write(p: MutablePreferences, s: AppSettings) {
        p[K.NAME] = s.employeeName
        p[K.EMP_ID] = s.employeeId
        p[K.DEPARTMENT] = s.department
        p[K.DIVISION] = s.division
        p[K.PHOTO_VER] = s.profilePhotoVersion
        p[K.COMPANY] = s.company
        p[K.LOCATION] = s.location
        if (s.workStartDate != null) p[K.WORK_START] = s.workStartDate.toString() else p.remove(K.WORK_START)
        p[K.OFF_DAYS] = s.offDays.map { it.name }.toSet()
        p[K.PAYROLL_CUTOFF] = s.payrollCutoffDay
        p[K.SHIFT_PLANS] = JsonCodec.encodeShiftPlans(s.shiftPlans)
        p[K.HOLIDAY_OFF] = s.nationalHolidayIsOff
        p[K.CUTI_BERSAMA_OFF] = s.cutiBersamaIsOff
        p[K.THEME] = s.themeMode.name

        p[K.A_QUOTA] = s.annual.quota
        p[K.A_PERIODS] = s.annual.maxPeriods
        p[K.A_PER] = s.annual.maxDaysPerPeriod
        p[K.A_BASIS] = s.annual.yearBasis.name
        p[K.A_EX_OFF] = s.annual.rules.excludeOffDays
        p[K.A_EX_HOL] = s.annual.rules.excludeHolidays
        p[K.A_EX_CB] = s.annual.rules.excludeCutiBersama

        p[K.F_QUOTA] = s.family.quota
        p[K.F_MONTHS] = s.family.cycleMonths
        if (s.family.cycleStart != null) p[K.F_START] = s.family.cycleStart.toString() else p.remove(K.F_START)
        p[K.F_FIRST_FULL] = s.family.firstAfterFullCycle
        p[K.F_CONFIRMED] = s.family.policyConfirmed
        p[K.F_EX_OFF] = s.family.rules.excludeOffDays
        p[K.F_EX_HOL] = s.family.rules.excludeHolidays
        p[K.F_EX_CB] = s.family.rules.excludeCutiBersama

        p[K.N_OFF] = s.notif.offDay
        p[K.N_SPL] = s.notif.spl
        p[K.N_HOL] = s.notif.holiday
        p[K.N_LEAVE] = s.notif.leave
        p[K.N_FAMILY] = s.notif.familyCycle
        p[K.N_LOW] = s.notif.lowBalance
        p[K.N_HOUR] = s.notif.hour
        p[K.N_THRESHOLD] = s.notif.lowThreshold

        p[K.HOLIDAY_URL] = s.holidayUpdateUrl
    }
}
