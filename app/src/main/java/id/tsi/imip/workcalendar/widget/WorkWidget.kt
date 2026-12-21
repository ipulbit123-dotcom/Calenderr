package id.tsi.imip.workcalendar.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalSize
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.color.ColorProvider as DayNightColor
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import id.tsi.imip.workcalendar.MainActivity
import id.tsi.imip.workcalendar.WorkCalendarApp
import id.tsi.imip.workcalendar.domain.AppTime
import id.tsi.imip.workcalendar.domain.DayStatus
import id.tsi.imip.workcalendar.domain.ID_LOCALE
import id.tsi.imip.workcalendar.domain.ShiftPattern
import id.tsi.imip.workcalendar.domain.dayMonth
import java.time.format.DateTimeFormatter

/** Data ringkas yang ditampilkan widget. */
private data class WidgetData(
    val dayName: String,
    val dateText: String,
    val dayNumber: String,
    val status: DayStatus,
    val statusText: String,
    val detail: String,
    val nextText: String?,
    val annualLeft: Int,
    val familyLeft: Int?,
    val splText: String,
)

class WorkWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Responsive(setOf(SMALL, WIDE, TALL))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val data = loadData(context)
        provideContent { WidgetContent(data) }
    }

    private suspend fun loadData(context: Context): WidgetData {
        val app = context.applicationContext as WorkCalendarApp
        val engine = app.container.repository.snapshotEngine()
        val today = AppTime.today()
        val info = engine.dayInfo(today)
        val next = engine.nextNotableDay(today, maxDays = 60)
        val family = engine.familySummary(today)
        val statusText = when (info.status) {
            DayStatus.WORK -> if (info.shift.plan.pattern == ShiftPattern.REGULAR) "KERJA" else info.shift.slot.label.uppercase()
            DayStatus.OFF -> "OFF"
            DayStatus.SPL -> "SPL"
            DayStatus.ANNUAL_LEAVE -> "CUTI TAHUNAN"
            DayStatus.FAMILY_LEAVE -> "CUTI FAMILY"
            DayStatus.CUTI_BERSAMA -> "CUTI BERSAMA"
            else -> "LIBUR"
        }
        val detail = info.holidays.firstOrNull()?.name
            ?: info.schedules.firstOrNull()?.let { s -> s.title.ifBlank { s.type.label } + if (s.startTime.isNotBlank()) " ${s.startTime}" else "" }
            ?: if (!info.shift.slot.isOff && info.status == DayStatus.WORK) "Jam ${info.shift.slot.timeText}" else info.status.label
        return WidgetData(
            dayName = today.format(DateTimeFormatter.ofPattern("EEEE", ID_LOCALE)),
            dateText = today.format(DateTimeFormatter.ofPattern("d MMMM yyyy", ID_LOCALE)),
            dayNumber = today.dayOfMonth.toString(),
            status = info.status,
            statusText = statusText,
            detail = detail,
            nextText = next?.let { "${it.date.format(DateTimeFormatter.ofPattern("EEE", ID_LOCALE))}, ${it.date.dayMonth()} • ${it.status.label}" },
            annualLeft = engine.annualSummary(today).remaining,
            familyLeft = if (family.available) family.remaining else null,
            splText = engine.payrollSummary(today).let { p ->
                "SPL periode gaji: ${p.splDays} hari • ${p.totalMinutes / 60} jam" + if (p.totalMinutes % 60 != 0) " ${p.totalMinutes % 60} mnt" else ""
            },
        )
    }

    companion object {
        private val SMALL = DpSize(110.dp, 110.dp)
        private val WIDE = DpSize(240.dp, 110.dp)
        private val TALL = DpSize(240.dp, 180.dp)

        /**
         * Meminta launcher menyematkan widget langsung ke layar utama (Android 8+).
         * Mengembalikan false jika launcher tidak mendukung.
         */
        fun requestPin(context: Context): Boolean {
            val mgr = context.getSystemService(AppWidgetManager::class.java) ?: return false
            if (!mgr.isRequestPinAppWidgetSupported) return false
            return mgr.requestPinAppWidget(ComponentName(context, WorkWidgetReceiver::class.java), null, null)
        }

        fun installedCount(context: Context): Int {
            val mgr = context.getSystemService(AppWidgetManager::class.java) ?: return 0
            return mgr.getAppWidgetIds(ComponentName(context, WorkWidgetReceiver::class.java)).size
        }

        /** Memperbarui semua widget yang terpasang. */
        suspend fun refresh(context: Context) {
            runCatching { WorkWidget().updateAll(context) }
        }
    }
}

class WorkWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = WorkWidget()
}

// ---------------------------------------------------------------- Tampilan

private val BG = DayNightColor(day = Color(0xFFFFFFFF), night = Color(0xFF111A2E))
private val TEXT = DayNightColor(day = Color(0xFF0F172A), night = Color(0xFFE2E8F0))
private val MUTED = DayNightColor(day = Color(0xFF475569), night = Color(0xFF94A3B8))

private fun fixed(c: Color) = ColorProvider(c)
private fun statusColor(s: DayStatus) = Color(s.argb)

@Composable
private fun WidgetContent(d: WidgetData) {
    val wide = LocalSize.current.width >= 220.dp
    val tall = LocalSize.current.height >= 170.dp
    val sc = statusColor(d.status)
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(BG)
            .cornerRadius(20.dp)
            .padding(12.dp)
            .clickable(actionStartActivity<MainActivity>()),
    ) {
        Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = GlanceModifier.size(if (tall) 56.dp else 44.dp).background(fixed(sc.copy(alpha = 0.18f))).cornerRadius(14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(d.dayNumber, style = TextStyle(color = TEXT, fontSize = if (wide) 22.sp else 18.sp, fontWeight = FontWeight.Bold))
            }
            Spacer(GlanceModifier.width(10.dp))
            Column(modifier = GlanceModifier.defaultWeight()) {
                Text(d.dayName, style = TextStyle(color = MUTED, fontSize = 12.sp), maxLines = 1)
                Text(d.statusText, style = TextStyle(color = fixed(sc), fontSize = if (wide) 18.sp else 15.sp, fontWeight = FontWeight.Bold), maxLines = 1)
                if (wide) Text(d.dateText, style = TextStyle(color = MUTED, fontSize = 12.sp), maxLines = 1)
            }
        }
        Spacer(GlanceModifier.height(if (tall) 8.dp else 4.dp))
        if (wide && !tall) {
            Text(d.detail, style = TextStyle(color = TEXT, fontSize = 13.sp), maxLines = 1)
            Text(d.splText, style = TextStyle(color = fixed(statusColor(DayStatus.SPL)), fontSize = 12.sp), maxLines = 1)
            Text(
                "Sisa cuti: tahunan ${d.annualLeft} hr" + (d.familyLeft?.let { " • family $it hr" } ?: ""),
                style = TextStyle(color = MUTED, fontSize = 12.sp), maxLines = 1,
            )
        } else if (wide) {
            Text(d.detail, style = TextStyle(color = TEXT, fontSize = 13.sp), maxLines = 1)
            if (d.nextText != null) {
                Text("Berikutnya: ${d.nextText}", style = TextStyle(color = MUTED, fontSize = 12.sp), maxLines = 1)
            }
            Text(d.splText, style = TextStyle(color = fixed(statusColor(DayStatus.SPL)), fontSize = 12.sp), maxLines = 1)
            Spacer(GlanceModifier.height(8.dp))
            Row(modifier = GlanceModifier.fillMaxWidth()) {
                Pill("Cuti tahunan", "${d.annualLeft} hr", statusColor(DayStatus.ANNUAL_LEAVE), GlanceModifier.defaultWeight())
                Spacer(GlanceModifier.width(6.dp))
                Pill("Cuti family", d.familyLeft?.let { "$it hr" } ?: "–", statusColor(DayStatus.FAMILY_LEAVE), GlanceModifier.defaultWeight())
            }
        } else {
            Text("Sisa cuti: ${d.annualLeft} hr", style = TextStyle(color = MUTED, fontSize = 12.sp), maxLines = 1)
            if (d.familyLeft != null) Text("Family: ${d.familyLeft} hr", style = TextStyle(color = MUTED, fontSize = 12.sp), maxLines = 1)
        }
    }
}

@Composable
private fun Pill(label: String, value: String, color: Color, modifier: GlanceModifier) {
    Column(modifier = modifier.background(fixed(color.copy(alpha = 0.15f))).cornerRadius(10.dp).padding(horizontal = 8.dp, vertical = 4.dp)) {
        Text(label, style = TextStyle(color = MUTED, fontSize = 11.sp), maxLines = 1)
        Text(value, style = TextStyle(color = TEXT, fontSize = 14.sp, fontWeight = FontWeight.Bold), maxLines = 1)
    }
}
