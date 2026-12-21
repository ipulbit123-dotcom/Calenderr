package id.tsi.imip.workcalendar.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import id.tsi.imip.workcalendar.data.DayNote
import id.tsi.imip.workcalendar.data.Holiday
import id.tsi.imip.workcalendar.data.LeaveRecord
import id.tsi.imip.workcalendar.data.ScheduleEntry
import id.tsi.imip.workcalendar.domain.HolidayCategory
import id.tsi.imip.workcalendar.domain.HolidaySource
import id.tsi.imip.workcalendar.domain.HolidayStatus
import id.tsi.imip.workcalendar.domain.LeaveType
import id.tsi.imip.workcalendar.domain.ScheduleType
import id.tsi.imip.workcalendar.domain.SplTime
import id.tsi.imip.workcalendar.domain.fullDate
import id.tsi.imip.workcalendar.ui.AppViewModel
import id.tsi.imip.workcalendar.ui.components.DateField
import id.tsi.imip.workcalendar.ui.components.InfoBanner
import java.time.LocalDate


/** Dialog catat/ubah cuti dengan validasi langsung. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LeaveDialog(
    vm: AppViewModel,
    initialType: LeaveType,
    initialStart: LocalDate,
    existing: LeaveRecord? = null,
    onDismiss: () -> Unit,
) {
    var type by remember { mutableStateOf(existing?.type ?: initialType) }
    var start by remember { mutableStateOf(existing?.startDate ?: initialStart) }
    var end by remember { mutableStateOf(existing?.endDate ?: initialStart) }
    var note by remember { mutableStateOf(existing?.note ?: "") }
    val validation = vm.validateLeave(type, start, end, existing?.id)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                when {
                    type == LeaveType.SICK && existing == null -> "Catat SKS (Surat Keterangan Sakit)"
                    type == LeaveType.SICK -> "Ubah SKS"
                    existing == null -> "Catat Cuti"
                    else -> "Ubah Cuti"
                },
            )
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    LeaveType.entries.forEachIndexed { i, t ->
                        SegmentedButton(
                            selected = type == t,
                            onClick = { type = t },
                            shape = SegmentedButtonDefaults.itemShape(i, LeaveType.entries.size),
                        ) {
                            Text(
                                when (t) {
                                    LeaveType.ANNUAL -> "Tahunan"
                                    LeaveType.FAMILY -> "Family"
                                    LeaveType.SICK -> "SKS"
                                },
                            )
                        }
                    }
                }
                DateField("Tanggal mulai", start, onPick = {
                    start = it
                    if (end.isBefore(it)) end = it
                })
                DateField("Tanggal selesai", end, onPick = { end = it })
                OutlinedTextField(
                    value = note, onValueChange = { note = it },
                    label = { Text(if (type == LeaveType.SICK) "Diagnosa / klinik / dokter (opsional)" else "Keterangan (opsional)") },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (type == LeaveType.SICK) {
                    InfoBanner("SKS dicatat terpisah dan tidak memotong jatah cuti tahunan maupun cuti family. Jumlah hari = tanggal di surat sakit.")
                }
                Text(
                    if (type == LeaveType.SICK) "Lama sakit: ${validation.days} hari" else "Dihitung: ${validation.days} hari cuti",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                validation.errors.forEach { InfoBanner(it, warning = true) }
                validation.warnings.forEach { InfoBanner(it) }
            }
        },
        confirmButton = {
            TextButton(
                enabled = validation.ok,
                onClick = { if (vm.saveLeave(type, start, end, note, existing)) onDismiss() },
            ) { Text("Simpan") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } },
    )
}

/** Dialog tambah/ubah SPL. Jam ditulis dengan titik, contoh 07.30 (":" juga diterima). */
@Composable
fun SplDialog(vm: AppViewModel, date: LocalDate, existing: ScheduleEntry? = null, onDismiss: () -> Unit) {
    var title by remember { mutableStateOf(existing?.title ?: "SPL") }
    var startTime by remember { mutableStateOf(existing?.startTime?.let { SplTime.normalize(it) } ?: "") }
    var endTime by remember { mutableStateOf(existing?.endTime?.let { SplTime.normalize(it) } ?: "") }
    var note by remember { mutableStateOf(existing?.note ?: "") }
    val startOk = startTime.isBlank() || SplTime.parse(startTime) != null
    val endOk = endTime.isBlank() || SplTime.parse(endTime) != null
    val duration = SplTime.durationMinutes(startTime, endTime)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Tambah SPL" else "Ubah SPL") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(date.fullDate(), style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(title, { title = it }, label = { Text("Judul / keterangan SPL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        startTime, { startTime = it.filter { c -> c.isDigit() || c == '.' || c == ',' || c == ':' }.take(5) },
                        label = { Text("Mulai") }, placeholder = { Text("07.30") }, singleLine = true,
                        isError = !startOk, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        endTime, { endTime = it.filter { c -> c.isDigit() || c == '.' || c == ',' || c == ':' }.take(5) },
                        label = { Text("Selesai") }, placeholder = { Text("16.00") }, singleLine = true,
                        isError = !endOk, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                    )
                }
                when {
                    !startOk || !endOk -> Text(
                        "Tulis jam dengan titik, contoh 07.30 atau 0730.",
                        color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall,
                    )
                    duration != null -> Text(
                        "Durasi SPL: ${SplTime.formatDuration(duration)}",
                        color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleSmall,
                    )
                    else -> Text(
                        "Isi jam mulai & selesai agar total jam SPL per periode gaji terhitung.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                OutlinedTextField(note, { note = it }, label = { Text("Catatan (opsional)") }, modifier = Modifier.fillMaxWidth())
                Text(
                    "SPL dicatat terpisah dan tidak dianggap sebagai hari OFF.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(enabled = startOk && endOk, onClick = {
                val entry = (existing ?: ScheduleEntry(date = date, type = ScheduleType.SPL)).copy(
                    title = title.trim(),
                    startTime = SplTime.normalize(startTime),
                    endTime = SplTime.normalize(endTime),
                    note = note.trim(),
                )
                vm.saveSchedule(entry)
                onDismiss()
            }) { Text("Simpan") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } },
    )
}

@Composable
fun NoteDialog(vm: AppViewModel, date: LocalDate, existing: DayNote? = null, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf(existing?.text ?: "") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Tambah Catatan" else "Ubah Catatan") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(date.fullDate(), style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(text, { text = it }, label = { Text("Catatan pribadi") }, minLines = 3, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(enabled = text.isNotBlank(), onClick = {
                vm.saveNote((existing ?: DayNote(date = date, text = "")).copy(text = text.trim()))
                onDismiss()
            }) { Text("Simpan") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HolidayDialog(vm: AppViewModel, initialDate: LocalDate, onDismiss: () -> Unit) {
    var date by remember { mutableStateOf(initialDate) }
    var name by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(HolidayCategory.COMPANY) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tambah Hari Libur") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                DateField("Tanggal", date, onPick = { date = it })
                OutlinedTextField(name, { name = it }, label = { Text("Nama hari libur") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    val options = listOf(HolidayCategory.COMPANY to "Perusahaan", HolidayCategory.NATIONAL to "Nasional", HolidayCategory.RELIGIOUS to "Hari raya")
                    options.forEachIndexed { i, (c, label) ->
                        SegmentedButton(
                            selected = category == c, onClick = { category = c },
                            shape = SegmentedButtonDefaults.itemShape(i, options.size),
                        ) { Text(label, style = MaterialTheme.typography.labelSmall) }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank(), onClick = {
                vm.saveHoliday(Holiday(date = date, name = name.trim(), category = category, status = HolidayStatus.OFFICIAL, source = HolidaySource.USER))
                onDismiss()
            }) { Text("Simpan") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } },
    )
}

@Composable
fun ConfirmDialog(title: String, text: String, confirmLabel: String = "Hapus", onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = { TextButton(onClick = { onConfirm(); onDismiss() }) { Text(confirmLabel, color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } },
    )
}
