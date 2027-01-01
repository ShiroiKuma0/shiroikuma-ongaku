package app.simple.felicity.dialogs.shiroikuma

import android.content.Context
import android.content.DialogInterface
import android.content.res.ColorStateList
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.RippleDrawable
import android.util.TypedValue
import android.view.ViewGroup
import android.widget.Button
import androidx.appcompat.app.AlertDialog
import app.simple.felicity.decorations.typeface.TypeFace
import app.simple.felicity.decorations.typeface.TypeFaceTextView
import app.simple.felicity.preferences.AppearancePreferences
import app.simple.felicity.preferences.ShiroikumaPreferences
import app.simple.felicity.theme.managers.ThemeManager

/**
 * The fork's dialog look — black-yellow bordered window, pill buttons, app typeface — for the
 * dialogs that live outside the UI page (which carries its own copy of the same recipe).
 */
object SkDialogChrome {

    fun backgroundColor(): Int =
        if (ShiroikumaPreferences.isEnabled()) ShiroikumaPreferences.getEffectiveColor(ShiroikumaPreferences.DIALOG_GROUND)
        else ThemeManager.theme.viewGroupTheme.backgroundColor

    fun accentColor(): Int =
        if (ShiroikumaPreferences.isEnabled()) ShiroikumaPreferences.getEffectiveColor(ShiroikumaPreferences.BUTTON_FRAME)
        else ThemeManager.accent.primaryAccentColor

    fun textColor(): Int =
        if (ShiroikumaPreferences.isEnabled()) ShiroikumaPreferences.getEffectiveColor(ShiroikumaPreferences.DIALOG_TEXT)
        else ThemeManager.theme.textViewTheme.primaryTextColor

    fun titleColor(): Int =
        if (ShiroikumaPreferences.isEnabled()) ShiroikumaPreferences.getEffectiveColor(ShiroikumaPreferences.DIALOG_TITLE)
        else ThemeManager.accent.primaryAccentColor

    fun secondaryTextColor(): Int =
        if (ShiroikumaPreferences.isEnabled()) ShiroikumaPreferences.getEffectiveColor(ShiroikumaPreferences.TEXT_SECONDARY)
        else ThemeManager.theme.textViewTheme.secondaryTextColor

    fun borderColor(): Int =
        if (ShiroikumaPreferences.isEnabled()) ShiroikumaPreferences.getEffectiveColor(ShiroikumaPreferences.DIALOG_FRAME)
        else ThemeManager.accent.primaryAccentColor

    fun dp(context: Context, value: Int): Int = (value * context.resources.displayMetrics.density).toInt()

    /** A themed text view: [sp] size, [style] weight, [color] or the primary text colour. */
    fun text(context: Context, text: CharSequence, sp: Float, style: Int = TypeFaceTextView.MEDIUM,
             color: Int = textColor()): TypeFaceTextView = TypeFaceTextView(context).apply {
        this.text = text
        setTextColor(color)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, sp)
        typeface = TypeFace.getTypeFace(AppearancePreferences.getAppFont(), style, context)
    }

    /**
     * A pill button in the accent colour, the shape the UI page's Export/Import buttons have.
     * Pass [main] for the one thing the block is for — it gets the thick frame and bold text.
     */
    fun pill(context: Context, label: CharSequence, main: Boolean = false, color: Int? = null, onClick: () -> Unit): Button {
        val density = context.resources.displayMetrics.density
        val accent = color ?: accentColor()
        return Button(context, null, android.R.attr.borderlessButtonStyle).apply {
            text = label
            stylePill(this, accent, density, context, main)
            setOnClickListener { onClick() }
        }
    }

    /** The red a button that deletes lends to its frame and label. */
    fun deleteColor(): Int = ShiroikumaPreferences.getEffectiveColor(ShiroikumaPreferences.BUTTON_DELETE)

    /**
     * Frame the window and restyle whatever buttons the builder created; call once shown.
     * Pass [destructive] for a dialog whose confirmation deletes something: its main pill
     * turns red, still unfilled. [insetDp] is the room between the frame and the edge of the window.
     */
    fun style(dialog: AlertDialog, destructive: Boolean = false, insetDp: Int = 16) {
        val context = dialog.context
        val density = context.resources.displayMetrics.density
        val accent = accentColor()

        dialog.window?.setBackgroundDrawable(InsetDrawable(GradientDrawable().apply {
            setColor(backgroundColor())
            cornerRadius = AppearancePreferences.getCornerRadius()
            setStroke((2 * density).toInt(), borderColor())
        }, (insetDp * density).toInt()))

        for (which in intArrayOf(DialogInterface.BUTTON_POSITIVE, DialogInterface.BUTTON_NEGATIVE, DialogInterface.BUTTON_NEUTRAL)) {
            val button = dialog.getButton(which) ?: continue
            // The dialog's own main action is its positive button; the rest sit beside it.
            val positive = which == DialogInterface.BUTTON_POSITIVE
            stylePill(button, if (positive && destructive) deleteColor() else accent, density, context, positive)
            (button.layoutParams as? ViewGroup.MarginLayoutParams)?.let { params ->
                params.marginStart = dp(context, 8)
                button.layoutParams = params
            }
        }
    }

    private fun stylePill(button: Button, accent: Int, density: Float, context: Context, main: Boolean) {
        val pill = GradientDrawable().apply {
            setColor(backgroundColor())
            cornerRadius = 50 * density // > half the height -> a pill
            setStroke(((if (main) 3F else 1.25F) * density).toInt().coerceAtLeast(1), accent)
        }
        // Material's text button tints any background transparent, and the frame with it.
        button.backgroundTintList = null
        button.letterSpacing = 0F
        button.background = RippleDrawable(ColorStateList.valueOf((accent and 0x00FFFFFF) or 0x4D000000), pill, null)
        button.setTextColor(if (accent == deleteColor() || !ShiroikumaPreferences.isEnabled()) accent
                            else ShiroikumaPreferences.getEffectiveColor(ShiroikumaPreferences.BUTTON_TEXT))
        button.transformationMethod = null // no all-caps
        button.typeface = TypeFace.getTypeFace(AppearancePreferences.getAppFont(),
                                               if (main) TypeFaceTextView.BOLD else TypeFaceTextView.REGULAR, context)
        button.setPadding(dp(context, 16), dp(context, 4), dp(context, 16), dp(context, 4))
        button.minHeight = 0
        button.minimumHeight = 0
        button.minWidth = 0
        button.minimumWidth = 0
    }
}
