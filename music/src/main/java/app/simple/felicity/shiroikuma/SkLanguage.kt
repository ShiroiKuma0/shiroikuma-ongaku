package app.simple.felicity.shiroikuma

import android.app.Activity
import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.content.res.Resources
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.LocaleList
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.annotation.DrawableRes
import androidx.appcompat.app.AlertDialog
import app.simple.felicity.R
import app.simple.felicity.decorations.shiroikuma.SkPills
import app.simple.felicity.decorations.typeface.TypeFace
import app.simple.felicity.decorations.typeface.TypeFaceTextView
import app.simple.felicity.dialogs.shiroikuma.SkDialogChrome
import app.simple.felicity.preferences.AppearancePreferences
import app.simple.felicity.preferences.ConfigurationPreferences
import app.simple.felicity.preferences.ShiroikumaPreferences
import java.util.Locale

/**
 * Fork (白い熊 音楽 UI): the app's language — the short list the picker offers, the picker
 * itself, and the one place that gives the chosen language to everything that is not an
 * Activity.
 *
 * There is no second stored value: the choice is upstream's own
 * [ConfigurationPreferences.getAppLanguage] (a tag such as `ja-JP`, or `default` for the
 * system's language), which upstream's picker under Settings writes too and which
 * `BaseActivity.attachBaseContext` applies to every screen.
 */
object SkLanguage {

    const val SYSTEM = "default"

    /** One listed language: its stored tag, its name in its own language, and its flag. */
    class Entry(val tag: String, val name: String, @DrawableRes val flag: Int) {
        val locale: Locale get() = Locale.forLanguageTag(tag)

        /** The country, written in the language itself. */
        val country: String get() = locale.getDisplayCountry(locale)
    }

    /** Always on top of the picker, in this order, and never scrolled away. */
    val pinned = listOf(
            Entry("ja-JP", "日本語", R.drawable.sk_flag_jp),
            Entry("en-US", "English", R.drawable.sk_flag_us))

    /**
     * Every other language the app is mostly translated into — four fifths or more of
     * upstream's strings, measured against `values/strings.xml` at 0.0.36_alpha (83–89 %).
     * Written once, here; upstream's own picker shows the same languages.
     */
    val others = listOf(
            Entry("de-DE", "Deutsch", R.drawable.sk_flag_de),
            Entry("es-ES", "Español", R.drawable.sk_flag_es),
            Entry("fa-IR", "فارسی", R.drawable.sk_flag_ir),
            Entry("fr-FR", "Français", R.drawable.sk_flag_fr),
            Entry("it-IT", "Italiano", R.drawable.sk_flag_it),
            Entry("pl-PL", "Polski", R.drawable.sk_flag_pl),
            Entry("ru-RU", "Русский", R.drawable.sk_flag_ru),
            Entry("tr-TR", "Türkçe", R.drawable.sk_flag_tr),
            Entry("uk-UA", "Українська", R.drawable.sk_flag_ua),
            Entry("zh-CN", "简体中文", R.drawable.sk_flag_cn))

    fun tag(): String = ConfigurationPreferences.getAppLanguage()

    private fun entryFor(tag: String): Entry? = (pinned + others).firstOrNull { it.tag == tag }

    /** A language chosen earlier that is no longer listed stays in force and is still shown. */
    private fun unlisted(tag: String): Entry {
        val locale = Locale.forLanguageTag(tag)
        val name = locale.getDisplayLanguage(locale).replaceFirstChar { it.titlecase(locale) }
        return Entry(tag, name.ifEmpty { tag }, R.drawable.sk_flag_globe)
    }

    /** What the “Language: …” row shows. */
    fun currentLabel(context: Context): String {
        val tag = tag()
        if (tag == SYSTEM) return context.getString(R.string.sk_lang_system)
        return (entryFor(tag) ?: unlisted(tag)).name
    }

    /**
     * Gives the chosen language to the application's own resources, which services,
     * notifications, the widget and broadcast receivers read: upstream wraps Activity contexts
     * only, so everything else would speak the system's language. Called at application start
     * and after every configuration change, which resets it.
     */
    @JvmStatic
    @Suppress("DEPRECATION")
    fun applyToApp(context: Context) {
        val tag = try {
            tag()
        } catch (_: Exception) {
            return // preferences not initialized yet
        }
        val resources = context.applicationContext.resources
        val locales = if (tag == SYSTEM) Resources.getSystem().configuration.locales else LocaleList(Locale.forLanguageTag(tag))
        if (resources.configuration.locales == locales) return
        val configuration = Configuration(resources.configuration)
        configuration.setLocales(locales)
        resources.updateConfiguration(configuration, resources.displayMetrics)
    }

    private fun set(activity: Activity, tag: String) {
        if (tag == tag()) return
        ConfigurationPreferences.setAppLanguage(tag)
        applyToApp(activity)
        activity.recreate()
    }

    // ------------------------------------------------------------------ the picker

    private fun color(key: String): Int = ShiroikumaPreferences.getEffectiveColor(key)
    private fun note(): Int = if (ShiroikumaPreferences.isEnabled()) color(ShiroikumaPreferences.DIALOG_NOTE) else SkDialogChrome.secondaryTextColor()
    private fun dim(): Int = if (ShiroikumaPreferences.isEnabled()) color(ShiroikumaPreferences.SWITCH_OFF_DIM) else SkDialogChrome.secondaryTextColor()
    private fun hairline(): Int = if (ShiroikumaPreferences.isEnabled()) color(ShiroikumaPreferences.MENU_DIVIDER) else SkDialogChrome.secondaryTextColor()

    /** The selection mark: a ring, with a dot in it on the current language. */
    private class Mark(private val color: Int, private val on: Boolean, private val density: Float) : Drawable() {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        override fun draw(canvas: Canvas) {
            val cx = bounds.exactCenterX()
            val cy = bounds.exactCenterY()
            val radius = minOf(bounds.width(), bounds.height()) / 2F - density
            paint.color = color
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 2F * density
            canvas.drawCircle(cx, cy, radius, paint)
            if (on) {
                paint.style = Paint.Style.FILL
                canvas.drawCircle(cx, cy, radius * 0.5F, paint)
            }
        }

        override fun setAlpha(alpha: Int) {
            paint.alpha = alpha
        }

        override fun setColorFilter(colorFilter: ColorFilter?) {
            paint.colorFilter = colorFilter
        }

        @Deprecated("Deprecated in Java")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }

    /**
     * One language: mark, flag, the name in its own language with the country beneath, and the
     * tag at the right. [pill] frames it — thick and bold for the current language, thin for a
     * pinned language that is not current, and not at all for a plain row of the box.
     */
    private fun row(context: Context, name: String, country: String?, tagText: String?, @DrawableRes flag: Int,
                    current: Boolean, pill: Boolean, onClick: () -> Unit): View {
        val d = context.resources.displayMetrics.density
        fun dp(value: Float): Int = (value * d).toInt()
        val accent = SkDialogChrome.accentColor()
        val framed = pill || current

        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14F), dp(7F), dp(14F), dp(7F))
            background = if (framed) {
                SkPills.pill(context, accent, current)
            } else {
                RippleDrawable(ColorStateList.valueOf((accent and 0x00FFFFFF) or 0x4D000000), null,
                               GradientDrawable().apply { setColor(-1) })
            }
            isClickable = true
            isFocusable = true
            setOnClickListener { onClick() }
        }

        row.addView(View(context).apply {
            background = Mark(if (current) accent else dim(), current, d)
        }, LinearLayout.LayoutParams(dp(20F), dp(20F)))

        row.addView(ImageView(context).apply {
            setImageResource(flag)
            scaleType = ImageView.ScaleType.FIT_CENTER
        }, LinearLayout.LayoutParams(dp(28F), dp(26F)).apply { marginStart = dp(12F) })

        val words = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        words.addView(SkDialogChrome.text(context, name, 16F, if (current) TypeFaceTextView.BOLD else TypeFaceTextView.REGULAR))
        if (!country.isNullOrEmpty()) {
            words.addView(SkDialogChrome.text(context, country, 12F, TypeFaceTextView.REGULAR, note()))
        }
        row.addView(words, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1F).apply { marginStart = dp(12F) })

        if (!tagText.isNullOrEmpty()) {
            // The tag column is at the right on every row, also for right-to-left languages.
            row.addView(TextView(context).apply {
                text = tagText
                typeface = Typeface.MONOSPACE
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12F)
                setTextColor(note())
                textDirection = View.TEXT_DIRECTION_LTR
            }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                marginStart = dp(8F)
            })
        }
        row.layoutDirection = View.LAYOUT_DIRECTION_LTR
        return row
    }

    /**
     * The picker: 日本語 and English as two pills that never scroll, under them one framed box
     * that scrolls by itself with “System default” first and the other languages by their own
     * names, and a Cancel pill. Choosing applies at once, for this app only.
     */
    fun show(activity: Activity) {
        val context: Context = activity
        val d = context.resources.displayMetrics.density
        fun dp(value: Float): Int = (value * d).toInt()
        val current = tag()
        lateinit var dialog: AlertDialog
        fun choose(tag: String) {
            dialog.dismiss()
            set(activity, tag)
        }

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20F), dp(18F), dp(20F), dp(14F))
        }

        root.addView(SkDialogChrome.text(context, context.getString(R.string.sk_section_language), 18F,
                                         TypeFaceTextView.BOLD, SkDialogChrome.titleColor()).apply {
            SkPills.labelIcon(this, R.drawable.ic_sk_globe, color(ShiroikumaPreferences.SECTION_WORDS))
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = dp(12F)
        })

        pinned.forEach { entry ->
            root.addView(row(context, entry.name, entry.country, entry.tag, entry.flag,
                             current = entry.tag == current, pill = true) { choose(entry.tag) },
                         LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                             bottomMargin = dp(6F)
                         })
        }

        // Everything else lives in one framed box that scrolls by itself.
        val list = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(4F), dp(4F), dp(4F), dp(4F))
        }
        val rest = others.sortedBy { it.name.lowercase(it.locale) }.toMutableList()
        if (current != SYSTEM && entryFor(current) == null) rest.add(unlisted(current))

        class Line(val tag: String, val view: View)

        val lines = ArrayList<Line>()
        lines.add(Line(SYSTEM, row(context, context.getString(R.string.sk_lang_system), null, null, R.drawable.sk_flag_globe,
                                   current = current == SYSTEM, pill = false) { choose(SYSTEM) }))
        rest.forEach { entry ->
            lines.add(Line(entry.tag, row(context, entry.name, entry.country, entry.tag, entry.flag,
                                          current = entry.tag == current, pill = false) { choose(entry.tag) }))
        }
        var currentView: View? = null
        lines.forEachIndexed { index, line ->
            if (index > 0) {
                // No hairline touches the thick pill of the current language.
                val beside = line.tag == current || lines[index - 1].tag == current
                list.addView(View(context).apply {
                    setBackgroundColor(if (beside) 0 else hairline())
                }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, maxOf(1, dp(0.5F))).apply {
                    marginStart = dp(10F)
                    marginEnd = dp(10F)
                    topMargin = dp(1F)
                    bottomMargin = dp(1F)
                })
            }
            list.addView(line.view)
            if (line.tag == current) currentView = line.view
        }

        val scroll = ScrollView(context).apply {
            addView(list)
            isVerticalScrollBarEnabled = false
            background = GradientDrawable().apply {
                setColor(0)
                cornerRadius = AppearancePreferences.getCornerRadius().coerceIn(6F * d, 14F * d)
                setStroke(maxOf(1, dp(1F)), SkDialogChrome.borderColor())
            }
            setPadding(dp(1F), dp(1F), dp(1F), dp(1F))
            clipToOutline = true
        }
        root.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1F).apply {
            topMargin = dp(4F)
        })

        val cancel = SkDialogChrome.pill(context, context.getString(android.R.string.cancel)) { dialog.dismiss() }
        cancel.typeface = TypeFace.getTypeFace(AppearancePreferences.getAppFont(), TypeFaceTextView.REGULAR, context)
        cancel.setPadding(dp(18F), dp(8F), dp(18F), dp(8F))
        root.addView(cancel, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            gravity = Gravity.END
            topMargin = dp(12F)
        })

        dialog = AlertDialog.Builder(context).setView(root).create()
        dialog.show()
        SkDialogChrome.style(dialog)
        // The dialog opens with the current language in view.
        currentView?.let { view -> scroll.post { scroll.scrollTo(0, (view.top - dp(40F)).coerceAtLeast(0)) } }
    }
}
