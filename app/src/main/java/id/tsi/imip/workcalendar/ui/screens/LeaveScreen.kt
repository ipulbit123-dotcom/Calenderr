package id.tsi.imip.workcalendar.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.tsi.imip.workcalendar.data.LeaveRecord
import id.tsi.imip.workcalendar.domain.AppTime
import id.tsi.imip.workcalendar.domain.DayStatus
import id.tsi.imip.workcalendar.domain.LeaveCountRules
import id.tsi.imip.workcalendar.domain.LeaveType
import id.tsi.imip.workcalendar.domain.LeaveYearBasis
import id.tsi.imip.workcalendar.domain.fullDate
import id.tsi.imip.workcalendar.domain.shortDate
import id.tsi.imip.workcalendar.ui.AppViewModel
import id.tsi.imip.workcalendar.ui.components.EmptyText
import id.tsi.imip.workcalendar.ui.components.InfoBanner
import id.tsi.imip.workcalendar.ui.components.ScreenScaffold
import id.tsi.imip.workcalendar.ui.components.SectionCard
import id.tsi.imip.workcalendar.ui.theme.color

fun rulesText(r: LeaveCountRules): String {
    val ex = buildList {
        if (r.excludeOffDays) add("hari OFF")
        if (r.excludeHolidays) add("tanggal merah")
        if (r.excludeCutiBersama) add("cuti bersama")
    }
    return if (ex.isEmpty()) "Semua hari kalender dihitung sebagai cuti." else "Tidak dihitung: ${ex.joinToString(", ")}."
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LeaveScreen(vm: AppViewModel, onOpenSettings: () -> Unit, onDayClick: (java.time.LocalDate) -> Unit) {
    val engine by vm.engine.collectAsStateWithLifecycle()
    val today = AppTime.today()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var showDialog by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<LeaveRecord?>(null) }
    var deleting by remember { mutableStateOf<LeaveRecord?>(null) }
    val type = if (tab == 0) LeaveType.ANNUAL else LeaveType.FAMILY
    val s = engine.settings

    ScreenScaffold(
        title = "Cuti",
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { editing = null; showDialog = true },
                icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
                text = { Text("Catat cuti") },
            )
        },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    listOf("Cuti Tahunan", "Cuti Family").forEachIndexed { i, label ->
                        SegmentedButton(selected = tab == i, onClick = { tab = i }, shape = SegmentedButtonDefaults.itemShape(i, 2)) { Text(label) }
                    }
                }
            }
            if (type == LeaveType.ANNUAL) {
                val a = engine.annualSummary(today)
                item {
                    SectionCard(title = "Ringkasan cuti tahunan") {
                        LeaveNumbers(a.quota, a.used, a.remaining, DayStatus.ANNUAL_LEAVE.color)
                        Text("Periode: ${a.periodStart.fullDate()} – ${a.periodEnd.fullDate()}", style = MaterialTheme.typography.bodySmall)
                        Text(
                            "Pengambilan: ${a.periodsUsed} dari ${a.maxPeriods} periode • maks ${a.maxDaysPerPeriod} hari per periode",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
                item {
                    SectionCard(title = "Aturan perhitungan", action = { TextButton(onClick = onOpenSettings) { Text("Ubah") } }) {
                        Text(
                            "Jatah ${s.annual.quota} hari, diambil maksimal ${s.annual.maxPeriods} periode × ${s.annual.maxDaysPerPeriod} hari. " +
                                "Dasar periode: ${if (s.annual.yearBasis == LeaveYearBasis.CALENDAR) "tahun kalender" else "tahun masa kerja"}.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Text(rulesText(s.annual.rules), style = MaterialTheme.typography.bodySmall)
                        Text(
                            "Sesuaikan dengan kebijakan HRD perusahaan Anda.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                item { Text("Pengambilan periode ini", style = MaterialTheme.typography.titleSmall) }
                if (a.records.isEmpty()) item { EmptyText("Belum ada cuti tahunan yang dicatat pada periode ini.") }
                items(a.records, key = { it.id }) { r ->
                    LeaveItem(r, onOpen = { onDayClick(r.startDate) }, onEdit = { editing = r; showDialog = true }, onDelete = { deleting = r })
                }
            } else {
                val f = engine.familySummary(today)
                item {
                    SectionCard(title = "Ringkasan cuti family") {
                        LeaveNumbers(f.quota, f.used, f.remaining, DayStatus.FAMILY_LEAVE.color)
                        when {
                            f.cycleStart == null -> InfoBanner("Atur tanggal mulai bekerja untuk menghitung siklus cuti family.", warning = true,
                                action = { TextButton(onClick = onOpenSettings) { Text("Atur") } })
                            !f.available -> Text("Hak cuti family pertama diperoleh: ${f.nextEntitlement?.fullDate()}", style = MaterialTheme.typography.bodySmall)
                            else -> {
                                Text("Siklus aktif: ${f.windowStart?.fullDate()} – ${f.windowEnd?.fullDate()}", style = MaterialTheme.typography.bodySmall)
                                Text("Hak berikutnya: ${f.nextEntitlement?.fullDate()}", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
                if (!f.policyConfirmed) {
                    item {
                        InfoBanner(
                            "Belum dikonfirmasi: apakah jatah ${s.family.quota} hari benar-benar diperbarui setiap ${s.family.cycleMonths} bulan? " +
                                "Konfirmasikan ke HRD, lalu centang konfirmasi di Pengaturan. Sampai saat itu, angka di atas hanyalah perkiraan.",
                            warning = true,
                            action = { TextButton(onClick = onOpenSettings) { Text("Atur") } },
                        )
                    }
                }
                item {
                    SectionCard(title = "Jadwal hak cuti family", action = { TextButton(onClick = onOpenSettings) { Text("Ubah") } }) {
                        Text(
                            "Siklus setiap ${s.family.cycleMonths} bulan sejak ${engine.familyCycleStart()?.fullDate() ?: "-"}" +
                                if (s.family.firstAfterFullCycle) " (hak pertama setelah 1 siklus penuh)." else " (hak langsung sejak awal).",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Text(rulesText(s.family.rules), style = MaterialTheme.typography.bodySmall)
                        val upcoming = engine.upcomingFamilyEntitlements(today)
                        if (upcoming.isEmpty()) EmptyText("—")
                        upcoming.forEachIndexed { i, d ->
                            Text("${i + 1}. ${d.fullDate()}", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
                item { Text("Pengambilan siklus ini", style = MaterialTheme.typography.titleSmall) }
                if (f.records.isEmpty()) item { EmptyText("Belum ada cuti family pada siklus ini.") }
                items(f.records, key = { it.id }) { r ->
                    LeaveItem(r, onOpen = { onDayClick(r.startDate) }, onEdit = { editing = r; showDialog = true }, onDelete = { deleting = r })
                }
            }
        }
    }

    if (showDialog) {
        LeaveDialog(vm, type, editing?.startDate ?: today, editing) { showDialog = false; editing = null }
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
fun LeaveItem(r: LeaveRecord, onOpen: () -> Unit, onEdit: (() -> Unit)?, onDelete: () -> Unit) {
    val c = if (r.type == LeaveType.ANNUAL) DayStatus.ANNUAL_LEAVE.color else DayStatus.FAMILY_LEAVE.color
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("${r.type.label} • ${r.days} hari", style = MaterialTheme.typography.titleSmall, color = c)
                Text("${r.startDate.shortDate()} – ${r.endDate.shortDate()}", style = MaterialTheme.typography.bodyMedium)
                if (r.note.isNotBlank()) Text(r.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton(onClick = onOpen, contentPadding = PaddingValues(0.dp)) { Text("Lihat di kalender") }
            }
            if (onEdit != null) IconButton(onClick = onEdit) { Icon(Icons.Outlined.Edit, contentDescription = "Ubah") }
            IconButton(onClick = onDelete) { Icon(Icons.Outlined.Delete, contentDescription = "Hapus") }
        }
    }
}
