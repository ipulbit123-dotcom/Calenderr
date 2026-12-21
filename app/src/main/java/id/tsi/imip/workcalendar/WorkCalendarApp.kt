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
import kotlinx.coroutines.launch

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
    }
}
