package id.tsi.imip.workcalendar.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import id.tsi.imip.workcalendar.WorkCalendarApp
import id.tsi.imip.workcalendar.data.DayNote
import id.tsi.imip.workcalendar.data.Holiday
import id.tsi.imip.workcalendar.data.LeaveRecord
import id.tsi.imip.workcalendar.data.ScheduleEntry
import id.tsi.imip.workcalendar.domain.AppSettings
import id.tsi.imip.workcalendar.domain.AppTime
import id.tsi.imip.workcalendar.domain.CalendarEngine
import id.tsi.imip.workcalendar.domain.HolidaySource
import id.tsi.imip.workcalendar.domain.LeaveType
import id.tsi.imip.workcalendar.domain.LeaveValidation
import id.tsi.imip.workcalendar.domain.ScheduleType
import id.tsi.imip.workcalendar.domain.ShiftPlan
import id.tsi.imip.workcalendar.domain.fullDate
import id.tsi.imip.workcalendar.io.PdfExporter
import id.tsi.imip.workcalendar.notify.Notifications
import id.tsi.imip.workcalendar.notify.ReminderScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.YearMonth

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = (app as WorkCalendarApp).container.repository

    val settings: StateFlow<AppSettings> =
        repo.settings.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    val engine: StateFlow<CalendarEngine> =
        combine(repo.settings, repo.holidays, repo.schedules, repo.notes, repo.leaves) { s, h, sc, n, l ->
            CalendarEngine(s, h, sc, n, l)
        }.flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.Eagerly, CalendarEngine(AppSettings(), emptyList(), emptyList(), emptyList(), emptyList()))

    val visibleMonth = MutableStateFlow(YearMonth.now(AppTime.zone))
    val selectedDate = MutableStateFlow(AppTime.today())
    /** Periode gaji yang sedang dilihat di kalender (null = periode berjalan). */
    val visiblePayMonth = MutableStateFlow<YearMonth?>(null)
    /** Tab aktif di layar Riwayat: 0 cuti, 1 periode gaji, 2 statistik. */
    val historyTab = MutableStateFlow(0)

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages = _messages.asSharedFlow()

    private fun msg(text: String) { _messages.tryEmit(text) }

    private fun launchSafe(success: String? = null, block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
                if (success != null) msg(success)
            } catch (e: Exception) {
                msg("Gagal: ${e.message ?: e.javaClass.simpleName}")
            }
        }
    }

    // ------------------------------------------------------------ Navigasi kalender

    fun goToToday() {
        val t = AppTime.today()
        selectedDate.value = t
        visibleMonth.value = YearMonth.from(t)
        visiblePayMonth.value = null
    }

    fun select(date: LocalDate) {
        selectedDate.value = date
        visibleMonth.value = YearMonth.from(date)
        visiblePayMonth.value = YearMonth.from(engine.value.payrollPeriod(date).second)
    }

    fun shiftPayMonth(current: YearMonth, delta: Long) { visiblePayMonth.value = current.plusMonths(delta) }

    fun shiftMonth(delta: Long) { visibleMonth.value = visibleMonth.value.plusMonths(delta) }

    // ------------------------------------------------------------ Pengaturan

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch { repo.settingsRepo.update(transform) }
    }

    fun setReminderHour(hour: Int) {
        viewModelScope.launch {
            repo.settingsRepo.update { it.copy(notif = it.notif.copy(hour = hour)) }
            ReminderScheduler.schedule(getApplication<Application>(), hour, replace = true)
        }
    }

    /** Menambah jadwal shift baru (menggantikan jadwal lain dengan tanggal mulai yang sama). */
    fun saveShiftPlan(plan: ShiftPlan) = launchSafe("Jadwal shift disimpan, kalender disesuaikan") {
        repo.settingsRepo.update { s ->
            val id = if (plan.id != 0L) plan.id else System.currentTimeMillis()
            s.copy(shiftPlans = (s.shiftPlans.filter { it.id != id && it.startDate != plan.startDate } + plan.copy(id = id)).sortedBy { it.startDate })
        }
    }

    fun deleteShiftPlan(plan: ShiftPlan) = launchSafe("Jadwal shift dihapus") {
        repo.settingsRepo.update { s -> s.copy(shiftPlans = s.shiftPlans.filter { it.id != plan.id }) }
    }

    fun setProfilePhoto(uri: Uri) = launchSafe("Foto profil diperbarui") { repo.setProfilePhoto(uri) }
    fun removeProfilePhoto() = launchSafe("Foto profil dihapus") { repo.removeProfilePhoto() }

    fun pinWidget() {
        val ctx = getApplication<Application>()
        if (!id.tsi.imip.workcalendar.widget.WorkWidget.requestPin(ctx)) {
            msg("Launcher HP ini tidak mendukung pasang otomatis. Tambahkan manual: tekan lama layar utama › Widget › IMIP Kalender.")
        }
    }

    fun sendTestNotification() {
        val ctx = getApplication<Application>()
        if (!Notifications.canNotify(ctx)) {
            msg("Izin notifikasi belum diberikan. Aktifkan di Pengaturan Android.")
            return
        }
        Notifications.show(ctx, Notifications.CH_SCHEDULE, 9001, "Notifikasi uji", "Pengingat IMIP Kalender berfungsi.")
        ReminderScheduler.runNow(ctx)
    }

    fun recalculateLeaves() = launchSafe {
        val n = repo.recalculateLeaves(engine.value)
        msg(if (n == 0) "Semua catatan cuti sudah sesuai aturan saat ini." else "$n catatan cuti dihitung ulang.")
    }

    // ------------------------------------------------------------ Jadwal & catatan

    fun saveSchedule(entry: ScheduleEntry) = launchSafe("Jadwal disimpan") { repo.saveSchedule(entry) }
    fun deleteSchedule(entry: ScheduleEntry) = launchSafe("Jadwal dihapus") { repo.deleteSchedule(entry) }

    fun setOverride(date: LocalDate, type: ScheduleType?, note: String = "") = launchSafe(
        when (type) {
            ScheduleType.OFF_CHANGE -> "Tanggal dijadikan OFF"
            ScheduleType.WORK_EXTRA -> "Tanggal dijadikan hari kerja"
            else -> "Jadwal dikembalikan ke reguler"
        }
    ) { repo.setOverride(date, type, note) }

    fun saveNote(note: DayNote) = launchSafe("Catatan disimpan") { repo.saveNote(note) }
    fun deleteNote(note: DayNote) = launchSafe("Catatan dihapus") { repo.deleteNote(note) }

    // ------------------------------------------------------------ Cuti

    fun validateLeave(type: LeaveType, start: LocalDate, end: LocalDate, editingId: Long?): LeaveValidation =
        engine.value.validateLeave(type, start, end, editingId)

    fun saveLeave(type: LeaveType, start: LocalDate, end: LocalDate, note: String, existing: LeaveRecord?): Boolean {
        val v = validateLeave(type, start, end, existing?.id)
        if (!v.ok) {
            msg(v.errors.first()); return false
        }
        val record = (existing ?: LeaveRecord(type = type, startDate = start, endDate = end, days = v.days))
            .copy(type = type, startDate = start, endDate = end, days = v.days, note = note)
        launchSafe("${type.label} ${v.days} hari disimpan") { repo.saveLeave(record) }
        return true
    }

    fun deleteLeave(record: LeaveRecord) = launchSafe("Catatan cuti dihapus") { repo.deleteLeave(record) }

    // ------------------------------------------------------------ Hari libur

    fun saveHoliday(h: Holiday) = launchSafe("Hari libur disimpan") { repo.saveHoliday(h.copy(source = HolidaySource.USER)) }
    fun deleteHoliday(h: Holiday) = launchSafe("Hari libur dihapus") { repo.deleteHoliday(h) }

    fun importHolidays(uri: Uri) = launchSafe {
        val n = repo.importHolidaysFromUri(uri)
        msg("$n data libur berhasil diimpor")
    }

    fun updateHolidaysFromUrl(url: String) = launchSafe {
        repo.settingsRepo.update { it.copy(holidayUpdateUrl = url) }
        val n = repo.importHolidaysFromUrl(url)
        msg("$n data libur diperbarui dari internet")
    }

    // ------------------------------------------------------------ Backup, restore, PDF

    fun backup(uri: Uri) = launchSafe("Backup tersimpan") {
        val text = repo.exportBackup()
        withContext(Dispatchers.IO) {
            getApplication<Application>().contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) }
                ?: error("File tujuan tidak dapat ditulis")
        }
    }

    fun restore(uri: Uri) = launchSafe("Data berhasil dipulihkan") {
        val text = withContext(Dispatchers.IO) {
            getApplication<Application>().contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
        } ?: error("File tidak dapat dibaca")
        repo.restoreBackup(text)
    }

    fun exportPdf(uri: Uri, month: YearMonth) = launchSafe("PDF jadwal tersimpan") {
        val e = engine.value
        withContext(Dispatchers.IO) { PdfExporter.exportMonth(getApplication<Application>(), uri, e, month) }
    }

    // ------------------------------------------------------------ Pencarian

    data class SearchResult(val date: LocalDate, val title: String, val subtitle: String)

    fun search(query: String): List<SearchResult> {
        val q = query.trim().lowercase()
        if (q.length < 2) return emptyList()
        val e = engine.value
        val out = mutableListOf<SearchResult>()
        e.holidays.filter { it.name.lowercase().contains(q) }
            .forEach { out += SearchResult(it.date, it.name, "${it.category.label} • ${it.date.fullDate()}") }
        e.schedules.filter { "${it.type.label} ${it.title} ${it.note}".lowercase().contains(q) }
            .forEach { out += SearchResult(it.date, it.title.ifBlank { it.type.label }, "${it.type.label} • ${it.date.fullDate()}") }
        e.notes.filter { it.text.lowercase().contains(q) }
            .forEach { out += SearchResult(it.date, it.text, "Catatan • ${it.date.fullDate()}") }
        e.leaves.filter { "${it.type.label} ${it.note}".lowercase().contains(q) }
            .forEach { out += SearchResult(it.startDate, "${it.type.label} (${it.days} hari)", "${it.startDate.fullDate()} – ${it.endDate.fullDate()}") }
        return out.sortedBy { it.date }
    }
}
