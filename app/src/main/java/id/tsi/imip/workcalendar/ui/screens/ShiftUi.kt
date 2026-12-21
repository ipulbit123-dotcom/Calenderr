package id.tsi.imip.workcalendar.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.tsi.imip.workcalendar.domain.AppTime
import id.tsi.imip.workcalendar.domain.ShiftCalculator
import id.tsi.imip.workcalendar.domain.ShiftPattern
import id.tsi.imip.workcalendar.domain.ShiftPlan
import id.tsi.imip.workcalendar.domain.dayShort
import id.tsi.imip.workcalendar.domain.fullDate
import id.tsi.imip.workcalendar.domain.shortDate
import id.tsi.imip.workcalendar.ui.AppViewModel
import id.tsi.imip.workcalendar.ui.components.DateField
import id.tsi.imip.workcalendar.ui.components.SectionCard
import java.time.DayOfWeek
import java.time.LocalDate

private val ALL_DAYS = listOf(
    DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY,
    DayOfWeek.FRIDAY, DayOfWeek.SATURDAY, DayOfWeek.SUNDAY,
)

/** Kartu ringkas jadwal shift + daftar riwayat jadwal (dipakai di Kalender & Pengaturan). */
@Composable
fun ShiftSection(vm: AppViewModel, showHistory: Boolean, onDayClick: ((LocalDate) -> Unit)? = null) {
    val engine by vm.engine.collectAsStateWithLifecycle()
    val today = AppTime.today()
    val current = engine.planFor(today)
    val plans = engine.settings.shiftPlans.sortedBy { it.startDate }
    var editing by remember { mutableStateOf<ShiftPlan?>(null) }
    var creating by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<ShiftPlan?>(null) }

    SectionCard(
        title = "Jadwal shift",
        action = { TextButton(onClick = { creating = true }) { Text(if (plans.isEmpty()) "Atur" else "Ganti shift") } },
    ) {
        val todayShift = engine.shiftFor(today)
        Text(current.describe(), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
        Text(
            "Hari ini: " + if (todayShift.slot.isOff) "OFF" else "${todayShift.slot.label} ${todayShift.slot.timeText}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (plans.isEmpty()) {
            Text(
                "Belum diatur — memakai Reguler 07.30–17.30 dengan OFF bawaan. Ketuk Atur untuk memilih jenis shift.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (showHistory && plans.isNotEmpty()) {
            HorizontalDivider()
            Text("Riwayat jadwal (berlaku mulai tanggal)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            plans.forEach { p ->
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(
                        Modifier.weight(1f).clickable(enabled = onDayClick != null) { onDayClick?.invoke(p.startDate) },
                    ) {
                        Text("Mulai ${p.startDate.shortDate()}", style = MaterialTheme.typography.bodyMedium)
                        Text(p.describe(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { editing = p }) { Icon(Icons.Outlined.Edit, contentDescription = "Ubah jadwal shift") }
                    IconButton(onClick = { deleting = p }) { Icon(Icons.Outlined.Delete, contentDescription = "Hapus jadwal shift") }
                }
            }
        }
    }

    if (creating || editing != null) {
        ShiftPlanDialog(vm, editing) { creating = false; editing = null }
    }
    deleting?.let { p ->
        ConfirmDialog(
            "Hapus jadwal shift?",
            "Jadwal \"${p.describe()}\" mulai ${p.startDate.fullDate()} akan dihapus. Tanggal setelahnya mengikuti jadwal sebelumnya.",
            onConfirm = { vm.deleteShiftPlan(p) },
            onDismiss = { deleting = null },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ShiftPlanDialog(vm: AppViewModel, existing: ShiftPlan?, onDismiss: () -> Unit) {
    var start by remember { mutableStateOf(existing?.startDate ?: AppTime.today()) }
    var pattern by remember { mutableStateOf(existing?.pattern ?: ShiftPattern.THREE_SHIFT) }
    var offDays by remember { mutableStateOf(existing?.offDays ?: setOf(DayOfWeek.TUESDAY)) }
    var refPos by remember { mutableIntStateOf(existing?.refPosition ?: 0) }
    var overshift by remember { mutableStateOf(existing?.overshiftDay ?: DayOfWeek.WEDNESDAY) }

    val plan = ShiftPlan(existing?.id ?: 0L, start, pattern, offDays, refPos.coerceIn(0, 2), overshift)
    val valid = pattern != ShiftPattern.REGULAR || offDays.size < 7

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Atur jadwal shift" else "Ubah jadwal shift") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("1. Jenis shift", style = MaterialTheme.typography.titleSmall)
                ShiftPattern.entries.forEach { p ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .selectable(selected = pattern == p, role = Role.RadioButton, onClick = { pattern = p; refPos = 0 })
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = pattern == p, onClick = null)
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(p.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text(p.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                Text("2. Berlaku mulai", style = MaterialTheme.typography.titleSmall)
                DateField("Tanggal mulai", start, onPick = { start = it })

                when (pattern) {
                    ShiftPattern.REGULAR -> {
                        Text("3. Hari OFF setiap minggu", style = MaterialTheme.typography.titleSmall)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            ALL_DAYS.forEach { d ->
                                FilterChip(
                                    selected = d in offDays,
                                    onClick = { offDays = if (d in offDays) offDays - d else offDays + d },
                                    label = { Text(dayShort(d)) },
                                )
                            }
                        }
                    }
                    ShiftPattern.THREE_SHIFT, ShiftPattern.TWO_SHIFT -> {
                        Text("3. Pada ${start.shortDate()} saya masuk:", style = MaterialTheme.typography.titleSmall)
                        val labels = ShiftCalculator.positionLabels(pattern)
                        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                            labels.forEachIndexed { i, l ->
                                SegmentedButton(selected = refPos == i, onClick = { refPos = i }, shape = SegmentedButtonDefaults.itemShape(i, labels.size)) {
                                    Text(l)
                                }
                            }
                        }
                        if (pattern == ShiftPattern.THREE_SHIFT) {
                            Text("Hari overshift", style = MaterialTheme.typography.titleSmall)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                ALL_DAYS.forEach { d ->
                                    FilterChip(selected = overshift == d, onClick = { overshift = d }, label = { Text(dayShort(d)) })
                                }
                            }
                            Text(
                                "Hari overshift: Pagi 08.00–20.00, Sore 20.00–08.00 (12 jam), Malam OFF. Besoknya Pagi→Sore, Sore→Malam, Malam→Pagi.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            Text(
                                "Urutan tiap regu: Pagi → Malam → OFF → Pagi … (contoh regu 1 pagi, regu 2 malam, regu 3 OFF).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                Text("Pratinjau 10 hari", style = MaterialTheme.typography.titleSmall)
                Column(
                    Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.shapes.medium)
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    (0L until 10L).forEach { i ->
                        val d = start.plusDays(i)
                        val info = ShiftCalculator.slotFor(plan, d)
                        Row {
                            Text("${dayShort(d.dayOfWeek)} ${d.dayOfMonth}/${d.monthValue}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(72.dp))
                            Text(
                                if (info.slot.isOff) "OFF" else "${info.slot.label} ${info.slot.timeText}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = if (info.slot.isOff) FontWeight.Bold else FontWeight.Normal,
                                color = if (info.slot.isOff) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
                Text(
                    "Jadwal ini berlaku mulai tanggal di atas sampai Anda mengatur jadwal shift berikutnya. Hari OFF di kalender, statistik periode, dan perhitungan cuti otomatis menyesuaikan.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(enabled = valid, onClick = { vm.saveShiftPlan(plan); onDismiss() }) { Text("Simpan") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } },
    )
}
