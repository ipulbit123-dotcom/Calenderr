package id.tsi.imip.workcalendar.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.ui.res.painterResource
import id.tsi.imip.workcalendar.R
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.tsi.imip.workcalendar.domain.AppTime
import id.tsi.imip.workcalendar.domain.DayStatus
import id.tsi.imip.workcalendar.domain.HolidayCategory
import id.tsi.imip.workcalendar.domain.HolidayStatus
import id.tsi.imip.workcalendar.domain.ID_LOCALE
import id.tsi.imip.workcalendar.domain.LeaveType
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
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

private val DAY_NAME = DateTimeFormatter.ofPattern("EEEE", ID_LOCALE)
private val MONTH_YEAR = DateTimeFormatter.ofPattern("MMMM yyyy", ID_LOCALE)
private val MONTH_SHORT = DateTimeFormatter.ofPattern("MMM", ID_LOCALE)

@Composable
fun HomeScreen(
    vm: AppViewModel,
    onDayClick: (LocalDate) -> Unit,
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
    val payroll = remember(engine, today) { engine.payrollSummary(today) }
    val periodStats = remember(engine, payroll) { engine.statsBetween(payroll.start, payroll.end) }
    val holidays = remember(engine, today) { engine.upcomingHolidays(today, 4) }
    val leaves = engine.upcomingLeaves(today).take(3)

    ScreenScaffold(
        title = "Beranda",
        titleContent = {
            Image(
                painter = painterResource(R.drawable.imip_logo_header),
                contentDescription = "IMIP Kalender",
                modifier = Modifier.height(30.dp),
            )
        },
        actions = { IconButton(onClick = onSearch) { Icon(Icons.Outlined.Search, contentDescription = "Cari") } },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // ---------------------------------------------------------- Profil
            item {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .clickable(onClickLabel = "Buka profil", onClick = onOpenSettings)
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ProfileAvatar(settings.employeeName, settings.profilePhotoVersion, 52.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Halo,", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            settings.employeeName.trim().ifBlank { "Atur nama di Pengaturan" },
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 2, overflow = TextOverflow.Ellipsis,
                        )
                        val org = listOf(settings.department, settings.division).map { it.trim() }.filter { it.isNotEmpty() }
                        if (org.isNotEmpty()) {
                            Text(
                                org.joinToString(" • "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            listOfNotNull(settings.employeeId.trim().takeIf { it.isNotEmpty() }?.let { "ID $it" }, settings.company, settings.location)
                                .joinToString(" • "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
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

            // ---------------------------------------------------------- Hari ini
            item {
                val sc = info.status.color
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = sc.copy(alpha = 0.10f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(
                                Modifier.size(64.dp).background(sc, RoundedCornerShape(18.dp)),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                Text(today.dayOfMonth.toString(), style = MaterialTheme.typography.headlineSmall, color = Color.White)
                                Text(today.format(MONTH_SHORT).uppercase(), style = MaterialTheme.typography.labelSmall, color = Color.White)
                            }
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text("Hari ini • ${today.format(DAY_NAME)}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    todayLabel(info),
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = sc,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    if (info.status == DayStatus.WORK && !info.shift.slot.isOff) "${info.shift.slot.timeText} • ${info.shift.plan.pattern.label}"
                                    else today.format(MONTH_YEAR),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Text(info.description(settings), style = MaterialTheme.typography.bodyMedium)
                        if (next != null) {
                            HorizontalDivider(color = sc.copy(alpha = 0.25f))
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 44.dp)
                                    .clip(MaterialTheme.shapes.small)
                                    .clickable(onClickLabel = "Lihat jadwal berikutnya") { onDayClick(next.date) },
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text("Jadwal berikutnya", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(next.date.fullDate(), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                StatusChip(next.status)
                                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }

            // ---------------------------------------------------------- Periode gaji
            item {
                val total = ChronoUnit.DAYS.between(payroll.start, payroll.end).toInt() + 1
                val elapsed = (ChronoUnit.DAYS.between(payroll.start, today).toInt() + 1).coerceIn(0, total)
                SectionCard(
                    title = "Periode ${payroll.payMonth.label()}",
                    action = { TextButton(onClick = onOpenPayroll) { Text("Rincian") } },
                ) {
                    Text(
                        "${payroll.start.dayMonth()} – ${payroll.end.shortDate()} • hari ke-$elapsed dari $total",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    LinearProgressIndicator(
                        progress = { elapsed.toFloat() / total },
                        modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                    )
                    Spacer(Modifier.height(2.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatTile("Kerja", periodStats.work.toString(), DayStatus.WORK.color, Modifier.weight(1f))
                        StatTile("OFF", periodStats.off.toString(), DayStatus.OFF.color, Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatTile("SPL", periodStats.spl.toString(), DayStatus.SPL.color, Modifier.weight(1f))
                        StatTile("Libur/Cuti", (periodStats.holidayOff + periodStats.leave).toString(), DayStatus.NATIONAL_HOLIDAY.color, Modifier.weight(1f))
                    }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .background(DayStatus.SPL.color.copy(alpha = 0.08f), MaterialTheme.shapes.medium)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Total jam SPL", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Text(formatHours(payroll.totalMinutes), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = DayStatus.SPL.color)
                    }
                    if (payroll.entriesWithoutTime > 0) {
                        Text(
                            "${payroll.entriesWithoutTime} SPL belum diisi jamnya.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }

            // ---------------------------------------------------------- Sisa cuti
            item { SectionTitle("Sisa cuti") }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    LeaveBalanceCard(
                        title = "Tahunan",
                        remaining = annual.remaining,
                        quota = annual.quota,
                        caption = "Pengambilan ${annual.periodsUsed}/${annual.maxPeriods}×",
                        color = DayStatus.ANNUAL_LEAVE.color,
                        onClick = onOpenLeave,
                        modifier = Modifier.weight(1f),
                    )
                    LeaveBalanceCard(
                        title = "Family",
                        remaining = family.remaining,
                        quota = family.quota,
                        caption = when {
                            family.cycleStart == null -> "Atur tgl mulai kerja"
                            !family.available -> "Hak: ${family.nextEntitlement?.dayMonth()}"
                            else -> "Berikutnya ${family.nextEntitlement?.dayMonth()}"
                        } + if (!family.policyConfirmed) " • perkiraan" else "",
                        color = DayStatus.FAMILY_LEAVE.color,
                        onClick = onOpenLeave,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // ---------------------------------------------------------- Libur mendatang
            item { SectionTitle("Hari libur mendatang") }
            item {
                SectionCard {
                    if (holidays.isEmpty()) EmptyText("Belum ada data hari libur.")
                    holidays.forEachIndexed { i, h ->
                        if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        val c = if (h.category == HolidayCategory.RELIGIOUS) DayStatus.RELIGIOUS_HOLIDAY.color else DayStatus.NATIONAL_HOLIDAY.color
                        DateRow(
                            date = h.date,
                            color = c,
                            title = h.name,
                            subtitle = h.date.format(DAY_NAME) + daysAway(today, h.date) +
                                if (h.status == HolidayStatus.ESTIMATE) " • perkiraan" else "",
                            onClick = { onDayClick(h.date) },
                        )
                    }
                }
            }

            // ---------------------------------------------------------- Cuti mendatang
            if (leaves.isNotEmpty()) {
                item { SectionTitle("Cuti terjadwal") }
                item {
                    SectionCard {
                        leaves.forEachIndexed { i, l ->
                            if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            val c = if (l.type == LeaveType.ANNUAL) DayStatus.ANNUAL_LEAVE.color else DayStatus.FAMILY_LEAVE.color
                            DateRow(
                                date = l.startDate,
                                color = c,
                                title = "${l.type.label} • ${l.days} hari",
                                subtitle = "s.d. ${l.endDate.shortDate()}" + daysAway(today, l.startDate),
                                onClick = { onDayClick(l.startDate) },
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun daysAway(today: LocalDate, date: LocalDate): String {
    val n = ChronoUnit.DAYS.between(today, date)
    return when {
        n == 0L -> " • hari ini"
        n == 1L -> " • besok"
        n > 1L -> " • $n hari lagi"
        else -> ""
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(top = 4.dp).semantics { heading() },
    )
}

/** Baris dengan "kotak tanggal" berwarna di kiri. */
@Composable
private fun DateRow(date: LocalDate, color: Color, title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(MaterialTheme.shapes.small)
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            Modifier.size(48.dp).background(color.copy(alpha = 0.12f), MaterialTheme.shapes.small),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(date.dayOfMonth.toString(), style = MaterialTheme.typography.titleMedium, color = color, fontWeight = FontWeight.Bold)
            Text(date.format(MONTH_SHORT), style = MaterialTheme.typography.labelSmall, color = color)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LeaveBalanceCard(
    title: String,
    remaining: Int,
    quota: Int,
    caption: String,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        onClick = onClick,
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = CardDefaults.outlinedCardBorder(),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).background(color, CircleShape))
                Spacer(Modifier.width(6.dp))
                Text("Cuti $title", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(verticalAlignment = Alignment.Bottom) {
                Text(remaining.toString(), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(" / $quota hari", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 4.dp))
            }
            LinearProgressIndicator(
                progress = { if (quota <= 0) 0f else (remaining.toFloat() / quota).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                color = color,
                trackColor = color.copy(alpha = 0.15f),
            )
            Text(caption, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
        }
    }
}

private fun todayLabel(info: id.tsi.imip.workcalendar.domain.DayInfo): String = when (val s = info.status) {
    DayStatus.WORK -> if (info.shift.plan.pattern == id.tsi.imip.workcalendar.domain.ShiftPattern.REGULAR) "Masuk kerja" else info.shift.slot.label
    DayStatus.OFF -> "Hari OFF"
    DayStatus.SPL -> "SPL"
    else -> s.label
}

/** Angka jatah / terpakai / sisa + progress (dipakai di layar Cuti). */
@Composable
fun LeaveNumbers(quota: Int, used: Int, remaining: Int, color: Color) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        NumberCell("Total jatah", "$quota hari")
        NumberCell("Sudah digunakan", "$used hari")
        NumberCell("Sisa", "$remaining hari", highlight = true)
    }
    LinearProgressIndicator(
        progress = { if (quota <= 0) 0f else (used.toFloat() / quota).coerceIn(0f, 1f) },
        modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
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
