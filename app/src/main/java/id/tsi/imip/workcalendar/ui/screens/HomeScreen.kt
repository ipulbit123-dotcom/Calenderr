package id.tsi.imip.workcalendar.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.tsi.imip.workcalendar.domain.AppTime
import id.tsi.imip.workcalendar.domain.DayStatus
import id.tsi.imip.workcalendar.domain.HolidayCategory
import id.tsi.imip.workcalendar.domain.HolidayStatus
import id.tsi.imip.workcalendar.domain.dayMonth
import id.tsi.imip.workcalendar.domain.fullDate
import id.tsi.imip.workcalendar.domain.label
import id.tsi.imip.workcalendar.domain.shortDate
import id.tsi.imip.workcalendar.ui.AppViewModel
import id.tsi.imip.workcalendar.ui.components.EmptyText
import id.tsi.imip.workcalendar.ui.components.InfoBanner
import id.tsi.imip.workcalendar.ui.components.ProfileAvatar
import id.tsi.imip.workcalendar.ui.components.ScreenScaffold
import id.tsi.imip.workcalendar.ui.components.SectionCard
import id.tsi.imip.workcalendar.ui.components.StatTile
import id.tsi.imip.workcalendar.ui.components.StatusChip
import id.tsi.imip.workcalendar.ui.theme.color
import java.time.YearMonth

@Composable
fun HomeScreen(
    vm: AppViewModel,
    onDayClick: (java.time.LocalDate) -> Unit,
    onSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenLeave: () -> Unit,
    onOpenPayroll: () -> Unit,
) {
    val engine by vm.engine.collectAsStateWithLifecycle()
    val settings = engine.settings
    val today = AppTime.today()
    val info = engine.dayInfo(today)
    val next = remember(engine, today) { engine.nextNotableDay(today) }
    val annual = engine.annualSummary(today)
    val family = engine.familySummary(today)
    val month = YearMonth.from(today)
    val stats = remember(engine, month) { engine.monthStats(month) }
    val holidays = remember(engine, today) { engine.upcomingHolidays(today, 5) }
    val leaves = engine.upcomingLeaves(today).take(3)
    val payroll = remember(engine, today) { engine.payrollSummary(today) }

    ScreenScaffold(
        title = "Beranda",
        actions = { IconButton(onClick = onSearch) { Icon(Icons.Outlined.Search, contentDescription = "Cari") } },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(
                    Modifier.fillMaxWidth().clickable(onClick = onOpenSettings),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ProfileAvatar(settings.employeeName, settings.profilePhotoVersion, 56.dp)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (settings.employeeName.isBlank()) "Halo!" else "Halo, ${settings.employeeName}",
                            style = MaterialTheme.typography.titleLarge,
                        )
                        if (settings.employeeId.isNotBlank()) {
                            Text("ID: ${settings.employeeId}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                        }
                        Text("${settings.company} • ${settings.location} • WITA", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if (settings.workStartDate == null) {
                item {
                    InfoBanner(
                        "Atur tanggal mulai bekerja agar siklus cuti family dapat dihitung.",
                        warning = true,
                        action = { TextButton(onClick = onOpenSettings) { Text("Atur") } },
                    )
                }
            }

            // A. Informasi hari ini
            item {
                SectionCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(56.dp).background(info.status.color.copy(alpha = 0.16f), RoundedCornerShape(16.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(today.dayOfMonth.toString(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Hari ini", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(today.fullDate(), style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(4.dp))
                            StatusChip(info.status, text = todayLabel(info.status))
                        }
                    }
                    Text(info.description(settings), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (next != null) {
                        Row(
                            Modifier.fillMaxWidth().clickable { onDayClick(next.date) }.padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Jadwal berikutnya: ", style = MaterialTheme.typography.bodySmall)
                            Text(
                                "${next.date.shortDate()} — ${next.status.label}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = next.status.color,
                            )
                        }
                    }
                }
            }

            // Periode gaji (tutup buku)
            item {
                PayrollCard(payroll, settings.payrollCutoffDay, showEntries = false, onDayClick = onDayClick,
                    action = { TextButton(onClick = onOpenPayroll) { Text("Rincian") } })
            }

            // B. Ringkasan cuti
            item {
                SectionCard(title = "Cuti Tahunan", action = { TextButton(onClick = onOpenLeave) { Text("Kelola") } }) {
                    LeaveNumbers(annual.quota, annual.used, annual.remaining, DayStatus.ANNUAL_LEAVE.color)
                    Text(
                        "Periode ${annual.periodStart.shortDate()} – ${annual.periodEnd.shortDate()} • pengambilan ${annual.periodsUsed}/${annual.maxPeriods}× (maks ${annual.maxDaysPerPeriod} hari)",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            item {
                SectionCard(title = "Cuti Family", action = { TextButton(onClick = onOpenLeave) { Text("Kelola") } }) {
                    LeaveNumbers(family.quota, family.used, family.remaining, DayStatus.FAMILY_LEAVE.color)
                    val nextText = when {
                        family.cycleStart == null -> "Atur tanggal mulai bekerja untuk menghitung siklus."
                        !family.available -> "Hak pertama: ${family.nextEntitlement?.fullDate()}"
                        else -> "Siklus ${family.windowStart?.shortDate()} – ${family.windowEnd?.shortDate()} • hak berikutnya ${family.nextEntitlement?.fullDate()}"
                    }
                    Text(nextText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (!family.policyConfirmed) {
                        InfoBanner("Kebijakan siklus cuti family belum dikonfirmasi — angka bersifat perkiraan.", warning = true)
                    }
                }
            }

            // C. Informasi kalender
            item {
                SectionCard(title = "Bulan ${month.label()}") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatTile("Kerja", stats.work.toString(), DayStatus.WORK.color, Modifier.weight(1f))
                        StatTile("OFF", stats.off.toString(), DayStatus.OFF.color, Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatTile("SPL", stats.spl.toString(), DayStatus.SPL.color, Modifier.weight(1f))
                        StatTile("Libur/Cuti", (stats.holidayOff + stats.leave).toString(), DayStatus.NATIONAL_HOLIDAY.color, Modifier.weight(1f))
                    }
                }
            }
            item {
                SectionCard(title = "Hari libur mendatang") {
                    if (holidays.isEmpty()) EmptyText("Belum ada data hari libur.")
                    holidays.forEach { h ->
                        val c = if (h.category == HolidayCategory.RELIGIOUS) DayStatus.RELIGIOUS_HOLIDAY.color else DayStatus.NATIONAL_HOLIDAY.color
                        Row(
                            Modifier.fillMaxWidth().clickable { onDayClick(h.date) }.padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.size(width = 4.dp, height = 32.dp).background(c, RoundedCornerShape(2.dp)))
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(h.name, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    h.date.fullDate() + if (h.status == HolidayStatus.ESTIMATE) " • perkiraan" else "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
            item {
                SectionCard(title = "Jadwal cuti mendatang") {
                    if (leaves.isEmpty()) EmptyText("Tidak ada cuti terjadwal.")
                    leaves.forEach { l ->
                        val c = if (l.type.name == "ANNUAL") DayStatus.ANNUAL_LEAVE.color else DayStatus.FAMILY_LEAVE.color
                        Row(
                            Modifier.fillMaxWidth().clickable { onDayClick(l.startDate) }.padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.size(width = 4.dp, height = 32.dp).background(c, RoundedCornerShape(2.dp)))
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text("${l.type.label} • ${l.days} hari", style = MaterialTheme.typography.bodyMedium)
                                Text("${l.startDate.dayMonth()} – ${l.endDate.shortDate()}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun todayLabel(s: DayStatus): String = when (s) {
    DayStatus.WORK -> "Kerja"
    DayStatus.OFF -> "OFF"
    DayStatus.SPL -> "SPL"
    DayStatus.ANNUAL_LEAVE, DayStatus.FAMILY_LEAVE -> "Cuti • ${s.label}"
    else -> "Libur Nasional • ${s.label}"
}

@Composable
fun LeaveNumbers(quota: Int, used: Int, remaining: Int, color: Color) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        NumberCell("Total jatah", "$quota hari")
        NumberCell("Sudah digunakan", "$used hari")
        NumberCell("Sisa", "$remaining hari", highlight = true)
    }
    LinearProgressIndicator(
        progress = { if (quota <= 0) 0f else (used.toFloat() / quota).coerceIn(0f, 1f) },
        modifier = Modifier.fillMaxWidth().height(8.dp),
        color = color,
        trackColor = color.copy(alpha = 0.15f),
    )
}

@Composable
private fun NumberCell(label: String, value: String, highlight: Boolean = false) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        )
    }
}
