package id.tsi.imip.workcalendar.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.tsi.imip.workcalendar.domain.AppSettings
import id.tsi.imip.workcalendar.domain.AppTime
import id.tsi.imip.workcalendar.domain.DayInfo
import id.tsi.imip.workcalendar.domain.DayStatus
import id.tsi.imip.workcalendar.domain.dayMonth
import id.tsi.imip.workcalendar.domain.fullDate
import id.tsi.imip.workcalendar.domain.label
import id.tsi.imip.workcalendar.domain.shortDate
import id.tsi.imip.workcalendar.ui.AppViewModel
import id.tsi.imip.workcalendar.ui.components.InfoBanner
import id.tsi.imip.workcalendar.ui.components.MonthGrid
import id.tsi.imip.workcalendar.ui.components.RangeGrid
import id.tsi.imip.workcalendar.ui.components.ScreenScaffold
import id.tsi.imip.workcalendar.ui.components.SectionCard
import id.tsi.imip.workcalendar.ui.components.StatusChip
import id.tsi.imip.workcalendar.ui.components.StatusLegend
import id.tsi.imip.workcalendar.ui.theme.color
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarScreen(vm: AppViewModel, onDayClick: (LocalDate) -> Unit, onSearch: () -> Unit) {
    val engine by vm.engine.collectAsStateWithLifecycle()
    val month by vm.visibleMonth.collectAsStateWithLifecycle()
    val selected by vm.selectedDate.collectAsStateWithLifecycle()
    val payMonthState by vm.visiblePayMonth.collectAsStateWithLifecycle()
    var mode by rememberSaveable { mutableIntStateOf(0) } // 0 bulan, 1 minggu, 2 hari
    val today = AppTime.today()

    val pdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) vm.exportPdf(uri, month)
    }

    ScreenScaffold(
        title = "Kalender",
        actions = {
            IconButton(onClick = { vm.goToToday() }) { Icon(Icons.Outlined.Today, contentDescription = "Kembali ke hari ini") }
            IconButton(onClick = onSearch) { Icon(Icons.Outlined.Search, contentDescription = "Cari") }
            IconButton(onClick = { pdfLauncher.launch("Jadwal-${month}.pdf") }) {
                Icon(Icons.Outlined.PictureAsPdf, contentDescription = "Ekspor PDF")
            }
        },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    listOf("Periode", "Bulan", "Minggu", "Hari").forEachIndexed { i, label ->
                        SegmentedButton(
                            selected = mode == i,
                            onClick = { mode = i },
                            shape = SegmentedButtonDefaults.itemShape(i, 4),
                            icon = {},
                        ) { Text(label, maxLines = 1, style = MaterialTheme.typography.labelMedium) }
                    }
                }
            }
            item { ShiftSection(vm, showHistory = false) }
            when (mode) {
                0 -> {
                    val payMonth = payMonthState ?: YearMonth.from(engine.payrollPeriod(today).second)
                    val (ps, pe) = engine.payrollPeriodFor(payMonth)
                    item {
                        PeriodHeader(
                            "Periode ${payMonth.label()}",
                            onPrev = { vm.shiftPayMonth(payMonth, -1) },
                            onNext = { vm.shiftPayMonth(payMonth, 1) },
                            subtitle = "${ps.dayMonth()} – ${pe.shortDate()} • tutup buku tgl ${engine.settings.payrollCutoffDay}",
                        )
                    }
                    if (!engine.yearHasOfficialData(ps.year) || !engine.yearHasOfficialData(pe.year)) {
                        item {
                            InfoBanner(
                                "Sebagian data libur resmi periode ini belum tersedia; hanya libur bertanggal tetap yang ditampilkan sebagai PERKIRAAN.",
                                warning = true,
                            )
                        }
                    }
                    item {
                        RangeGrid(
                            start = ps, end = pe, engine = engine, today = today, selected = selected,
                            onDayClick = { vm.selectedDate.value = it; onDayClick(it) },
                            onSwipe = { vm.shiftPayMonth(payMonth, it) },
                        )
                    }
                    item { StatusLegend() }
                    item {
                        PayrollCard(
                            engine.payrollSummary(pe), engine.settings.payrollCutoffDay, showEntries = false,
                            onDayClick = onDayClick, stats = engine.statsBetween(ps, pe),
                        )
                    }
                    item { RangeEvents(ps, pe, engine::dayInfo, onDayClick, "Keterangan periode ini") }
                }
                1 -> {
                    item {
                        PeriodHeader(month.label(), onPrev = { vm.shiftMonth(-1) }, onNext = { vm.shiftMonth(1) })
                    }
                    if (!engine.yearHasOfficialData(month.year)) {
                        item {
                            InfoBanner(
                                "Data libur resmi tahun ${month.year} belum tersedia. Hanya libur bertanggal tetap yang ditampilkan sebagai PERKIRAAN. Perbarui data di Pengaturan › Kelola hari libur.",
                                warning = true,
                            )
                        }
                    }
                    item {
                        MonthGrid(
                            month = month, engine = engine, today = today, selected = selected,
                            onDayClick = { vm.select(it); onDayClick(it) },
                            onSwipe = { vm.shiftMonth(it) },
                        )
                    }
                    item { StatusLegend() }
                    item { RangeEvents(month.atDay(1), month.atEndOfMonth(), engine::dayInfo, onDayClick, "Keterangan bulan ini") }
                }
                2 -> {
                    val weekStart = selected.with(DayOfWeek.MONDAY)
                    item {
                        PeriodHeader(
                            "${weekStart.dayMonth()} – ${weekStart.plusDays(6).shortDate()}",
                            onPrev = { vm.select(selected.minusWeeks(1)) },
                            onNext = { vm.select(selected.plusWeeks(1)) },
                        )
                    }
                    items7(weekStart).forEach { d ->
                        item(key = d.toString()) {
                            WeekRow(engine.dayInfo(d), engine.settings, d == today) { vm.select(d); onDayClick(d) }
                        }
                    }
                    item { StatusLegend() }
                }
                else -> {
                    item {
                        PeriodHeader(
                            selected.fullDate(),
                            onPrev = { vm.select(selected.minusDays(1)) },
                            onNext = { vm.select(selected.plusDays(1)) },
                        )
                    }
                    item {
                        SectionCard {
                            DayDetailContent(vm, selected)
                        }
                    }
                }
            }
        }
    }
}

private fun items7(start: LocalDate): List<LocalDate> = (0L..6L).map { start.plusDays(it) }

@Composable
private fun PeriodHeader(title: String, onPrev: () -> Unit, onNext: () -> Unit, subtitle: String? = null) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onPrev) { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = "Sebelumnya") }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        }
        IconButton(onClick = onNext) { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = "Berikutnya") }
    }
}

@Composable
private fun WeekRow(info: DayInfo, settings: AppSettings, isToday: Boolean, onClick: () -> Unit) {
    SectionCard(modifier = Modifier.clickable(onClick = onClick)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(44.dp).background(info.status.color.copy(alpha = 0.16f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Text(info.date.dayOfMonth.toString(), style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    info.date.fullDate() + if (isToday) " • Hari ini" else "",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(4.dp))
                StatusChip(info.status)
                Text(info.description(settings), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun RangeEvents(start: LocalDate, end: LocalDate, dayInfo: (LocalDate) -> DayInfo, onDayClick: (LocalDate) -> Unit, title: String) {
    val rows = generateSequence(start) { it.plusDays(1) }.takeWhile { !it.isAfter(end) }.map { dayInfo(it) }.toList()
        .filter { it.holidays.isNotEmpty() || it.schedules.isNotEmpty() || it.notes.isNotEmpty() || it.leave?.startDate == it.date || it.isFamilyEntitlementDate }
    SectionCard(title = title) {
        if (rows.isEmpty()) {
            Text("Tidak ada libur, SPL, cuti, atau catatan.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        rows.forEach { info ->
            val texts = buildList {
                info.holidays.forEach { add(it.name) }
                info.schedules.forEach { add(if (it.type.label == it.title || it.title.isBlank()) it.type.label else "${it.type.label}: ${it.title}") }
                info.leave?.let { if (it.startDate == info.date) add("${it.type.label} ${it.days} hari") }
                if (info.isFamilyEntitlementDate) add("Hak cuti family baru")
                info.notes.forEach { add("Catatan: ${it.text}") }
            }
            Row(
                Modifier.fillMaxWidth().clickable { onDayClick(info.date) }.padding(vertical = 6.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Box(Modifier.padding(top = 4.dp).size(10.dp).background(info.status.color, RoundedCornerShape(3.dp)))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(info.date.shortDate(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(texts.joinToString(" • "), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

