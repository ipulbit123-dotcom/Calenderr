package id.tsi.imip.workcalendar.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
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
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import id.tsi.imip.workcalendar.MainActivity
import id.tsi.imip.workcalendar.WorkCalendarApp
import id.tsi.imip.workcalendar.domain.AppTime
import id.tsi.imip.workcalendar.domain.DayInfo
import id.tsi.imip.workcalendar.domain.DayStatus
import id.tsi.imip.workcalendar.domain.ID_LOCALE
import id.tsi.imip.workcalendar.domain.ShiftPattern
import id.tsi.imip.workcalendar.domain.dayMonth
import id.tsi.imip.workcalendar.domain.label
import java.time.format.DateTimeFormatter
import androidx.glance.color.ColorProvider as DayNightColor

/** Satu sel kalender pada widget. */
private data class Cell(val day: Int, val monthLabel: String?, val argb: Long, val code: String, val isToday: Boolean)

private data class WidgetData(
    val dayName: String,
    val fullDate: String,
    val dayNumber: String,
    val status: DayStatus,
    val statusText: String,
    val detail: String,
    val periodTitle: String,
    val periodRange: String,
    /** Offset kolom (Senin = 0) sebelum tanggal pertama periode. */
    val offset: Int,
    val cells: List<Cell>,
    val splText: String,
    val annualLeft: Int,
    val familyLeft: Int?,
)

class WorkWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Responsive(setOf(SMALL, WIDE, CALENDAR))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val data = loadData(context)
        provideContent { WidgetContent(data) }
    }

    private suspend fun loadData(context: Context): WidgetData {
        val app = context.applicationContext as WorkCalendarApp
        val engine = app.container.repository.snapshotEngine()
        val today = AppTime.today()
        val info = engine.dayInfo(today)
        val family = engine.familySummary(today)
        val payroll = engine.payrollSummary(today)
        val (ps, pe) = engine.payrollPeriod(today)

        val cells = generateSequence(ps) { it.plusDays(1) }.takeWhile { !it.isAfter(pe) }.map { d ->
            val di = engine.dayInfo(d)
            Cell(
                day = d.dayOfMonth,
                monthLabel = if (d == ps || d.dayOfMonth == 1) d.format(DateTimeFormatter.ofPattern("MMM", ID_LOCALE)) else null,
                argb = di.status.argb,
                code = cellCode(di),
                isToday = d == today,
            )
        }.toList()

        return WidgetData(
            dayName = today.format(DateTimeFormatter.ofPattern("EEEE", ID_LOCALE)),
            fullDate = today.format(DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", ID_LOCALE)),
            dayNumber = today.dayOfMonth.toString(),
            status = info.status,
            statusText = statusText(info),
            detail = info.holidays.firstOrNull()?.name
                ?: info.schedules.firstOrNull()?.let { s -> s.title.ifBlank { s.type.label } + if (s.startTime.isNotBlank()) " ${s.startTime}" else "" }
                ?: if (!info.shift.slot.isOff && info.status == DayStatus.WORK) "Jam ${info.shift.slot.timeText}" else info.status.label,
            periodTitle = "Periode ${payroll.payMonth.label()}",
            periodRange = "${ps.dayMonth()} – ${pe.dayMonth()}",
            offset = ps.dayOfWeek.value - 1,
            cells = cells,
            splText = "SPL ${payroll.splDays} hr • ${payroll.totalMinutes / 60} jam" + if (payroll.totalMinutes % 60 != 0) " ${payroll.totalMinutes % 60} mnt" else "",
            annualLeft = engine.annualSummary(today).remaining,
            familyLeft = if (family.available) family.remaining else null,
        )
    }

    private fun statusText(info: DayInfo): String = when (info.status) {
        DayStatus.WORK -> if (info.shift.plan.pattern == ShiftPattern.REGULAR) "Masuk kerja" else info.shift.slot.label
        DayStatus.OFF -> "OFF"
        DayStatus.SPL -> "SPL"
        else -> info.status.label
    }

    /** Kode kecil di bawah angka tanggal (sama seperti kalender aplikasi). */
    private fun cellCode(di: DayInfo): String = when (di.status) {
        DayStatus.OFF -> "OFF"
        DayStatus.SPL -> "SPL"
        DayStatus.ANNUAL_LEAVE, DayStatus.FAMILY_LEAVE -> "CUTI"
        DayStatus.NATIONAL_HOLIDAY, DayStatus.RELIGIOUS_HOLIDAY, DayStatus.CUTI_BERSAMA, DayStatus.COMPANY_HOLIDAY -> "LBR"
        DayStatus.WORK -> if (di.shift.plan.pattern == ShiftPattern.REGULAR) "" else di.shift.slot.code
    }

    companion object {
        private val SMALL = DpSize(110.dp, 110.dp)
        private val WIDE = DpSize(180.dp, 110.dp)
        private val CALENDAR = DpSize(240.dp, 220.dp)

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
private val SUNDAY = DayNightColor(day = Color(0xFFDC2626), night = Color(0xFFF87171))
private val WHITE = ColorProvider(Color.White)

private fun fixed(c: Color) = ColorProvider(c)
private fun col(argb: Long) = Color(argb)
private val WEEKDAYS = listOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min")

@Composable
private fun WidgetContent(d: WidgetData) {
    val size = LocalSize.current
    val root = GlanceModifier
        .fillMaxSize()
        .background(BG)
        .cornerRadius(20.dp)
        .padding(12.dp)
        .clickable(actionStartActivity<MainActivity>())
    when {
        size.width >= 220.dp && size.height >= 200.dp -> CalendarLayout(d, size.height, root)
        size.width >= 170.dp -> WideLayout(d, root)
        else -> SmallLayout(d, root)
    }
}

@Composable
private fun Header(d: WidgetData, compact: Boolean) {
    val sc = col(d.status.argb)
    Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = GlanceModifier.size(if (compact) 40.dp else 46.dp).background(fixed(sc)).cornerRadius(12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(d.dayNumber, style = TextStyle(color = WHITE, fontSize = if (compact) 18.sp else 20.sp, fontWeight = FontWeight.Bold))
        }
        Spacer(GlanceModifier.width(10.dp))
        Column(modifier = GlanceModifier.defaultWeight()) {
            Text(d.fullDate, style = TextStyle(color = TEXT, fontSize = 13.sp, fontWeight = FontWeight.Bold), maxLines = 1)
            Text(
                d.statusText + if (d.detail != d.statusText) " • ${d.detail}" else "",
                style = TextStyle(color = fixed(sc), fontSize = 12.sp, fontWeight = FontWeight.Medium),
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun CalendarLayout(d: WidgetData, height: Dp, root: GlanceModifier) {
    val rows = (d.offset + d.cells.size + 6) / 7
    // Tinggi tersisa dibagi rata untuk baris kalender (header ±52, judul periode ±18, nama hari ±16, footer ±18, padding 24).
    val cellHeight = ((height.value - 24f - 52f - 18f - 16f - 20f) / rows - 3f).coerceIn(22f, 58f).dp
    Column(modifier = root) {
        Header(d, compact = false)
        Spacer(GlanceModifier.height(6.dp))
        Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(d.periodTitle, style = TextStyle(color = TEXT, fontSize = 12.sp, fontWeight = FontWeight.Bold), modifier = GlanceModifier.defaultWeight(), maxLines = 1)
            Text(d.periodRange, style = TextStyle(color = MUTED, fontSize = 11.sp), maxLines = 1)
        }
        // Grid dibungkus satu Column (Glance membatasi maks. 10 anak per Row/Column).
        Column(modifier = GlanceModifier.fillMaxWidth().padding(top = 4.dp)) {
            Row(modifier = GlanceModifier.fillMaxWidth()) {
                WEEKDAYS.forEachIndexed { i, w ->
                    Text(
                        w,
                        style = TextStyle(color = if (i == 6) SUNDAY else MUTED, fontSize = 10.sp, textAlign = TextAlign.Center),
                        modifier = GlanceModifier.defaultWeight(),
                    )
                }
            }
            for (r in 0 until rows) {
                Row(modifier = GlanceModifier.fillMaxWidth().padding(top = 3.dp)) {
                    for (c in 0 until 7) {
                        val index = r * 7 + c - d.offset
                        val cell = d.cells.getOrNull(index)
                        Box(modifier = GlanceModifier.defaultWeight().padding(horizontal = 1.5.dp)) {
                            if (cell != null && index >= 0) DayCell(cell, cellHeight) else Spacer(GlanceModifier.height(cellHeight))
                        }
                    }
                }
            }
        }
        Spacer(GlanceModifier.defaultWeight())
        Text(
            "${d.splText}  •  Cuti ${d.annualLeft} hr" + (d.familyLeft?.let { " • Family $it hr" } ?: ""),
            style = TextStyle(color = MUTED, fontSize = 11.sp),
            maxLines = 1,
        )
    }
}

@Composable
private fun DayCell(cell: Cell, h: Dp) {
    val c = col(cell.argb)
    val bg = if (cell.isToday) fixed(c) else fixed(c.copy(alpha = 0.20f))
    val fg = if (cell.isToday) WHITE else TEXT
    Column(
        modifier = GlanceModifier.fillMaxWidth().height(h).background(bg).cornerRadius(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            if (cell.monthLabel != null) "${cell.day} ${cell.monthLabel}" else cell.day.toString(),
            style = TextStyle(
                color = fg,
                fontSize = if (cell.monthLabel != null || h < 30.dp) 10.sp else 13.sp,
                fontWeight = if (cell.isToday) FontWeight.Bold else FontWeight.Medium,
                textAlign = TextAlign.Center,
            ),
            maxLines = 1,
        )
        if (cell.code.isNotEmpty() && h >= 34.dp) {
            Text(
                cell.code,
                style = TextStyle(color = if (cell.isToday) WHITE else fixed(c), fontSize = 9.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun WideLayout(d: WidgetData, root: GlanceModifier) {
    Column(modifier = root) {
        Header(d, compact = true)
        Spacer(GlanceModifier.height(6.dp))
        Text(d.splText, style = TextStyle(color = fixed(col(DayStatus.SPL.argb)), fontSize = 12.sp), maxLines = 1)
        Text(
            "Sisa cuti: tahunan ${d.annualLeft} hr" + (d.familyLeft?.let { " • family $it hr" } ?: ""),
            style = TextStyle(color = MUTED, fontSize = 12.sp), maxLines = 1,
        )
        Text("Perbesar widget untuk melihat kalender", style = TextStyle(color = MUTED, fontSize = 10.sp), maxLines = 1)
    }
}

@Composable
private fun SmallLayout(d: WidgetData, root: GlanceModifier) {
    val sc = col(d.status.argb)
    Column(modifier = root, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(d.dayName, style = TextStyle(color = MUTED, fontSize = 12.sp), maxLines = 1)
        Text(d.dayNumber, style = TextStyle(color = TEXT, fontSize = 30.sp, fontWeight = FontWeight.Bold))
        Text(d.statusText.uppercase(), style = TextStyle(color = fixed(sc), fontSize = 12.sp, fontWeight = FontWeight.Bold), maxLines = 1)
    }
}
