package id.tsi.imip.workcalendar.data

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import id.tsi.imip.workcalendar.domain.AppSettings
import id.tsi.imip.workcalendar.domain.CalendarEngine
import id.tsi.imip.workcalendar.domain.HolidaySource
import id.tsi.imip.workcalendar.domain.LeaveType
import id.tsi.imip.workcalendar.domain.ScheduleType
import id.tsi.imip.workcalendar.io.BackupData
import id.tsi.imip.workcalendar.io.JsonCodec
import id.tsi.imip.workcalendar.io.ProfilePhoto
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate

class AppRepository(
    private val context: Context,
    private val db: AppDatabase,
    val settingsRepo: SettingsRepository,
) {
    val settings: Flow<AppSettings> = settingsRepo.settings
    val holidays: Flow<List<Holiday>> = db.holidayDao().observeAll()
    val schedules: Flow<List<ScheduleEntry>> = db.scheduleDao().observeAll()
    val notes: Flow<List<DayNote>> = db.noteDao().observeAll()
    val leaves: Flow<List<LeaveRecord>> = db.leaveDao().observeAll()

    /** Snapshot mesin kalender untuk worker / ekspor. */
    suspend fun snapshotEngine(): CalendarEngine = withContext(Dispatchers.IO) {
        CalendarEngine(
            settingsRepo.current(),
            db.holidayDao().getAll(),
            db.scheduleDao().getAll(),
            db.noteDao().getAll(),
            db.leaveDao().getAll(),
        )
    }

    // ------------------------------------------------------------ Data libur bawaan

    suspend fun seedBundledHolidaysIfNeeded() = withContext(Dispatchers.IO) {
        val text = context.assets.open("holidays.json").bufferedReader().use { it.readText() }
        val file = JsonCodec.parseHolidayFile(text, HolidaySource.BUNDLED)
        if (settingsRepo.holidayDataVersion() >= file.version) return@withContext
        val importedYears = db.holidayDao().yearsWithSource(HolidaySource.IMPORTED.name).toSet()
        db.withTransaction {
            db.holidayDao().deleteBySource(HolidaySource.BUNDLED.name)
            db.holidayDao().insertAll(file.holidays.filter { it.date.year.toString() !in importedYears })
        }
        settingsRepo.setHolidayDataVersion(file.version)
    }

    /** Mengganti data libur (non-manual) untuk tahun-tahun yang ada di file. Mengembalikan jumlah entri. */
    suspend fun importHolidayJson(text: String): Int = withContext(Dispatchers.IO) {
        val file = JsonCodec.parseHolidayFile(text, HolidaySource.IMPORTED)
        require(file.holidays.isNotEmpty()) { "File tidak berisi data libur." }
        val years = file.holidays.map { it.date.year.toString() }.distinct()
        db.withTransaction {
            db.holidayDao().deleteNonUserInYears(years)
            db.holidayDao().insertAll(file.holidays)
        }
        file.holidays.size
    }

    suspend fun importHolidaysFromUri(uri: Uri): Int {
        val text = withContext(Dispatchers.IO) {
            context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
        } ?: error("File tidak dapat dibaca.")
        return importHolidayJson(text)
    }

    suspend fun importHolidaysFromUrl(url: String): Int {
        val text = withContext(Dispatchers.IO) {
            val conn = URL(url).openConnection() as HttpURLConnection
            try {
                conn.connectTimeout = 15_000
                conn.readTimeout = 15_000
                require(conn.responseCode in 200..299) { "Server membalas kode ${conn.responseCode}." }
                conn.inputStream.bufferedReader().use { it.readText() }
            } finally {
                conn.disconnect()
            }
        }
        return importHolidayJson(text)
    }

    suspend fun saveHoliday(h: Holiday) = db.holidayDao().upsert(h)
    suspend fun deleteHoliday(h: Holiday) = db.holidayDao().delete(h)

    // ------------------------------------------------------------ Jadwal & catatan

    suspend fun saveSchedule(s: ScheduleEntry) = db.scheduleDao().upsert(s)
    suspend fun deleteSchedule(s: ScheduleEntry) = db.scheduleDao().delete(s)

    /** Menetapkan perubahan OFF/kerja tambahan (menggantikan perubahan sebelumnya di tanggal itu). */
    suspend fun setOverride(date: LocalDate, type: ScheduleType?, note: String) {
        db.withTransaction {
            db.scheduleDao().clearOverrides(date.toString())
            if (type != null) {
                db.scheduleDao().upsert(ScheduleEntry(date = date, type = type, title = type.label, note = note))
            }
        }
    }

    suspend fun saveNote(n: DayNote) = db.noteDao().upsert(n)
    suspend fun deleteNote(n: DayNote) = db.noteDao().delete(n)

    // ------------------------------------------------------------ Cuti

    suspend fun saveLeave(l: LeaveRecord) = db.leaveDao().upsert(l)
    suspend fun deleteLeave(l: LeaveRecord) = db.leaveDao().delete(l)

    /** Menghitung ulang jumlah hari semua catatan cuti dengan aturan saat ini. */
    suspend fun recalculateLeaves(engine: CalendarEngine): Int {
        var changed = 0
        db.withTransaction {
            db.leaveDao().getAll().forEach { l ->
                val rules = engine.rulesFor(l.type)
                val d = engine.countLeaveDays(l.startDate, l.endDate, rules)
                if (d != l.days) {
                    db.leaveDao().upsert(l.copy(days = d)); changed++
                }
            }
        }
        return changed
    }

    // ------------------------------------------------------------ Foto profil

    suspend fun setProfilePhoto(uri: Uri) {
        withContext(Dispatchers.IO) { ProfilePhoto.saveFromUri(context, uri) }
        settingsRepo.update { it.copy(profilePhotoVersion = System.currentTimeMillis()) }
    }

    suspend fun removeProfilePhoto() {
        withContext(Dispatchers.IO) { ProfilePhoto.delete(context) }
        settingsRepo.update { it.copy(profilePhotoVersion = 0L) }
    }

    // ------------------------------------------------------------ Backup / restore

    suspend fun exportBackup(): String = withContext(Dispatchers.IO) {
        JsonCodec.encodeBackup(
            BackupData(
                settingsRepo.current(),
                db.holidayDao().getAll(),
                db.scheduleDao().getAll(),
                db.noteDao().getAll(),
                db.leaveDao().getAll(),
                ProfilePhoto.readBytes(context)?.let { Base64.encodeToString(it, Base64.NO_WRAP) },
            )
        )
    }

    suspend fun restoreBackup(text: String) = withContext(Dispatchers.IO) {
        val b = JsonCodec.decodeBackup(text)
        db.withTransaction {
            db.holidayDao().clear(); db.scheduleDao().clear(); db.noteDao().clear(); db.leaveDao().clear()
            db.holidayDao().insertAll(b.holidays)
            db.scheduleDao().insertAll(b.schedules)
            db.noteDao().insertAll(b.notes)
            db.leaveDao().insertAll(b.leaves)
        }
        val photo = b.photoBase64?.let { runCatching { Base64.decode(it, Base64.NO_WRAP) }.getOrNull() }
        if (photo != null) ProfilePhoto.saveBytes(context, photo) else ProfilePhoto.delete(context)
        settingsRepo.replace(b.settings.copy(profilePhotoVersion = if (photo != null) System.currentTimeMillis() else 0L))
    }

    fun leaveTypeCount(type: LeaveType, list: List<LeaveRecord>) = list.count { it.type == type }
}
