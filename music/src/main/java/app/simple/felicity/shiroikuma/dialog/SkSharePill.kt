package app.simple.felicity.shiroikuma.dialog

import android.content.Context
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.graphics.ColorUtils
import app.simple.felicity.R

// Fork (白い熊 音楽): how a pill of the share dialog looks, ported from 白い熊 書類管理 (skui/SkSharePill.kt): what it is by itself
// (SkSharePill) and what was changed on it in its editor (SkShare.Edit), put together. The dialog and the editor's preview both
// draw from here.
//
// A colour changes the glyph only, unless the frame and the text were switched on too. An app's icon and a picture are
// never tinted. The small icon of the app at the lower right says where the item goes.

/** A pill as it is without any change. The icons are asked for anew each time they are drawn. */
class SkSharePill(
    /** Under which its place in the order, its edits and whether it is hidden are kept. */
    val key: String,
    val name: String,
    /** The icon of the app behind it; null when the app is gone. */
    val appIcon: () -> Drawable?,
    /** For a direct target only. */
    val link: SkShare.Link? = null
) {
    private val hasPicture: Boolean
        get() = link?.picture != null

    fun shownName(edit: SkShare.Edit?): String = edit?.name ?: name

    fun icon(context: Context, edit: SkShare.Edit?): Drawable {
        val glyph = edit?.icon
        val app = appIcon()
        val picture = edit?.picture?.let { SkSharePicture.decode(context, it) }
        val base = when {
            picture != null -> picture
            glyph != null -> glyph(context, glyphRes(glyph), edit.color)
            else -> ownIcon(context, app)
        }
        // Nothing to add where the icon is the app's own already.
        return if (app != null && (picture != null || glyph != null || hasPicture)) {
            SkShareIconDrawable(base, app.fresh(context), pillGround(context))
        } else {
            base
        }
    }

    /** The first icon the editor offers. */
    fun ownIcon(context: Context, app: Drawable? = appIcon()): Drawable =
        link?.pictureDrawable(context) ?: app
            ?: glyph(context, R.drawable.sk_ic_share_send, null)

    fun frameColor(context: Context, edit: SkShare.Edit?): Int =
        edit?.color?.takeIf { edit.colorsFrame } ?: SkRoles.get(context, SkRole.SHARE_FRAME)

    fun textColor(context: Context, edit: SkShare.Edit?): Int =
        edit?.color?.takeIf { edit.colorsText } ?: SkRoles.get(context, SkRole.SHARE_LABEL)

    companion object {
        /** The glyphs a pill can wear. The keys are the same in every sister app: those of the quick targets of 書類管理. */
        val GLYPHS: List<Pair<String, Int>> = listOf(
            "folder" to R.drawable.sk_ic_share_directory,
            "move" to R.drawable.sk_ic_share_move,
            "send" to R.drawable.sk_ic_share_send,
            "terminal" to R.drawable.sk_ic_share_terminal,
            "movie" to R.drawable.sk_ic_share_movie,
            "video" to R.drawable.sk_ic_share_video,
            "image" to R.drawable.sk_ic_share_image,
            "camera" to R.drawable.sk_ic_share_camera,
            "audio" to R.drawable.sk_ic_share_audio,
            "book" to R.drawable.sk_ic_share_book,
            "document" to R.drawable.sk_ic_share_document,
            "archive" to R.drawable.sk_ic_share_archive,
            "android" to R.drawable.sk_ic_share_android,
            "download" to R.drawable.sk_ic_share_download,
            "cloud" to R.drawable.sk_ic_share_cloud,
            "computer" to R.drawable.sk_ic_share_computer,
            "sd" to R.drawable.sk_ic_share_sd,
            "lock" to R.drawable.sk_ic_share_lock,
            "home" to R.drawable.sk_ic_share_home,
            "work" to R.drawable.sk_ic_share_work,
            "star" to R.drawable.sk_ic_share_star,
            "heart" to R.drawable.sk_ic_share_heart,
            "bookmark" to R.drawable.sk_ic_share_bookmark,
            "person" to R.drawable.sk_ic_share_person,
            "bolt" to R.drawable.sk_ic_share_bolt
        )

        /** The colours the editor offers after "Own colours"; the last swatch opens the picker. The same in every sister app. */
        val COLORS: IntArray = intArrayOf(
            0xFF3399FF.toInt(), 0xFFFFFF00.toInt(), 0xFF8C8C00.toInt(), 0xFFFF2222.toInt(), 0xFFFF8800.toInt(),
            0xFF33DD33.toInt(), 0xFF00DDEE.toInt(), 0xFFFFFFFF.toInt()
        )

        fun glyphRes(key: String): Int = GLYPHS.firstOrNull { it.first == key }?.second ?: R.drawable.sk_ic_share_send

        /** The colour of a glyph with "Own colours". */
        fun glyphColor(context: Context): Int = SkRoles.get(context, SkRole.SHARE_LABEL)

        fun glyph(context: Context, res: Int, color: Int?): Drawable =
            AppCompatResources.getDrawable(context, res)!!.mutate()
                .apply { setTint(color ?: glyphColor(context)) }

        // The badge has bounds of its own.
        private fun Drawable.fresh(context: Context): Drawable =
            constantState?.newDrawable(context.resources)?.mutate() ?: this

        /** The ground a pill of the dialog shows: its own, over that of the dialog. */
        fun pillGround(context: Context): Int = ColorUtils.compositeColors(
            SkRoles.get(context, SkRole.BUTTON_GROUND),
            ColorUtils.setAlphaComponent(SkRoles.get(context, SkRole.DIALOG_GROUND), 255)
        )
    }
}

/** An icon with the small icon of an app at its lower right, on a disc of the ground. */
class SkShareIconDrawable(
    private val base: Drawable,
    private val app: Drawable,
    ground: Int
) : Drawable() {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = ground }

    override fun draw(canvas: Canvas) {
        val b = bounds
        val size = minOf(b.width(), b.height())
        if (size <= 0) {
            return
        }
        // The icon a little smaller than the bounds, so that the small one can stand out of it.
        val iconSize = Math.round(size * 0.86f)
        base.setBounds(b.left, b.top, b.left + iconSize, b.top + iconSize)
        base.draw(canvas)
        val diameter = size * 0.54f
        val left = b.left + size - diameter
        val top = b.top + size - diameter
        canvas.drawCircle(left + diameter / 2, top + diameter / 2, diameter / 2, fill)
        val inset = diameter * 0.08f
        app.setBounds(
            Math.round(left + inset), Math.round(top + inset),
            Math.round(left + diameter - inset), Math.round(top + diameter - inset)
        )
        app.draw(canvas)
    }

    override fun setAlpha(alpha: Int) {
        base.alpha = alpha
        app.alpha = alpha
        fill.alpha = alpha
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {}

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT

    override fun getIntrinsicWidth(): Int = -1

    override fun getIntrinsicHeight(): Int = -1
}
