package id.tsi.imip.workcalendar.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.tsi.imip.workcalendar.data.Holiday
import id.tsi.imip.workcalendar.domain.AppTime
import id.tsi.imip.workcalendar.domain.DayStatus
import id.tsi.imip.workcalendar.domain.HolidayCategory
import id.tsi.imip.workcalendar.domain.HolidayEstimator
import id.tsi.imip.workcalendar.domain.HolidaySource
import id.tsi.imip.workcalendar.domain.HolidayStatus
import id.tsi.imip.workcalendar.domain.fullDate
import id.tsi.imip.workcalendar.ui.AppViewModel
import id.tsi.imip.workcalendar.ui.components.EmptyText
import id.tsi.imip.workcalendar.ui.components.InfoBanner
import id.tsi.imip.workcalendar.ui.components.ScreenScaffold
import id.tsi.imip.workcalendar.ui.components.SectionCard
import id.tsi.imip.workcalendar.ui.components.SmallBadge
import id.tsi.imip.workcalendar.ui.theme.color
import java.time.LocalDate

@Composable
fun HolidaysScreen(vm: AppViewModel, onBack: () -> Unit) {
    val engine by vm.engine.collectAsStateWithLifecycle()
    var year by rememberSaveable { mutableIntStateOf(AppTime.today().year) }
    var addDialog by remember { mutableStateOf(false) }
    var urlDialog by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Holiday?>(null) }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.importHolidays(uri)
    }

    val official = engine.yearHasOfficialData(year)
    val list: List<Holiday> = remember(engine, year) {
        val stored = engine.holidays.filter { it.date.year == year }
        val est = if (official) emptyList() else HolidayEstimator.fixedDateEstimates(year).filter { e -> stored.none { it.date == e.date && it.name == e.name } }
        (stored + est).sortedBy { it.date }
    }

    ScreenScaffold(
        title = "Hari Libur",
        onBack = onBack,
        actions = {
            IconButton(onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }) {
                Icon(Icons.Outlined.UploadFile, contentDescription = "Impor file data libur")
            }
            IconButton(onClick = { urlDialog = true }) { Icon(Icons.Outlined.CloudDownload, contentDescription = "Perbarui dari internet") }
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { addDialog = true },
                icon = { Icon(Icons.Outlined.Add, null) },
                text = { Text("Libur perusahaan") },
                modifier = Modifier.navigationBarsPadding(),
            )
        },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { year-- }) { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = "Tahun sebelumnya") }
                    Text("Tahun $year", style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                    IconButton(onClick = { year++ }) { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = "Tahun berikutnya") }
                }
            }
            item {
                if (official) {
                    InfoBanner("Data bawaan mengikuti SKB 3 Menteri tentang Hari Libur Nasional dan Cuti Bersama. Tanggal hari raya Islam dapat berubah sesuai penetapan Menteri Agama.")
                } else {
                    InfoBanner(
                        "Data resmi tahun $year belum tersedia. Yang tampil hanya PERKIRAAN untuk libur bertanggal tetap. " +
                            "Hari raya Islam, Imlek, Nyepi, Paskah, Waisak, dan cuti bersama tidak diperkirakan. Impor file data libur resmi bila sudah terbit.",
                        warning = true,
                    )
                }
            }
            if (list.isEmpty()) item { EmptyText("Tidak ada data hari libur untuk tahun ini.") }
            items(list, key = { "${it.id}-${it.date}-${it.name}" }) { h ->
                HolidayRow(h, onDelete = if (h.source == HolidaySource.USER) ({ deleting = h }) else null)
            }
            item {
                SectionCard(title = "Format file data libur (JSON)") {
                    Text(
                        "{\"version\":2,\"holidays\":[{\"date\":\"2028-01-01\",\"name\":\"Tahun Baru 2028 Masehi\",\"category\":\"NATIONAL\",\"status\":\"OFFICIAL\"}]}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Text(
                        "category: NATIONAL, RELIGIOUS, CUTI_BERSAMA, COMPANY. Impor akan mengganti data non-manual untuk tahun yang ada di file; libur yang Anda tambahkan sendiri tetap aman.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }

    if (addDialog) HolidayDialog(vm, LocalDate.of(year, AppTime.today().monthValue, 1)) { addDialog = false }
    if (urlDialog) {
        var url by remember { mutableStateOf(engine.settings.holidayUpdateUrl) }
        AlertDialog(
            onDismissRequest = { urlDialog = false },
            title = { Text("Perbarui dari internet") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Masukkan alamat (https) file JSON data libur dengan format yang sama seperti contoh di halaman ini.", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(url, { url = it.trim() }, label = { Text("URL file JSON") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                TextButton(enabled = url.startsWith("https://"), onClick = { vm.updateHolidaysFromUrl(url); urlDialog = false }) { Text("Unduh") }
            },
            dismissButton = { TextButton(onClick = { urlDialog = false }) { Text("Batal") } },
        )
    }
    deleting?.let { h ->
        ConfirmDialog("Hapus hari libur?", "${h.name} (${h.date.fullDate()}) akan dihapus.", onConfirm = { vm.deleteHoliday(h) }, onDismiss = { deleting = null })
    }
}

@Composable
private fun HolidayRow(h: Holiday, onDelete: (() -> Unit)?) {
    val c = when (h.category) {
        HolidayCategory.RELIGIOUS -> DayStatus.RELIGIOUS_HOLIDAY.color
        else -> DayStatus.NATIONAL_HOLIDAY.color
    }
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(h.name, style = MaterialTheme.typography.bodyMedium)
                Text(h.date.fullDate(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
                    SmallBadge(h.category.label, c)
                    SmallBadge(h.status.label, if (h.status == HolidayStatus.ESTIMATE) Color(0xFFB45309) else MaterialTheme.colorScheme.primary)
                    if (h.source == HolidaySource.USER) SmallBadge("Manual", MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (onDelete != null) IconButton(onClick = onDelete) { Icon(Icons.Outlined.Delete, contentDescription = "Hapus") }
        }
    }
}
