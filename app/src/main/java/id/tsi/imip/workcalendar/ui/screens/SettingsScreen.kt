package id.tsi.imip.workcalendar.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.activity.result.PickVisualMediaRequest
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.input.KeyboardCapitalization
import id.tsi.imip.workcalendar.ui.components.DebouncedTextField
import id.tsi.imip.workcalendar.ui.components.ProfileAvatar
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Celebration
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.tsi.imip.workcalendar.domain.AppTime
import id.tsi.imip.workcalendar.domain.LeaveCountRules
import id.tsi.imip.workcalendar.domain.LeaveYearBasis
import id.tsi.imip.workcalendar.domain.ThemeMode
import id.tsi.imip.workcalendar.domain.fullDate
import id.tsi.imip.workcalendar.ui.AppViewModel
import id.tsi.imip.workcalendar.ui.components.DateField
import id.tsi.imip.workcalendar.ui.components.InfoBanner
import id.tsi.imip.workcalendar.ui.components.ScreenScaffold
import id.tsi.imip.workcalendar.ui.components.SectionCard
import id.tsi.imip.workcalendar.ui.components.StepperRow
import id.tsi.imip.workcalendar.ui.components.SwitchRow
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

private val DAY_LABELS = listOf(
    DayOfWeek.MONDAY to "Sen", DayOfWeek.TUESDAY to "Sel", DayOfWeek.WEDNESDAY to "Rab", DayOfWeek.THURSDAY to "Kam",
    DayOfWeek.FRIDAY to "Jum", DayOfWeek.SATURDAY to "Sab", DayOfWeek.SUNDAY to "Min",
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(vm: AppViewModel, onOpenHolidays: () -> Unit) {
    val s by vm.settings.collectAsStateWithLifecycle()
    var confirmRestore by remember { mutableStateOf<android.net.Uri?>(null) }

    val backupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) vm.backup(uri)
    }
    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) confirmRestore = uri
    }
    val pdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) vm.exportPdf(uri, YearMonth.now(AppTime.zone))
    }

    val photoLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.setProfilePhoto(uri)
    }

    ScreenScaffold(title = "Pengaturan") { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // ---------------- Profil
            item {
                SectionCard(title = "Profil karyawan") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ProfileAvatar(s.employeeName, s.profilePhotoVersion, 72.dp)
                        Column(Modifier.padding(start = 16.dp)) {
                            TextButton(onClick = {
                                photoLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }) { Text(if (s.profilePhotoVersion == 0L) "Unggah foto" else "Ganti foto") }
                            if (s.profilePhotoVersion != 0L) {
                                TextButton(onClick = { vm.removeProfilePhoto() }) {
                                    Text("Hapus foto", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                    DebouncedTextField("Nama karyawan", s.employeeName, { v -> vm.updateSettings { it.copy(employeeName = v) } })
                    DebouncedTextField(
                        "Nomor ID karyawan", s.employeeId, { v -> vm.updateSettings { it.copy(employeeId = v) } },
                        capitalization = KeyboardCapitalization.Characters,
                    )
                    DebouncedTextField("Departemen", s.department, { v -> vm.updateSettings { it.copy(department = v) } })
                    DebouncedTextField("Divisi", s.division, { v -> vm.updateSettings { it.copy(division = v) } })
                    DebouncedTextField(
                        "Nama perusahaan (PT)", s.company,
                        { v -> vm.updateSettings { it.copy(company = v.ifBlank { "PT TSI" }) } },
                    )
                    DebouncedTextField(
                        "Lokasi kerja", s.location,
                        { v -> vm.updateSettings { it.copy(location = v.ifBlank { "IMIP, Morowali" }) } },
                    )
                    InfoRow("Zona waktu", "WITA (UTC+8)")
                    DateField(
                        "Tanggal mulai bekerja",
                        s.workStartDate,
                        onPick = { picked -> vm.updateSettings { it.copy(workStartDate = picked) } },
                        placeholder = "Belum diatur (default tanggal 16)",
                    )
                    if (s.workStartDate == null) {
                        TextButton(onClick = {
                            val t = AppTime.today()
                            val d = if (t.dayOfMonth >= 16) t.withDayOfMonth(16) else t.minusMonths(1).withDayOfMonth(16)
                            vm.updateSettings { it.copy(workStartDate = d) }
                        }) { Text("Gunakan tanggal 16 terakhir lalu sesuaikan bulan/tahun") }
                    } else if (s.workStartDate?.dayOfMonth != 16) {
                        Text(
                            "Catatan: tanggal mulai biasanya tanggal 16. Pastikan sesuai data Anda.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // ---------------- Jadwal shift
            item { ShiftSection(vm, showHistory = true) }

            // ---------------- Jadwal kerja
            item {
                SectionCard(title = "Jadwal kerja") {
                    StepperRow(
                        "Tanggal tutup buku gaji", s.payrollCutoffDay, 1..28,
                        { v -> vm.updateSettings { it.copy(payrollCutoffDay = v) } },
                        subtitle = "Periode gaji: tgl ${s.payrollCutoffDay + 1} s.d. tgl ${s.payrollCutoffDay} bulan berikutnya",
                    )
                    SwitchRow(
                        "Libur nasional & hari raya = tidak masuk kerja", s.nationalHolidayIsOff,
                        { v -> vm.updateSettings { it.copy(nationalHolidayIsOff = v) } },
                        "Matikan jika Anda tetap bekerja (shift) pada tanggal merah.",
                    )
                    SwitchRow(
                        "Cuti bersama = tidak masuk kerja", s.cutiBersamaIsOff,
                        { v -> vm.updateSettings { it.copy(cutiBersamaIsOff = v) } },
                        "Untuk pekerja swasta, cuti bersama mengikuti kebijakan perusahaan.",
                    )
                }
            }

            // ---------------- Cuti tahunan
            item {
                SectionCard(title = "Aturan cuti tahunan") {
                    StepperRow("Total jatah", s.annual.quota, 0..30, { v -> vm.updateSettings { it.copy(annual = it.annual.copy(quota = v)) } }, " hr")
                    StepperRow("Maksimal periode", s.annual.maxPeriods, 1..12, { v -> vm.updateSettings { it.copy(annual = it.annual.copy(maxPeriods = v)) } }, "×")
                    StepperRow("Maks. hari per periode", s.annual.maxDaysPerPeriod, 1..30, { v -> vm.updateSettings { it.copy(annual = it.annual.copy(maxDaysPerPeriod = v)) } }, " hr")
                    Text("Dasar periode cuti", style = MaterialTheme.typography.bodyMedium)
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        listOf(LeaveYearBasis.CALENDAR to "Tahun kalender", LeaveYearBasis.SERVICE to "Tahun masa kerja").forEachIndexed { i, (b, label) ->
                            SegmentedButton(
                                selected = s.annual.yearBasis == b,
                                onClick = { vm.updateSettings { it.copy(annual = it.annual.copy(yearBasis = b)) } },
                                shape = SegmentedButtonDefaults.itemShape(i, 2),
                            ) { Text(label, style = MaterialTheme.typography.labelMedium) }
                        }
                    }
                    RulesEditor(s.annual.rules) { r -> vm.updateSettings { it.copy(annual = it.annual.copy(rules = r)) } }
                }
            }

            // ---------------- Cuti family
            item {
                SectionCard(title = "Aturan cuti family") {
                    StepperRow("Jatah per siklus", s.family.quota, 0..60, { v -> vm.updateSettings { it.copy(family = it.family.copy(quota = v)) } }, " hr")
                    StepperRow("Panjang siklus", s.family.cycleMonths, 1..24, { v -> vm.updateSettings { it.copy(family = it.family.copy(cycleMonths = v)) } }, " bln")
                    DateField(
                        "Awal siklus",
                        s.family.cycleStart ?: s.workStartDate,
                        onPick = { picked -> vm.updateSettings { it.copy(family = it.family.copy(cycleStart = picked)) } },
                        placeholder = "Mengikuti tanggal mulai bekerja",
                    )
                    if (s.family.cycleStart != null) {
                        TextButton(onClick = { vm.updateSettings { it.copy(family = it.family.copy(cycleStart = null)) } }) {
                            Text("Ikuti tanggal mulai bekerja")
                        }
                    }
                    SwitchRow(
                        "Hak pertama setelah 1 siklus penuh", s.family.firstAfterFullCycle,
                        { v -> vm.updateSettings { it.copy(family = it.family.copy(firstAfterFullCycle = v)) } },
                        "Jika mati, hak cuti family dianggap tersedia sejak awal siklus pertama.",
                    )
                    SwitchRow(
                        "Kebijakan sudah dikonfirmasi ke HRD", s.family.policyConfirmed,
                        { v -> vm.updateSettings { it.copy(family = it.family.copy(policyConfirmed = v)) } },
                        "Aktifkan hanya jika jatah ${s.family.quota} hari memang diperbarui setiap ${s.family.cycleMonths} bulan.",
                    )
                    RulesEditor(s.family.rules) { r -> vm.updateSettings { it.copy(family = it.family.copy(rules = r)) } }
                }
            }
            item {
                SectionCard {
                    SettingLink(Icons.Outlined.Calculate, "Hitung ulang semua catatan cuti", "Terapkan aturan perhitungan terbaru ke riwayat cuti") {
                        vm.recalculateLeaves()
                    }
                }
            }

            // ---------------- Notifikasi
            item {
                SectionCard(title = "Notifikasi & pengingat") {
                    SwitchRow("Pengingat H-1 hari OFF", s.notif.offDay, { v -> vm.updateSettings { it.copy(notif = it.notif.copy(offDay = v)) } })
                    SwitchRow("Pengingat jadwal SPL", s.notif.spl, { v -> vm.updateSettings { it.copy(notif = it.notif.copy(spl = v)) } })
                    SwitchRow("Pengingat hari libur nasional", s.notif.holiday, { v -> vm.updateSettings { it.copy(notif = it.notif.copy(holiday = v)) } })
                    SwitchRow("Pengingat jadwal cuti", s.notif.leave, { v -> vm.updateSettings { it.copy(notif = it.notif.copy(leave = v)) } })
                    SwitchRow("Pengingat periode cuti family", s.notif.familyCycle, { v -> vm.updateSettings { it.copy(notif = it.notif.copy(familyCycle = v)) } })
                    SwitchRow("Pengingat sisa cuti hampir habis", s.notif.lowBalance, { v -> vm.updateSettings { it.copy(notif = it.notif.copy(lowBalance = v)) } })
                    StepperRow("Jam pengingat harian", s.notif.hour, 0..23, { v -> vm.setReminderHour(v) }, ":00", subtitle = "Waktu WITA")
                    StepperRow("Batas sisa cuti", s.notif.lowThreshold, 0..12, { v -> vm.updateSettings { it.copy(notif = it.notif.copy(lowThreshold = v)) } }, " hr")
                    SettingLink(Icons.Outlined.NotificationsActive, "Kirim notifikasi uji", "Pastikan izin notifikasi aktif") { vm.sendTestNotification() }
                }
            }

            // ---------------- Widget
            item {
                SectionCard(title = "Widget layar utama") {
                    Text(
                        "Tampilkan status hari ini, shift, total SPL periode, dan sisa cuti langsung di layar utama HP.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    SettingLink(Icons.Outlined.Widgets, "Pasang widget di layar utama", "Ketuk lalu pilih Tambahkan pada jendela yang muncul") {
                        vm.pinWidget()
                    }
                    Text(
                        "Jika tidak muncul jendela: tekan lama layar utama › Widget › cari \"IMIP Kalender\". " +
                            "Di Xiaomi/HyperOS, gulir ke bawah galeri widget dan cari di bagian widget aplikasi (bukan hanya kolom pencarian).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // ---------------- Tampilan
            item {
                SectionCard(title = "Tampilan") {
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        listOf(ThemeMode.SYSTEM to "Sistem", ThemeMode.LIGHT to "Terang", ThemeMode.DARK to "Gelap").forEachIndexed { i, (m, label) ->
                            SegmentedButton(
                                selected = s.themeMode == m,
                                onClick = { vm.updateSettings { it.copy(themeMode = m) } },
                                shape = SegmentedButtonDefaults.itemShape(i, 3),
                            ) { Text(label) }
                        }
                    }
                }
            }

            // ---------------- Data
            item {
                SectionCard(title = "Data") {
                    SettingLink(Icons.Outlined.Celebration, "Kelola hari libur", "Tanggal merah, cuti bersama, libur perusahaan, perbarui data") { onOpenHolidays() }
                    HorizontalDivider()
                    SettingLink(Icons.Outlined.Backup, "Backup data", "Simpan semua data ke file JSON") {
                        backupLauncher.launch("MyWorkCalendar-backup-${LocalDate.now(AppTime.zone)}.json")
                    }
                    SettingLink(Icons.Outlined.Restore, "Restore data", "Pulihkan dari file backup (menimpa data saat ini)") {
                        restoreLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
                    }
                    SettingLink(Icons.Outlined.PictureAsPdf, "Ekspor jadwal bulan ini ke PDF", null) {
                        pdfLauncher.launch("Jadwal-${YearMonth.now(AppTime.zone)}.pdf")
                    }
                }
            }

            item {
                InfoBanner(
                    "IMIP Kalender adalah aplikasi PRIBADI, bukan aplikasi resmi PT TSI, dan tidak terhubung dengan sistem HRD. " +
                        "Semua data tersimpan di perangkat ini. Versi 1.0.0",
                )
            }
        }
    }

    confirmRestore?.let { uri ->
        ConfirmDialog(
            "Pulihkan data?",
            "Semua data saat ini (jadwal, catatan, cuti, hari libur, pengaturan) akan diganti dengan isi file backup.",
            confirmLabel = "Pulihkan",
            onConfirm = { vm.restore(uri) },
            onDismiss = { confirmRestore = null },
        )
    }
}

@Composable
private fun RulesEditor(rules: LeaveCountRules, onChange: (LeaveCountRules) -> Unit) {
    Text("Hari yang TIDAK dihitung sebagai cuti", style = MaterialTheme.typography.bodyMedium)
    SwitchRow("Hari OFF", rules.excludeOffDays, { onChange(rules.copy(excludeOffDays = it)) })
    SwitchRow("Tanggal merah (libur nasional/hari raya)", rules.excludeHolidays, { onChange(rules.copy(excludeHolidays = it)) })
    SwitchRow("Cuti bersama", rules.excludeCutiBersama, { onChange(rules.copy(excludeCutiBersama = it)) })
    Text(rulesText(rules), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().heightIn(min = 32.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun SettingLink(icon: ImageVector, title: String, subtitle: String?, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = subtitle?.let { { Text(it) } },
        leadingContent = { Icon(icon, contentDescription = null) },
        trailingContent = { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
    )
}
