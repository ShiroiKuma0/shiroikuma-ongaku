package app.simple.felicity.shiroikuma.dialog

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.drawable.Drawable
import android.net.Uri
import android.util.Base64
import androidx.core.graphics.createBitmap
import androidx.core.graphics.drawable.toDrawable
import androidx.exifinterface.media.ExifInterface
import java.io.ByteArrayOutputStream
import java.io.IOException

/**
 * Fork (白い熊 音楽): the small pictures a share pill can wear - the icon of any app, or the middle square of a picture of one's
 * own -, ported from 白い熊 書類管理 (skui/SkSharePicture.kt). Both are drawn once into a PNG of 96 x 96 px and kept with the pill
 * as Base64 text, so that they stay when the app or the picture is gone, and travel in the export.
 */
object SkSharePicture {
    const val SIZE_PX = 96

    fun encode(bitmap: Bitmap): String {
        val output = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)
        return Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
    }

    fun decode(context: Context, picture: String): Drawable? =
        try {
            val bytes = Base64.decode(picture, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.toDrawable(context.resources)
        } catch (e: IllegalArgumentException) {
            null
        }

    fun ofIcon(icon: Drawable): String {
        val bitmap = createBitmap(SIZE_PX, SIZE_PX)
        icon.setBounds(0, 0, SIZE_PX, SIZE_PX)
        icon.draw(Canvas(bitmap))
        return encode(bitmap)
    }

    private fun open(context: Context, address: Uri) =
        context.contentResolver.openInputStream(address) ?: throw IOException(address.toString())

    /** Reads the file, so not on the main thread. Null when it is no picture we can read. */
    fun ofFile(context: Context, address: Uri): String? =
        try {
            // The size first: a photo is never decoded whole for a small square.
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            open(context, address).use { BitmapFactory.decodeStream(it, null, options) }
            val shorter = minOf(options.outWidth, options.outHeight)
            if (shorter <= 0) {
                null
            } else {
                options.inJustDecodeBounds = false
                options.inSampleSize = 1
                while (shorter / (options.inSampleSize * 2) >= SIZE_PX) {
                    options.inSampleSize *= 2
                }
                open(context, address).use { BitmapFactory.decodeStream(it, null, options) }
                    ?.let { encode(middleSquare(it, context, address)) }
            }
        } catch (e: Exception) {
            null
        } catch (e: OutOfMemoryError) {
            null
        }

    // A camera says in the EXIF data which way up the picture is. The middle square is the same
    // one however it is turned.
    private fun middleSquare(source: Bitmap, context: Context, address: Uri): Bitmap {
        val exif = try {
            open(context, address).use { ExifInterface(it) }
        } catch (e: Exception) {
            null
        }
        val scale = SIZE_PX.toFloat() / minOf(source.width, source.height)
        val matrix = Matrix().apply {
            postTranslate(-source.width / 2f, -source.height / 2f)
            postScale(scale, scale)
            if (exif?.isFlipped == true) {
                postScale(-1f, 1f)
            }
            postRotate((exif?.rotationDegrees ?: 0).toFloat())
            postTranslate(SIZE_PX / 2f, SIZE_PX / 2f)
        }
        return createBitmap(SIZE_PX, SIZE_PX).also {
            Canvas(it).drawBitmap(
                source, matrix, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            )
        }
    }
}
