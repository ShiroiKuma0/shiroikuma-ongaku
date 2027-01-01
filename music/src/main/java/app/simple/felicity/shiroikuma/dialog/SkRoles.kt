package app.simple.felicity.shiroikuma.dialog

import android.content.Context
import android.graphics.Color
import androidx.core.graphics.ColorUtils
import app.simple.felicity.preferences.ShiroikumaPreferences
import app.simple.felicity.theme.managers.ThemeManager

/** Fork (白い熊 音楽): the colours of [SkRole] as they stand now: the fork's settable roles, or upstream's theme without them. */
object SkRoles {
    @JvmStatic
    fun get(@Suppress("UNUSED_PARAMETER") context: Context, role: SkRole): Int {
        if (ShiroikumaPreferences.isEnabled()) return ShiroikumaPreferences.getEffectiveColor(role.key)
        val text = ThemeManager.theme.textViewTheme
        return when (role.plain) {
            SkRole.Plain.GROUND -> ThemeManager.theme.viewGroupTheme.backgroundColor
            SkRole.Plain.TEXT -> text.primaryTextColor
            SkRole.Plain.NOTE -> text.secondaryTextColor
            SkRole.Plain.DIM -> ColorUtils.blendARGB(ThemeManager.theme.viewGroupTheme.backgroundColor, text.primaryTextColor, 0.4f)
            SkRole.Plain.ACCENT -> ThemeManager.accent.primaryAccentColor
            SkRole.Plain.ITSELF -> ShiroikumaPreferences.getEffectiveColor(role.key)
        }
    }

    @JvmStatic
    fun alpha(color: Int, fraction: Float): Int = (color and 0x00FFFFFF) or (Math.round(255 * fraction) shl 24)

    /** A disabled frame or label: the colour at 38 percent. */
    @JvmStatic
    fun disabled(color: Int): Int = alpha(color, Color.alpha(color) / 255f * 0.38f)
}
