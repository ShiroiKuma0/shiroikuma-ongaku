package app.simple.felicity.shiroikuma.dialog

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.media.ThumbnailUtils
import android.os.Build
import android.util.LruCache
import android.util.Size
import java.io.File

/**
 * Fork (白い熊 音楽): the small pictures of the file dialog's tiles: a picture or a video as it looks, a package by its icon.
 * Made off the main thread, only for the tiles on the screen, and kept in memory while the app runs.
 */
internal object SkFilePictures {
    private const val EDGE = 360
    private const val ICON = 192

    /** Counted in kilobytes: a large tile's picture takes about half a megabyte. */
    private val kept = object : LruCache<String, Bitmap>(32 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount / 1024
    }

    private fun key(file: File, e: SkFiles.Entry) = "${file.path}|${e.changed}|${e.size}"

    fun has(e: SkFiles.Entry): Boolean = !e.directory && when (SkFoundKind.of(e.name, false)) {
        SkFoundKind.PICTURES, SkFoundKind.VIDEOS -> true
        else -> SkFiles.ending(e.name) == "apk"
    }

    fun kept(file: File, e: SkFiles.Entry): Bitmap? = kept[key(file, e)]

    /** Null where the file has no picture to show, or it cannot be made. */
    fun make(context: Context, file: File, e: SkFiles.Entry): Bitmap? = try {
        when (SkFoundKind.of(e.name, false)) {
            SkFoundKind.PICTURES -> image(file)
            SkFoundKind.VIDEOS -> if (Build.VERSION.SDK_INT >= 29) ThumbnailUtils.createVideoThumbnail(file, Size(EDGE, EDGE), null) else null
            else -> packageIcon(context, file)
        }?.also { kept.put(key(file, e), it) }
    } catch (e: Exception) {
        null
    } catch (e: OutOfMemoryError) {
        null
    }

    private fun packageIcon(context: Context, file: File): Bitmap? {
        val manager = context.packageManager
        val info = manager.getPackageArchiveInfo(file.path, 0)?.applicationInfo ?: return null
        info.sourceDir = file.path
        info.publicSourceDir = file.path
        val icon = info.loadIcon(manager)
        val picture = Bitmap.createBitmap(ICON, ICON, Bitmap.Config.ARGB_8888)
        icon.setBounds(0, 0, ICON, ICON)
        icon.draw(Canvas(picture))
        return picture
    }

    private fun image(file: File): Bitmap? {
        if (Build.VERSION.SDK_INT >= 29) {
            runCatching { ThumbnailUtils.createImageThumbnail(file, Size(EDGE, EDGE), null) }.getOrNull()?.let { return it }
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        var by = 1
        while (bounds.outWidth / (by * 2) >= EDGE && bounds.outHeight / (by * 2) >= EDGE) by *= 2
        return BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = by })
    }
}
