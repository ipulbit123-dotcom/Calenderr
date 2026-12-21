package id.tsi.imip.workcalendar.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BeachAccess
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.NoteAdd
import androidx.compose.material.icons.outlined.LocalHospital
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Work
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.tsi.imip.workcalendar.data.DayNote
import id.tsi.imip.workcalendar.data.ScheduleEntry
import id.tsi.imip.workcalendar.domain.DayInfo
import id.tsi.imip.workcalendar.domain.DayStatus
import id.tsi.imip.workcalendar.domain.HolidayStatus
import id.tsi.imip.workcalendar.domain.LeaveType
import id.tsi.imip.workcalendar.domain.ScheduleType
import id.tsi.imip.workcalendar.domain.fullDate
import id.tsi.imip.workcalendar.domain.shortDate
import id.tsi.imip.workcalendar.ui.AppViewModel
import id.tsi.imip.workcalendar.ui.components.SmallBadge
import id.tsi.imip.workcalendar.ui.components.StatusChip
import id.tsi.imip.workcalendar.ui.theme.color
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DaySheet(vm: AppViewModel, date: LocalDate, onDismiss: () -> Unit) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = state) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 16.dp),
        ) {
            DayDetailContent(vm, date)
        }
    }
}

/** Isi detail satu tanggal + aksi (dipakai di bottom sheet dan tampilan harian). */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun DayDetailContent(vm: AppViewModel, date: LocalDate) {
    val engine by vm.engine.collectAsStateWithLifecycle()
    val info: DayInfo = engine.dayInfo(date)
    val settings = engine.settings

    var splDialog by remember { mutableStateOf<ScheduleEntry?>(null) }
    var newSpl by remember { mutableStateOf(false) }
    var noteDialog by remember { mutableStateOf<DayNote?>(null) }
    var newNote by remember { mutableStateOf(false) }
    var leaveDialog by remember { mutableStateOf(false) }
    var leaveType by remember { mutableStateOf(LeaveType.ANNUAL) }
    var confirmDeleteLeave by remember { mutableStateOf(false) }

    Text(date.fullDate(), style = MaterialTheme.typography.titleLarge)
    Spacer(Modifier.height(8.dp))
    StatusChip(info.status)
    Spacer(Modifier.height(8.dp))
    Text(info.description(settings), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)

    if (info.holidays.isNotEmpty()) {
        Section("Hari libur")
        info.holidays.forEach { h ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 2.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(h.name, style = MaterialTheme.typography.bodyMedium)
                    Text(h.category.label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                SmallBadge(
                    h.status.label,
                    if (h.status == HolidayStatus.ESTIMATE) Color(0xFFB45309) else MaterialTheme.colorScheme.primary,
                )
            }
        }
    }

    info.leave?.let { l ->
        Section(if (l.type == LeaveType.SICK) "Surat Keterangan Sakit" else "Cuti")
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("${l.type.label} • ${l.days} hari", style = MaterialTheme.typography.bodyMedium, color = l.type.color)
                Text("${l.startDate.shortDate()} – ${l.endDate.shortDate()}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (l.note.isNotBlank()) Text(l.note, style = MaterialTheme.typography.bodySmall)
            }
            IconButton(onClick = { leaveDialog = true }) { Icon(Icons.Outlined.Edit, contentDescription = "Ubah cuti") }
            IconButton(onClick = { confirmDeleteLeave = true }) { Icon(Icons.Outlined.Delete, contentDescription = "Hapus cuti") }
        }
    }

    if (info.schedules.isNotEmpty()) {
        Section("Jadwal")
        info.schedules.forEach { s ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    val time = if (s.startTime.isNotBlank()) " • ${s.startTime}${if (s.endTime.isNotBlank()) "–${s.endTime}" else ""}" else ""
                    Text("${s.type.label}$time", style = MaterialTheme.typography.bodyMedium)
                    val detail = listOf(s.title.takeIf { it != s.type.label }, s.note).filter { !it.isNullOrBlank() }.joinToString(" • ")
                    if (detail.isNotBlank()) Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (s.type == ScheduleType.SPL) {
                    IconButton(onClick = { splDialog = s }) { Icon(Icons.Outlined.Edit, contentDescription = "Ubah SPL") }
                }
                IconButton(onClick = { vm.deleteSchedule(s) }) { Icon(Icons.Outlined.Delete, contentDescription = "Hapus jadwal") }
            }
        }
    }

    if (info.notes.isNotEmpty()) {
        Section("Catatan pribadi")
        info.notes.forEach { n ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(n.text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                IconButton(onClick = { noteDialog = n }) { Icon(Icons.Outlined.Edit, contentDescription = "Ubah catatan") }
                IconButton(onClick = { vm.deleteNote(n) }) { Icon(Icons.Outlined.Delete, contentDescription = "Hapus catatan") }
            }
        }
    }

    Section("Aksi")
    val hasOverride = info.schedules.any { it.type == ScheduleType.OFF_CHANGE || it.type == ScheduleType.WORK_EXTRA }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        AssistChip(onClick = { newSpl = true }, label = { Text("Tambah SPL") }, leadingIcon = { Icon(Icons.Outlined.Schedule, null) })
        if (info.status != DayStatus.OFF) {
            AssistChip(onClick = { vm.setOverride(date, ScheduleType.OFF_CHANGE) }, label = { Text("Jadikan OFF") }, leadingIcon = { Icon(Icons.Outlined.EventBusy, null) })
        }
        if (!info.isWorkingDay && info.leave == null) {
            AssistChip(onClick = { vm.setOverride(date, ScheduleType.WORK_EXTRA) }, label = { Text("Jadikan hari kerja") }, leadingIcon = { Icon(Icons.Outlined.Work, null) })
        }
        if (hasOverride) {
            AssistChip(onClick = { vm.setOverride(date, null) }, label = { Text("Kembalikan reguler") }, leadingIcon = { Icon(Icons.Outlined.Restore, null) })
        }
        AssistChip(onClick = { newNote = true }, label = { Text("Tambah catatan") }, leadingIcon = { Icon(Icons.Outlined.NoteAdd, null) })
        if (info.leave == null) {
            AssistChip(onClick = { leaveType = LeaveType.ANNUAL; leaveDialog = true }, label = { Text("Catat cuti") }, leadingIcon = { Icon(Icons.Outlined.BeachAccess, null) })
            AssistChip(onClick = { leaveType = LeaveType.SICK; leaveDialog = true }, label = { Text("Tambah SKS") }, leadingIcon = { Icon(Icons.Outlined.LocalHospital, null) })
        }
    }

    if (newSpl || splDialog != null) {
        SplDialog(vm, date, splDialog) { newSpl = false; splDialog = null }
    }
    if (newNote || noteDialog != null) {
        NoteDialog(vm, date, noteDialog) { newNote = false; noteDialog = null }
    }
    if (leaveDialog) {
        LeaveDialog(vm, info.leave?.type ?: leaveType, date, info.leave) { leaveDialog = false }
    }
    if (confirmDeleteLeave && info.leave != null) {
        val l = info.leave
        ConfirmDialog(
            if (l.type == LeaveType.SICK) "Hapus catatan SKS?" else "Hapus catatan cuti?",
            "${l.type.label} ${l.startDate.shortDate()} – ${l.endDate.shortDate()} (${l.days} hari) akan dihapus dan sisa cuti dihitung ulang.",
            onConfirm = { vm.deleteLeave(l) },
            onDismiss = { confirmDeleteLeave = false },
        )
    }
}

@Composable
private fun Section(title: String) {
    Spacer(Modifier.height(14.dp))
    HorizontalDivider()
    Spacer(Modifier.height(10.dp))
    Text(title, style = MaterialTheme.typography.titleSmall)
    Spacer(Modifier.height(4.dp))
}
