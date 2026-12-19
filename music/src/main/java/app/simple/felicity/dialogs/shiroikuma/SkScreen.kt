package app.simple.felicity.dialogs.shiroikuma

import android.app.Dialog
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import app.simple.felicity.decorations.typeface.TypeFaceTextView
import app.simple.felicity.preferences.ShiroikumaPreferences

/**
 * Fork (白い熊 音楽): the pieces of a full-screen page built in code — the window itself, the
 * outlined card, a round icon button and a line with a coloured icon. The look is the fork's:
 * black ground, outlined shapes, never a fill, an icon coloured by what its line is about.
 */
object SkScreen {

    fun role(key: String): Int = ShiroikumaPreferences.getEffectiveColor(key)

    /** A dialog over the whole screen, with the fork's ground; the content keeps clear of the bars. */
    fun dialog(context: Context, content: View): Dialog {
        val dialog = Dialog(context, android.R.style.Theme_Black_NoTitleBar)
        content.fitsSystemWindows = true
        dialog.setContentView(content, ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        dialog.window?.apply {
            setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            setBackgroundDrawable(ColorDrawable(SkDialogChrome.backgroundColor()))
        }
        return dialog
    }

    fun outline(context: Context, color: Int = SkDialogChrome.borderColor(), radiusDp: Int = 14): GradientDrawable =
        GradientDrawable().apply {
            cornerRadius = SkDialogChrome.dp(context, radiusDp).toFloat()
            setColor(SkDialogChrome.backgroundColor())
            setStroke((1.25F * context.resources.displayMetrics.density).toInt().coerceAtLeast(1), color)
        }

    /** An outlined card standing upright, for a group of lines. */
    fun card(context: Context, color: Int = SkDialogChrome.borderColor()): LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        val pad = SkDialogChrome.dp(context, 12)
        setPadding(pad, SkDialogChrome.dp(context, 10), pad, SkDialogChrome.dp(context, 10))
        background = outline(context, color)
    }

    /** A round outlined button with an icon; [main] gives the thick frame. */
    fun roundButton(context: Context, icon: Int, sizeDp: Int, main: Boolean = false, onClick: () -> Unit): ImageView =
        ImageView(context).apply {
            setImageResource(icon)
            val color = SkDialogChrome.accentColor()
            imageTintList = ColorStateList.valueOf(color)
            scaleType = ImageView.ScaleType.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(SkDialogChrome.backgroundColor())
                setStroke(((if (main) 3F else 1.25F) * context.resources.displayMetrics.density).toInt().coerceAtLeast(1), color)
            }
            setOnClickListener { onClick() }
            val size = SkDialogChrome.dp(context, sizeDp)
            layoutParams = LinearLayout.LayoutParams(size, size).apply {
                val gap = SkDialogChrome.dp(context, 8)
                setMargins(gap, 0, gap, 0)
            }
        }

    fun icon(context: Context, drawable: Int, color: Int, sizeDp: Int = 18): ImageView = ImageView(context).apply {
        setImageResource(drawable)
        imageTintList = ColorStateList.valueOf(color)
        val size = SkDialogChrome.dp(context, sizeDp)
        layoutParams = LinearLayout.LayoutParams(size, size).apply { marginEnd = SkDialogChrome.dp(context, 8) }
    }

    /** A line of a card: a coloured icon, a short name in the icon's colour, and the value beside it. */
    fun line(context: Context, drawable: Int, color: Int, name: CharSequence): Pair<LinearLayout, TypeFaceTextView> {
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, SkDialogChrome.dp(context, 3), 0, SkDialogChrome.dp(context, 3))
        }
        row.addView(icon(context, drawable, color))
        row.addView(SkDialogChrome.text(context, name, 12F, TypeFaceTextView.BOLD, color),
                    LinearLayout.LayoutParams(SkDialogChrome.dp(context, 96), ViewGroup.LayoutParams.WRAP_CONTENT))
        val value = SkDialogChrome.text(context, "", 13F, TypeFaceTextView.REGULAR)
        row.addView(value, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1F))
        return row to value
    }
}
