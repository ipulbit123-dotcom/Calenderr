package id.tsi.imip.workcalendar.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.tsi.imip.workcalendar.data.LeaveRecord
import id.tsi.imip.workcalendar.domain.AppTime
import id.tsi.imip.workcalendar.domain.DayStatus
import id.tsi.imip.workcalendar.domain.ID_LOCALE
import id.tsi.imip.workcalendar.domain.LeaveType
import id.tsi.imip.workcalendar.domain.MonthStats
import id.tsi.imip.workcalendar.domain.shortDate
import id.tsi.imip.workcalendar.domain.label
import id.tsi.imip.workcalendar.ui.AppViewModel
import id.tsi.imip.workcalendar.ui.components.EmptyText
import id.tsi.imip.workcalendar.ui.components.ScreenScaffold
import id.tsi.imip.workcalendar.ui.components.SectionCard
import id.tsi.imip.workcalendar.ui.components.StatTile
import id.tsi.imip.workcalendar.ui.theme.color
import java.time.YearMonth
import java.time.format.TextStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(vm: AppViewModel, onDayClick: (java.time.LocalDate) -> Unit) {
    val engine by vm.engine.collectAsStateWithLifecycle()
    val tab by vm.historyTab.collectAsStateWithLifecycle()
    var filter by rememberSaveable { mutableIntStateOf(0) } // 0 semua, 1 tahunan, 2 family
    var year by rememberSaveable { mutableIntStateOf(AppTime.today().year) }
    var deleting by remember { mutableStateOf<LeaveRecord?>(null) }
    var payOffset by rememberSaveable { mutableIntStateOf(0) }

    ScreenScaffold(title = "Riwayat & Statistik") { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    listOf("Cuti", "Periode Gaji", "Statistik").forEachIndexed { i, label ->
                        SegmentedButton(selected = tab == i, onClick = { vm.historyTab.value = i }, shape = SegmentedButtonDefaults.itemShape(i, 3)) { Text(label, maxLines = 1) }
                    }
                }
            }
            if (tab == 0) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Semua", "Tahunan", "Family", "SKS").forEachIndexed { i, label ->
                            FilterChip(selected = filter == i, onClick = { filter = i }, label = { Text(label) })
                        }
                    }
                }
                val list = engine.leaves
                    .filter {
                        filter == 0 || (filter == 1 && it.type == LeaveType.ANNUAL) ||
                            (filter == 2 && it.type == LeaveType.FAMILY) || (filter == 3 && it.type == LeaveType.SICK)
                    }
                    .sortedByDescending { it.startDate }
                if (list.isEmpty()) item { EmptyText("Belum ada riwayat cuti atau SKS.") }
                val byYear = list.groupBy { it.startDate.year }
                byYear.forEach { (y, recs) ->
                    item(key = "h$y") {
                        Text(
                            "$y • Tahunan ${recs.filter { it.type == LeaveType.ANNUAL }.sumOf { it.days }} hari • Family ${recs.filter { it.type == LeaveType.FAMILY }.sumOf { it.days }} hari • SKS ${recs.filter { it.type == LeaveType.SICK }.sumOf { it.days }} hari",
                            style = MaterialTheme.typography.titleSmall,
                        )
                    }
                    items(recs, key = { it.id }) { r ->
                        LeaveItem(r, onOpen = { onDayClick(r.startDate) }, onEdit = null, onDelete = { deleting = r })
                    }
                }
            } else if (tab == 1) {
                val current = engine.payrollSummary(AppTime.today()).payMonth
                val shown = current.plusMonths(payOffset.toLong())
                val p = engine.payrollSummary(engine.payrollPeriodFor(shown).second)
                item {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { payOffset-- }) { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = "Periode sebelumnya") }
                        Text(
                            if (payOffset == 0) "Periode berjalan" else shown.label(),
                            style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, modifier = Modifier.weight(1f),
                        )
                        IconButton(onClick = { payOffset++ }) { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = "Periode berikutnya") }
                    }
                }
                item { PayrollCard(p, engine.settings.payrollCutoffDay, showEntries = true, onDayClick = onDayClick, stats = engine.statsBetween(p.start, p.end)) }
                item {
                    Text(
                        "Durasi dihitung dari jam mulai–selesai tiap SPL (melewati tengah malam dihitung otomatis). Tanggal tutup buku bisa diubah di Pengaturan.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                item {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { year-- }) { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = "Tahun sebelumnya") }
                        Text("Tahun $year", style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                        IconButton(onClick = { year++ }) { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = "Tahun berikutnya") }
                    }
                }
                val months = (1..12).map { YearMonth.of(year, it) to engine.monthStats(YearMonth.of(year, it)) }
                val total = months.fold(MonthStats(0, 0, 0, 0, 0)) { acc, (_, m) ->
                    MonthStats(acc.work + m.work, acc.off + m.off, acc.spl + m.spl, acc.holidayOff + m.holidayOff, acc.leave + m.leave)
                }
                item {
                    SectionCard(title = "Total $year") {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatTile("Kerja", total.work.toString(), DayStatus.WORK.color, Modifier.weight(1f))
                            StatTile("OFF", total.off.toString(), DayStatus.OFF.color, Modifier.weight(1f))
                            StatTile("SPL", total.spl.toString(), DayStatus.SPL.color, Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatTile("Libur", total.holidayOff.toString(), DayStatus.NATIONAL_HOLIDAY.color, Modifier.weight(1f))
                            StatTile("Cuti", total.leave.toString(), DayStatus.ANNUAL_LEAVE.color, Modifier.weight(1f))
                        }
                    }
                }
                item {
                    SectionCard(title = "Per bulan") {
                        StatRow("Bulan", "Kerja", "OFF", "SPL", "Libur", "Cuti", header = true)
                        HorizontalDivider()
                        months.forEach { (ym, m) ->
                            StatRow(
                                ym.month.getDisplayName(TextStyle.SHORT, ID_LOCALE),
                                m.work.toString(), m.off.toString(), m.spl.toString(), m.holidayOff.toString(), m.leave.toString(),
                            )
                        }
                    }
                }
                item {
                    Text(
                        "Statistik dihitung dari hari OFF reguler, perubahan jadwal, SPL, cuti, dan pengaturan hari libur.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }

    deleting?.let { r ->
        ConfirmDialog(
            "Hapus catatan cuti?",
            "${r.type.label} ${r.startDate.shortDate()} – ${r.endDate.shortDate()} (${r.days} hari) akan dihapus.",
            onConfirm = { vm.deleteLeave(r) },
            onDismiss = { deleting = null },
        )
    }
}

@Composable
private fun StatRow(vararg cells: String, header: Boolean = false) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        cells.forEachIndexed { i, c ->
            Text(
                c,
                modifier = Modifier.weight(if (i == 0) 1.4f else 1f),
                textAlign = if (i == 0) TextAlign.Start else TextAlign.Center,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = if (header) FontWeight.SemiBold else FontWeight.Normal,
            )
        }
    }
}
