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
import androidx.glance.ImageProvider
import id.tsi.imip.workcalendar.R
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
import androidx.glance.layout.fillMaxHeight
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
    val shiftTime: String,
    val infoLines: List<String>,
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
            shiftTime = if (info.shift.slot.isOff || info.leave != null) "" else info.shift.slot.timeText,
            infoLines = buildList {
                info.holidays.forEach { add(it.name) }
                info.schedules.forEach { add(it.title.ifBlank { it.type.label } + if (it.startTime.isNotBlank()) " ${it.startTime}" else "") }
                info.notes.take(1).forEach { add(it.text) }
                val next = engine.nextNotableDay(today, maxDays = 45)
                if (next != null) add("Berikutnya ${next.date.format(DateTimeFormatter.ofPattern("EEE d MMM", ID_LOCALE))}: ${next.status.label}")
            }.take(3),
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
        private val CALENDAR = DpSize(250.dp, 170.dp)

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

// ---------------------------------------------------------------- Tampilan (warna logo IMIP)

private val IMIP_GREEN = Color(0xFF168D47)
private val IMIP_ORANGE = Color(0xFFF9A427)
private val PANEL = DayNightColor(day = Color(0xFFFFFFFF), night = Color(0xFF111A2E))
private val TEXT = DayNightColor(day = Color(0xFF1F2937), night = Color(0xFFE2E8F0))
private val MUTED = DayNightColor(day = Color(0xFF9CA3AF), night = Color(0xFF64748B))
private val TITLE = DayNightColor(day = Color(0xFF168D47), night = Color(0xFF4ADE80))
private val OFF_NUM = DayNightColor(day = Color(0xFFD97706), night = Color(0xFFF9A427))
private val SUNDAY = DayNightColor(day = Color(0xFFDC2626), night = Color(0xFFF87171))
private val WHITE = ColorProvider(Color.White)
private val WHITE_SOFT = ColorProvider(Color(0xD9FFFFFF))
private val WHITE_MUTED = ColorProvider(Color(0xA6FFFFFF))

private fun fixed(c: Color) = ColorProvider(c)
private fun col(argb: Long) = Color(argb)
private val WEEKDAYS = listOf("SEN", "SEL", "RAB", "KAM", "JUM", "SAB", "MIN")

@Composable
private fun WidgetContent(d: WidgetData) {
    val size = LocalSize.current
    val open = actionStartActivity<MainActivity>()
    when {
        size.width >= 250.dp && size.height >= 160.dp -> SplitLayout(d, size.width, size.height, GlanceModifier.clickable(open))
        size.width >= 170.dp -> WideLayout(d, GlanceModifier.clickable(open))
        else -> SmallLayout(d, GlanceModifier.clickable(open))
    }
}

/** Panel kiri hijau (tanggal besar) + panel kanan putih (kalender periode), seperti referensi. */
@Composable
private fun SplitLayout(d: WidgetData, width: Dp, height: Dp, click: GlanceModifier) {
    val leftWidth = (width.value * 0.38f).coerceIn(110f, 170f).dp
    Row(modifier = click.fillMaxSize().background(PANEL).cornerRadius(20.dp)) {
        LeftPanel(d, GlanceModifier.width(leftWidth).fillMaxHeight())
        CalendarPanel(d, height, GlanceModifier.defaultWeight().fillMaxHeight())
    }
}

@Composable
private fun LeftPanel(d: WidgetData, modifier: GlanceModifier) {
    Column(modifier = modifier.background(ImageProvider(R.drawable.widget_left_bg)).padding(14.dp)) {
        Column {
            Text("IMIP KALENDER", style = TextStyle(color = WHITE_MUTED, fontSize = 9.sp, fontWeight = FontWeight.Bold), maxLines = 1)
            Text(d.dayNumber, style = TextStyle(color = WHITE, fontSize = 52.sp, fontWeight = FontWeight.Bold), maxLines = 1)
            Text(d.dayName.uppercase(), style = TextStyle(color = WHITE, fontSize = 14.sp, fontWeight = FontWeight.Medium), maxLines = 1)
            Spacer(GlanceModifier.height(6.dp))
            Box(modifier = GlanceModifier.width(32.dp).height(3.dp).background(ImageProvider(R.drawable.widget_accent))) {}
            Spacer(GlanceModifier.height(8.dp))
            Text(d.statusText, style = TextStyle(color = WHITE, fontSize = 13.sp, fontWeight = FontWeight.Bold), maxLines = 1)
            if (d.shiftTime.isNotEmpty()) Text(d.shiftTime, style = TextStyle(color = WHITE_SOFT, fontSize = 12.sp), maxLines = 1)
        }
        Spacer(GlanceModifier.defaultWeight())
        Column {
            if (d.infoLines.isNotEmpty()) {
                Text("Info", style = TextStyle(color = WHITE, fontSize = 11.sp, fontWeight = FontWeight.Bold), maxLines = 1)
                Text("• " + d.infoLines.first(), style = TextStyle(color = WHITE_SOFT, fontSize = 10.sp), maxLines = 2)
            }
            Spacer(GlanceModifier.height(4.dp))
            Text(d.splText, style = TextStyle(color = WHITE_SOFT, fontSize = 10.sp), maxLines = 1)
            Text(
                "Cuti ${d.annualLeft} hr" + (d.familyLeft?.let { " • Family $it" } ?: ""),
                style = TextStyle(color = WHITE_SOFT, fontSize = 10.sp),
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun CalendarPanel(d: WidgetData, height: Dp, modifier: GlanceModifier) {
    val rows = (d.offset + d.cells.size + 6) / 7
    // Sisa tinggi untuk baris tanggal: padding 24, judul 30, nama hari 18.
    val cellHeight = ((height.value - 24f - 30f - 18f) / rows - 2f).coerceIn(20f, 52f).dp
    Column(modifier = modifier.padding(horizontal = 10.dp, vertical = 12.dp)) {
        Row(modifier = GlanceModifier.fillMaxWidth().height(30.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(d.periodTitle, style = TextStyle(color = TITLE, fontSize = 13.sp, fontWeight = FontWeight.Bold), modifier = GlanceModifier.defaultWeight(), maxLines = 1)
            Text(d.periodRange, style = TextStyle(color = MUTED, fontSize = 10.sp), maxLines = 1)
        }
        Column(modifier = GlanceModifier.fillMaxWidth()) {
            Row(modifier = GlanceModifier.fillMaxWidth().height(18.dp)) {
                WEEKDAYS.forEachIndexed { i, w ->
                    Text(
                        w,
                        style = TextStyle(color = if (i == 6) SUNDAY else TEXT, fontSize = 9.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
                        modifier = GlanceModifier.defaultWeight(),
                    )
                }
            }
            for (r in 0 until rows) {
                Row(modifier = GlanceModifier.fillMaxWidth().padding(top = 2.dp)) {
                    for (c in 0 until 7) {
                        val index = r * 7 + c - d.offset
                        val cell = if (index >= 0) d.cells.getOrNull(index) else null
                        Box(modifier = GlanceModifier.defaultWeight().height(cellHeight), contentAlignment = Alignment.Center) {
                            if (cell != null) DayCell(cell, cellHeight)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(cell: Cell, h: Dp) {
    val statusColor = col(cell.argb)
    val numberColor = when {
        cell.isToday -> WHITE
        cell.code == "OFF" -> OFF_NUM
        cell.code == "LBR" -> SUNDAY
        else -> TEXT
    }
    val label = if (cell.monthLabel != null) "${cell.day} ${cell.monthLabel}" else cell.day.toString().padStart(2, '0')
    val circle = (h.value - 2f).coerceAtMost(30f).dp
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalAlignment = Alignment.CenterVertically) {
        if (cell.isToday) {
            Box(
                modifier = GlanceModifier.size(circle).background(fixed(IMIP_GREEN)).cornerRadius(circle / 2),
                contentAlignment = Alignment.Center,
            ) {
                Text(cell.day.toString(), style = TextStyle(color = WHITE, fontSize = 11.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center), maxLines = 1)
            }
        } else {
            Text(
                label,
                style = TextStyle(
                    color = numberColor,
                    fontSize = if (cell.monthLabel != null) 9.sp else 11.sp,
                    fontWeight = if (cell.code == "OFF" || cell.code == "LBR") FontWeight.Bold else FontWeight.Normal,
                    textAlign = TextAlign.Center,
                ),
                maxLines = 1,
            )
        }
        if (h >= 32.dp && cell.code.isNotEmpty() && !cell.isToday) {
            Text(
                cell.code,
                style = TextStyle(
                    color = if (cell.code == "OFF") OFF_NUM else fixed(if (cell.code.startsWith("P") || cell.code.startsWith("S") && cell.code != "SPL" || cell.code.startsWith("M")) IMIP_GREEN else statusColor),
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                ),
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun WideLayout(d: WidgetData, click: GlanceModifier) {
    Row(modifier = click.fillMaxSize().background(PANEL).cornerRadius(20.dp)) {
        Column(
            modifier = GlanceModifier.width(96.dp).fillMaxHeight().background(ImageProvider(R.drawable.widget_left_bg)).padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(d.dayNumber, style = TextStyle(color = WHITE, fontSize = 36.sp, fontWeight = FontWeight.Bold), maxLines = 1)
            Text(d.dayName.uppercase(), style = TextStyle(color = WHITE, fontSize = 11.sp, fontWeight = FontWeight.Medium), maxLines = 1)
            Spacer(GlanceModifier.height(4.dp))
            Box(modifier = GlanceModifier.width(24.dp).height(3.dp).background(ImageProvider(R.drawable.widget_accent))) {}
        }
        Column(modifier = GlanceModifier.defaultWeight().fillMaxHeight().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(d.statusText, style = TextStyle(color = TITLE, fontSize = 14.sp, fontWeight = FontWeight.Bold), maxLines = 1)
            if (d.shiftTime.isNotEmpty()) Text(d.shiftTime, style = TextStyle(color = TEXT, fontSize = 12.sp), maxLines = 1)
            Text(d.splText, style = TextStyle(color = TEXT, fontSize = 11.sp), maxLines = 1)
            Text("Cuti ${d.annualLeft} hr" + (d.familyLeft?.let { " • Family $it hr" } ?: ""), style = TextStyle(color = MUTED, fontSize = 11.sp), maxLines = 1)
        }
    }
}

@Composable
private fun SmallLayout(d: WidgetData, click: GlanceModifier) {
    Column(
        modifier = click.fillMaxSize().background(ImageProvider(R.drawable.widget_full_bg)).cornerRadius(20.dp).padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(d.dayName.uppercase(), style = TextStyle(color = WHITE_SOFT, fontSize = 11.sp, fontWeight = FontWeight.Medium), maxLines = 1)
        Text(d.dayNumber, style = TextStyle(color = WHITE, fontSize = 38.sp, fontWeight = FontWeight.Bold), maxLines = 1)
        Box(modifier = GlanceModifier.width(24.dp).height(3.dp).background(ImageProvider(R.drawable.widget_accent))) {}
        Spacer(GlanceModifier.height(4.dp))
        Text(d.statusText, style = TextStyle(color = WHITE, fontSize = 12.sp, fontWeight = FontWeight.Bold), maxLines = 1)
    }
}
