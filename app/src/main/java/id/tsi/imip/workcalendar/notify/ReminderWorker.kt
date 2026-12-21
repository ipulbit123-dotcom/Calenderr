package id.tsi.imip.workcalendar.notify

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import id.tsi.imip.workcalendar.WorkCalendarApp
import id.tsi.imip.workcalendar.domain.AppTime
import id.tsi.imip.workcalendar.domain.DayStatus
import id.tsi.imip.workcalendar.domain.ScheduleType
import id.tsi.imip.workcalendar.domain.fullDate
import id.tsi.imip.workcalendar.widget.WorkWidget
import java.time.Duration
import java.time.LocalDate
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

/**
 * Berjalan sekali sehari (jam sesuai pengaturan) dan mengirim pengingat untuk besok.
 * Setiap pengingat hanya dikirim sekali (dicatat dengan kunci unik).
 */
class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as WorkCalendarApp
        val repo = app.container.repository
        val engine = repo.snapshotEngine()
        val s = engine.settings
        val today = AppTime.today()
        val tomorrow = today.plusDays(1)
        val info = engine.dayInfo(tomorrow)
        val sent = repo.settingsRepo.notifiedKeys().toMutableSet()

        fun once(key: String, channel: String, title: String, text: String) {
            if (key in sent) return
            Notifications.show(applicationContext, channel, key.hashCode(), title, text)
            sent += key
        }

        val dateText = tomorrow.fullDate()
        if (s.notif.offDay && info.status == DayStatus.OFF) {
            once("off:$tomorrow", Notifications.CH_SCHEDULE, "Besok hari OFF", "$dateText adalah hari OFF Anda.")
        }
        if (s.notif.spl) {
            info.schedules.filter { it.type == ScheduleType.SPL }.forEach { spl ->
                val time = if (spl.startTime.isNotBlank()) " pukul ${spl.startTime}" else ""
                val title = spl.title.takeIf { it.isNotBlank() } ?: "SPL"
                once("spl:$tomorrow:${spl.id}", Notifications.CH_SCHEDULE, "Pengingat SPL besok", "$title$time • $dateText")
            }
            engine.dayInfo(today).schedules.filter { it.type == ScheduleType.SPL }.forEach { spl ->
                val time = if (spl.startTime.isNotBlank()) " pukul ${spl.startTime}" else ""
                once("spl:$today:${spl.id}", Notifications.CH_SCHEDULE, "Jadwal SPL hari ini", "${spl.title.ifBlank { "SPL" }}$time")
            }
        }
        if (s.notif.holiday && info.holidays.isNotEmpty()) {
            val names = info.holidays.joinToString(", ") { it.name }
            once("hol:$tomorrow", Notifications.CH_HOLIDAY, "Besok tanggal merah", "$names • $dateText")
        }
        if (s.notif.leave) {
            engine.leaves.filter { it.startDate == tomorrow }.forEach { l ->
                once("leave:${l.id}:${l.startDate}", Notifications.CH_LEAVE, "${l.type.label} dimulai besok",
                    "${l.days} hari, ${l.startDate.fullDate()} – ${l.endDate.fullDate()}")
            }
        }
        if (s.notif.familyCycle) {
            listOf(today, tomorrow).filter { engine.isFamilyEntitlementDate(it) }.forEach { d ->
                once("family:$d", Notifications.CH_LEAVE, "Hak cuti family baru",
                    "Periode cuti family baru mulai ${d.fullDate()} (jatah ${s.family.quota} hari).")
            }
        }
        if (s.notif.lowBalance) {
            val a = engine.annualSummary(today)
            if (a.used > 0 && a.remaining <= s.notif.lowThreshold) {
                once("lowA:${a.periodStart}:${a.remaining}", Notifications.CH_LEAVE, "Sisa cuti tahunan hampir habis",
                    "Sisa cuti tahunan Anda ${a.remaining} hari.")
            }
            val f = engine.familySummary(today)
            if (f.available && f.used > 0 && f.remaining <= s.notif.lowThreshold) {
                once("lowF:${f.windowStart}:${f.remaining}", Notifications.CH_LEAVE, "Sisa cuti family hampir habis",
                    "Sisa cuti family siklus ini ${f.remaining} hari.")
            }
        }

        // Buang kunci lama (> 60 hari) agar penyimpanan tetap kecil.
        val limit = today.minusDays(60)
        val pruned = sent.filter { key ->
            val date = Regex("\\d{4}-\\d{2}-\\d{2}").find(key)?.value?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            date == null || !date.isBefore(limit)
        }.toSet()
        repo.settingsRepo.setNotifiedKeys(pruned)
        WorkWidget.refresh(applicationContext)
        return Result.success()
    }
}

object ReminderScheduler {
    private const val NAME = "daily_reminder"

    fun schedule(context: Context, hour: Int, replace: Boolean) {
        val now = ZonedDateTime.now(AppTime.zone)
        var next = now.withHour(hour.coerceIn(0, 23)).withMinute(0).withSecond(0).withNano(0)
        if (!next.isAfter(now)) next = next.plusDays(1)
        val delay = Duration.between(now, next).toMillis()
        val request = PeriodicWorkRequestBuilder<ReminderWorker>(1, TimeUnit.DAYS)
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            NAME,
            if (replace) ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE else ExistingPeriodicWorkPolicy.KEEP,
            request,
        )
    }

    fun runNow(context: Context) {
        WorkManager.getInstance(context).enqueue(OneTimeWorkRequestBuilder<ReminderWorker>().build())
    }
}
