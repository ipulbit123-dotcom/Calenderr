package id.tsi.imip.workcalendar

import android.app.Application
import id.tsi.imip.workcalendar.data.AppDatabase
import id.tsi.imip.workcalendar.data.AppRepository
import id.tsi.imip.workcalendar.data.SettingsRepository
import id.tsi.imip.workcalendar.notify.Notifications
import id.tsi.imip.workcalendar.notify.ReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import id.tsi.imip.workcalendar.widget.WorkWidget

class AppContainer(app: Application) {
    val database: AppDatabase = AppDatabase.create(app)
    val settingsRepository = SettingsRepository(app)
    val repository = AppRepository(app, database, settingsRepository)
}

class WorkCalendarApp : Application() {
    lateinit var container: AppContainer
        private set

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        Notifications.createChannels(this)
        appScope.launch {
            runCatching { container.repository.seedBundledHolidaysIfNeeded() }
            val s = container.settingsRepository.current()
            ReminderScheduler.schedule(this@WorkCalendarApp, s.notif.hour, replace = false)
        }
        observeForWidget()
    }

    /** Widget layar utama diperbarui setiap kali jadwal, cuti, libur, atau pengaturan berubah. */
    @OptIn(FlowPreview::class)
    private fun observeForWidget() {
        val r = container.repository
        appScope.launch {
            combine(r.settings, r.holidays, r.schedules, r.leaves) { _, _, _, _ -> Unit }
                .debounce(800)
                .collectLatest { WorkWidget.refresh(this@WorkCalendarApp) }
        }
    }
}
