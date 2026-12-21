package id.tsi.imip.workcalendar.io

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import java.io.File
import kotlin.math.max

/** Menyimpan foto profil sebagai JPEG persegi kecil (512 px) di penyimpanan internal aplikasi. */
object ProfilePhoto {
    private const val FILE_NAME = "profile_photo.jpg"
    private const val SIZE = 512

    fun file(context: Context): File = File(context.filesDir, FILE_NAME)

    /** Membaca gambar dari [uri], memotong tengah menjadi persegi, mengecilkan, lalu menyimpan. */
    fun saveFromUri(context: Context, uri: Uri) {
        val source: Bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val src = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(src) { decoder, info, _ ->
                val longest = max(info.size.width, info.size.height)
                if (longest > SIZE * 2) {
                    val scale = (SIZE * 2).toFloat() / longest
                    decoder.setTargetSize((info.size.width * scale).toInt(), (info.size.height * scale).toInt())
                }
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        } else {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= SIZE * 2) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
                ?: error("Gambar tidak dapat dibaca")
        }
        val side = minOf(source.width, source.height)
        val cropped = Bitmap.createBitmap(source, (source.width - side) / 2, (source.height - side) / 2, side, side)
        val scaled = if (side > SIZE) Bitmap.createScaledBitmap(cropped, SIZE, SIZE, true) else cropped
        file(context).outputStream().use { scaled.compress(Bitmap.CompressFormat.JPEG, 88, it) }
    }

    fun saveBytes(context: Context, bytes: ByteArray) {
        file(context).writeBytes(bytes)
    }

    fun readBytes(context: Context): ByteArray? = file(context).takeIf { it.exists() }?.readBytes()

    fun delete(context: Context) {
        file(context).delete()
    }

    fun load(context: Context): Bitmap? =
        file(context).takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.absolutePath) }
}
