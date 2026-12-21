package id.tsi.imip.workcalendar.domain

import java.time.LocalTime

/**
 * Jam SPL ditulis dengan titik (07.30) karena keyboard angka umumnya tidak punya ":".
 * Format lama "07:30" tetap dibaca.
 */
object SplTime {
    /** Menerima "7", "07", "7.30", "07.30", "07:30", "0730", "730". */
    fun parse(input: String): LocalTime? {
        val t = input.trim().replace(',', '.').replace(':', '.')
        if (t.isEmpty()) return null
        val (h, m) = when {
            '.' in t -> {
                val parts = t.split('.')
                if (parts.size != 2 || parts[1].length !in 1..2) return null
                parts[0].toIntOrNull() to (parts[1].padEnd(2, '0')).toIntOrNull()
            }
            t.all { it.isDigit() } && t.length <= 2 -> t.toIntOrNull() to 0
            t.all { it.isDigit() } && t.length in 3..4 -> t.dropLast(2).toIntOrNull() to t.takeLast(2).toIntOrNull()
            else -> return null
        }
        if (h == null || m == null || h !in 0..23 || m !in 0..59) return null
        return LocalTime.of(h, m)
    }

    fun format(t: LocalTime): String = "%02d.%02d".format(t.hour, t.minute)

    /** Normalisasi untuk disimpan/ditampilkan; teks tidak valid dikembalikan apa adanya. */
    fun normalize(input: String): String = parse(input)?.let { format(it) } ?: input.trim()

    /** Durasi dalam menit; jika jam selesai ≤ jam mulai dianggap melewati tengah malam. */
    fun durationMinutes(start: String, end: String): Int? {
        val s = parse(start) ?: return null
        val e = parse(end) ?: return null
        var minutes = (e.toSecondOfDay() - s.toSecondOfDay()) / 60
        if (minutes <= 0) minutes += 24 * 60
        return minutes
    }

    fun formatDuration(minutes: Int): String {
        val h = minutes / 60
        val m = minutes % 60
        return when {
            h == 0 -> "$m menit"
            m == 0 -> "$h jam"
            else -> "$h jam $m menit"
        }
    }
}
