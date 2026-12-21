package id.tsi.imip.workcalendar.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import id.tsi.imip.workcalendar.domain.DayStatus
import id.tsi.imip.workcalendar.domain.MonthStats
import id.tsi.imip.workcalendar.domain.PayrollSummary
import id.tsi.imip.workcalendar.domain.SplTime
import id.tsi.imip.workcalendar.domain.label
import id.tsi.imip.workcalendar.domain.shortDate
import id.tsi.imip.workcalendar.ui.components.EmptyText
import id.tsi.imip.workcalendar.ui.components.SectionCard
import id.tsi.imip.workcalendar.ui.components.StatTile
import id.tsi.imip.workcalendar.ui.theme.color
import java.time.LocalDate

/** Kartu ringkasan SPL satu periode gaji (tutup buku). */
@Composable
fun PayrollCard(
    p: PayrollSummary,
    cutoffDay: Int,
    showEntries: Boolean,
    onDayClick: (LocalDate) -> Unit,
    stats: MonthStats? = null,
    action: @Composable (() -> Unit)? = null,
) {
    SectionCard(title = "Periode gaji ${p.payMonth.label()}", action = action) {
        Text(
            "${p.start.shortDate()} – ${p.end.shortDate()} • tutup buku tanggal $cutoffDay",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (stats != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatTile("Kerja", stats.work.toString(), DayStatus.WORK.color, Modifier.weight(1f))
                StatTile("OFF", stats.off.toString(), DayStatus.OFF.color, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatTile("SPL", stats.spl.toString(), DayStatus.SPL.color, Modifier.weight(1f))
                StatTile("Libur/Cuti", (stats.holidayOff + stats.leave).toString(), DayStatus.NATIONAL_HOLIDAY.color, Modifier.weight(1f))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatTile("Hari SPL", p.splDays.toString(), DayStatus.SPL.color, Modifier.weight(1f))
            StatTile("Total jam SPL", formatHours(p.totalMinutes), DayStatus.SPL.color, Modifier.weight(1f))
        }
        if (p.sickDays > 0) {
            Text(
                "Sakit (SKS) pada periode ini: ${p.sickDays} hari",
                style = MaterialTheme.typography.bodySmall,
                color = DayStatus.SICK_LEAVE.color,
                fontWeight = FontWeight.SemiBold,
            )
        }
        if (p.entriesWithoutTime > 0) {
            Text(
                "${p.entriesWithoutTime} SPL belum diisi jamnya sehingga tidak masuk total jam.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        if (showEntries) {
            if (p.splEntries.isEmpty()) EmptyText("Belum ada SPL pada periode ini.")
            p.splEntries.forEach { e ->
                val dur = SplTime.durationMinutes(e.startTime, e.endTime)
                Row(
                    Modifier.fillMaxWidth().clickable { onDayClick(e.date) }.padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(e.date.shortDate(), style = MaterialTheme.typography.bodyMedium)
                        val time = if (e.startTime.isNotBlank()) "${e.startTime} – ${e.endTime}" else "Jam belum diisi"
                        val title = e.title.takeIf { it.isNotBlank() && it != "SPL" }?.let { " • $it" } ?: ""
                        Text("$time$title", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(
                        dur?.let { SplTime.formatDuration(it) } ?: "–",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

/** Jam desimal ringkas: 510 menit -> "8,5 jam". */
fun formatHours(minutes: Int): String {
    val h = minutes / 60
    val m = minutes % 60
    return if (m == 0) "$h jam" else "$h j $m m"
}
