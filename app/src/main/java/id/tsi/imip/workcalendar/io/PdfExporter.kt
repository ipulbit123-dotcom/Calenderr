package id.tsi.imip.workcalendar.io

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import id.tsi.imip.workcalendar.domain.CalendarEngine
import id.tsi.imip.workcalendar.domain.DayStatus
import id.tsi.imip.workcalendar.domain.HolidayStatus
import id.tsi.imip.workcalendar.domain.fullDate
import id.tsi.imip.workcalendar.domain.label
import java.time.YearMonth

/** Ekspor jadwal satu bulan ke PDF (A4) memakai PdfDocument bawaan Android. */
object PdfExporter {
    private const val W = 595
    private const val H = 842
    private const val M = 36f

    fun exportMonth(context: Context, uri: Uri, engine: CalendarEngine, month: YearMonth) {
        val doc = PdfDocument()
        var pageNo = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(W, H, pageNo).create())
        var c: Canvas = page.canvas

        val title = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 18f; typeface = Typeface.DEFAULT_BOLD; color = Color.rgb(15, 23, 42) }
        val body = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 10f; color = Color.rgb(15, 23, 42) }
        val muted = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 9f; color = Color.rgb(71, 85, 105) }
        val bold = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 10f; typeface = Typeface.DEFAULT_BOLD; color = Color.rgb(15, 23, 42) }
        val stroke = Paint().apply { style = Paint.Style.STROKE; strokeWidth = 0.6f; color = Color.rgb(203, 213, 225) }
        val fill = Paint(Paint.ANTI_ALIAS_FLAG)

        val s = engine.settings
        c.drawText("IMIP Kalender", M, M + 14, title)
        c.drawText("${month.label()} • ${s.employeeName.ifBlank { "Karyawan" }}${if (s.employeeId.isNotBlank()) " (ID ${s.employeeId})" else ""}${listOf(s.department, s.division).filter { it.isNotBlank() }.joinToString(" / ").let { if (it.isBlank()) "" else " • $it" }} • ${s.company}, ${s.location} • WITA", M, M + 32, muted)

        // Grid kalender (Senin pertama)
        val top = M + 50
        val cw = (W - 2 * M) / 7f
        val ch = 62f
        val days = listOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min")
        days.forEachIndexed { i, d -> c.drawText(d, M + i * cw + 4, top + 10, bold) }
        val gridTop = top + 16
        val first = month.atDay(1)
        val offset = first.dayOfWeek.value - 1
        val rows = (offset + month.lengthOfMonth() + 6) / 7
        for (cell in 0 until rows * 7) {
            val r = cell / 7
            val col = cell % 7
            val rect = RectF(M + col * cw, gridTop + r * ch, M + (col + 1) * cw, gridTop + (r + 1) * ch)
            val dayNum = cell - offset + 1
            if (dayNum in 1..month.lengthOfMonth()) {
                val info = engine.dayInfo(month.atDay(dayNum))
                fill.color = withAlpha(info.status.argb, 45)
                c.drawRect(rect, fill)
                fill.color = info.status.argb.toInt()
                c.drawRect(rect.left, rect.top, rect.left + 3, rect.bottom, fill)
                c.drawText(dayNum.toString(), rect.left + 7, rect.top + 13, bold)
                drawWrapped(c, info.status.label, rect.left + 7, rect.top + 26, cw - 10, muted, 1)
                val extra = info.holidays.firstOrNull()?.name ?: info.schedules.firstOrNull()?.title ?: info.notes.firstOrNull()?.text
                if (extra != null) drawWrapped(c, extra, rect.left + 7, rect.top + 38, cw - 10, muted, 2)
            }
            c.drawRect(rect, stroke)
        }

        // Legenda
        var y = gridTop + rows * ch + 18
        var x = M
        DayStatus.entries.filter { it != DayStatus.CUTI_BERSAMA && it != DayStatus.COMPANY_HOLIDAY }.forEach { st ->
            fill.color = st.argb.toInt()
            c.drawRect(x, y - 8, x + 9, y + 1, fill)
            c.drawText(st.label, x + 13, y, muted)
            x += 14 + muted.measureText(st.label) + 12
        }

        // Ringkasan
        val stats = engine.monthStats(month)
        y += 22
        c.drawText("Ringkasan: Kerja ${stats.work} • OFF ${stats.off} • SPL ${stats.spl} • Libur ${stats.holidayOff} • Cuti ${stats.leave}", M, y, bold)

        // Daftar kegiatan
        y += 20
        c.drawText("Kegiatan & keterangan", M, y, bold)
        y += 14
        for (d in 1..month.lengthOfMonth()) {
            val info = engine.dayInfo(month.atDay(d))
            val lines = mutableListOf<String>()
            info.holidays.forEach { lines += it.name + if (it.status == HolidayStatus.ESTIMATE) " (perkiraan)" else "" }
            info.schedules.forEach { lines += "${it.type.label}${if (it.title.isNotBlank() && it.title != it.type.label) ": ${it.title}" else ""}${if (it.startTime.isNotBlank()) " ${it.startTime}-${it.endTime}" else ""}" }
            info.leave?.let { if (it.startDate == info.date) lines += "${it.type.label} ${it.days} hari (s.d. ${it.endDate.fullDate()})" }
            info.notes.forEach { lines += "Catatan: ${it.text}" }
            for (line in lines) {
                if (y > H - M) {
                    doc.finishPage(page)
                    pageNo++
                    page = doc.startPage(PdfDocument.PageInfo.Builder(W, H, pageNo).create())
                    c = page.canvas
                    y = M + 14
                }
                c.drawText(info.date.fullDate(), M, y, body)
                y = drawWrapped(c, line, M + 170, y, W - 2 * M - 170, body, 3) + 4
            }
        }
        doc.finishPage(page)
        context.contentResolver.openOutputStream(uri)?.use { doc.writeTo(it) }
        doc.close()
    }

    private fun withAlpha(argb: Long, alpha: Int): Int = (argb.toInt() and 0x00FFFFFF) or (alpha shl 24)

    /** Menulis teks terbungkus; mengembalikan posisi y baris terakhir. */
    private fun drawWrapped(c: Canvas, text: String, x: Float, y: Float, width: Float, p: Paint, maxLines: Int): Float {
        val words = text.split(" ")
        var line = ""
        var yy = y
        var count = 0
        for (w in words) {
            val candidate = if (line.isEmpty()) w else "$line $w"
            if (p.measureText(candidate) > width && line.isNotEmpty()) {
                c.drawText(line, x, yy, p)
                count++
                if (count >= maxLines) return yy
                yy += p.textSize + 2
                line = w
            } else {
                line = candidate
            }
        }
        if (line.isNotEmpty()) c.drawText(line, x, yy, p)
        return yy
    }
}
