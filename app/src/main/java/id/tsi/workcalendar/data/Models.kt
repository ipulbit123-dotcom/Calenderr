package id.tsi.workcalendar.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.LocalDate

/** Jenis jadwal yang ditambahkan manual oleh pengguna. */
enum class ScheduleType(val label: String) {
    /** Surat Perintah Lembur – TIDAK dianggap hari OFF. */
    SPL("SPL"),
    /** Hari OFF tambahan / pengganti (mis. jadwal OFF dipindah). */
    OFF("OFF Tambahan"),
    /** Masuk kerja pada hari yang seharusnya OFF reguler (tukar jadwal). */
    KERJA("Masuk Kerja"),
    /** Kegiatan / pengingat biasa, tidak mengubah status hari. */
    KEGIATAN("Kegiatan"),
}

enum class HolidayCategory(val label: String) {
    NASIONAL("Libur Nasional"),
    CUTI_BERSAMA("Cuti Bersama"),
    PERUSAHAAN("Libur Perusahaan"),
}

enum class LeaveType(val label: String) {
    ANNUAL("Cuti Tahunan"),
    FAMILY("Cuti Family"),
}

object HolidaySource {
    const val OFFICIAL = "SKB 3 Menteri"
    const val IMPORT = "Impor"
    const val MANUAL = "Manual"
    const val ESTIMATE = "Perkiraan"
}

@Entity(tableName = "schedules")
data class ScheduleEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: LocalDate,
    val type: ScheduleType,
    val title: String = "",
    val time: String = "",
    val note: String = "",
    val remind: Boolean = true,
)

@Entity(tableName = "holidays")
data class Holiday(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: LocalDate,
    val name: String,
    val category: HolidayCategory,
    /** true = hari raya / hari besar keagamaan (warna oranye). */
    val religious: Boolean = false,
    /** true = tanggal perkiraan, belum resmi. */
    val estimate: Boolean = false,
    val source: String = HolidaySource.MANUAL,
)

@Entity(tableName = "leaves")
data class LeaveRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: LeaveType,
    val startDate: LocalDate,
    val endDate: LocalDate,
    /** Jumlah hari yang dipotong dari jatah (dihitung saat disimpan sesuai aturan aktif). */
    val days: Int,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis(),
) {
    fun contains(date: LocalDate) = !date.isBefore(startDate) && !date.isAfter(endDate)
}

@Entity(tableName = "notes")
data class DayNote(
    @PrimaryKey val date: LocalDate,
    val text: String,
)
