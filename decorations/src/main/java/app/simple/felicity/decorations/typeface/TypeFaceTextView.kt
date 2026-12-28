package app.simple.felicity.decorations.typeface

import android.content.Context
import android.content.SharedPreferences
import android.content.res.ColorStateList
import android.content.res.TypedArray
import android.graphics.Color
import android.graphics.text.LineBreaker
import android.text.Layout
import android.util.AttributeSet
import androidx.appcompat.widget.AppCompatTextView
import androidx.core.widget.TextViewCompat
import app.simple.felicity.decoration.R
import app.simple.felicity.manager.SharedPreferences.registerSharedPreferenceChangeListener
import app.simple.felicity.manager.SharedPreferences.unregisterSharedPreferenceChangeListener
import app.simple.felicity.preferences.AppearancePreferences
import app.simple.felicity.preferences.BehaviourPreferences
import app.simple.felicity.preferences.ShiroikumaPreferences
import app.simple.felicity.shared.utils.ColorUtils.animateColorChange
import app.simple.felicity.shared.utils.ColorUtils.animateDrawableColorChange
import app.simple.felicity.shared.utils.ConditionUtils.invert
import app.simple.felicity.shared.utils.ViewUtils
import app.simple.felicity.shared.utils.ViewUtils.fadeInAnimation
import app.simple.felicity.shared.utils.ViewUtils.fadeOutAnimation
import app.simple.felicity.shared.utils.ViewUtils.slideInAnimation
import app.simple.felicity.shared.utils.ViewUtils.slideOutAnimation
import app.simple.felicity.theme.interfaces.ThemeChangedListener
import app.simple.felicity.theme.managers.ThemeManager
import app.simple.felicity.theme.models.Accent
import app.simple.felicity.theme.models.Theme

@Suppress("unused")
open class TypeFaceTextView : AppCompatTextView, ThemeChangedListener, SharedPreferences.OnSharedPreferenceChangeListener {

    private val typedArray: TypedArray
    private var colorMode: Int = PRIMARY
    private var drawableTintMode = DRAWABLE_REGULAR
    private var isDrawableHidden = true
    private var lastDrawableColor = Color.GRAY
    private var attrFontStyle = BOLD // Fork: the weight the layout asked for
    private var forkDialogRole: String? = null // Fork: the dialog role of this text, once attached
    private var forkMarquee = false // Fork: this text scrolls as a marquee while it is visible
    private var forkIconRole: app.simple.felicity.decorations.shiroikuma.SkPills.Role? = null
    private var baseTextSizePx = 0F // unscaled size from XML/style, fork text-scale applies on top

    var fontStyle = MEDIUM
        set(value) {
            field = value
            typeface = TypeFace.getTypeFace(AppearancePreferences.getAppFont(), field, context)
        }

    constructor(context: Context) : super(context) {
        typedArray = context.theme.obtainStyledAttributes(null, R.styleable.TypeFaceTextView, 0, 0)
        init()
    }

    constructor(context: Context, attrs: AttributeSet?) : super(context, attrs) {
        typedArray = context.theme.obtainStyledAttributes(attrs, R.styleable.TypeFaceTextView, 0, 0)
        init()
    }

    constructor(context: Context, attrs: AttributeSet?, defStyleAttr: Int) : super(context, attrs, defStyleAttr) {
        typedArray = context.theme.obtainStyledAttributes(attrs, R.styleable.TypeFaceTextView, defStyleAttr, 0)
        init()
    }

    private fun init() {
        if (isInEditMode) return
        attrFontStyle = typedArray.getInt(R.styleable.TypeFaceTextView_appFontStyle, BOLD)
        typeface = TypeFace.getTypeFace(AppearancePreferences.getAppFont(), attrFontStyle, context)
        colorMode = typedArray.getInt(R.styleable.TypeFaceTextView_textColorStyle, PRIMARY)
        drawableTintMode = typedArray.getInt(R.styleable.TypeFaceTextView_drawableTintStyle, DRAWABLE_REGULAR)
        isDrawableHidden = typedArray.getBoolean(R.styleable.TypeFaceTextView_isDrawableHidden, true)
        hyphenationFrequency = Layout.HYPHENATION_FREQUENCY_NONE
        breakStrategy = LineBreaker.BREAK_STRATEGY_SIMPLE

        baseTextSizePx = textSize
        applyTextScale()

        setTextColor(false)
        setDrawableTint(false)

        if (isSingleLine) {
            if (BehaviourPreferences.isMarqueeOn()) {
                isSelected = true
                forkMarquee = true
            } else {
                isSingleLine = false
                ellipsize = null
            }
        }
    }

    /**
     * Fork (白い熊 音楽): the marquee runs only while the text can be seen.
     *
     * The platform's marquee posts a frame callback for as long as the text is selected, and a
     * new text or a layout restarts it without asking whether the window is shown. A selected
     * title therefore kept the main thread waking for every display frame behind the home
     * screen — 5 % of a core, measured on the phone on 2026-12-28. Dropping the selection while
     * the view is not visible stops the marquee and keeps it from restarting.
     */
    override fun onVisibilityAggregated(isVisible: Boolean) {
        super.onVisibilityAggregated(isVisible)
        if (forkMarquee && isSelected != isVisible) isSelected = isVisible
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (isInEditMode.invert()) {
            registerSharedPreferenceChangeListener()
        }
        ThemeManager.addListener(this)
        resolveForkDialogRole()
    }

    /**
     * Fork (白い熊 音楽 UI): a text inside one of upstream's dialogs takes a dialog role — the
     * first bold primary text is the title, other primary text the body, dimmer text the note.
     * Buttons and accent-coloured values keep their own roles.
     */
    private fun resolveForkDialogRole() {
        forkDialogRole = null
        val pills = app.simple.felicity.decorations.shiroikuma.SkPills
        if (!pills.enabled()) return
        val root = pills.dialogRoot(this) ?: return
        if (this is app.simple.felicity.decorations.ripple.DynamicRippleTextView && pills.isButton(this)) return
        forkDialogRole = when (colorMode) {
            HEADER, PRIMARY -> {
                val title = root.getTag(R.id.sk_dialog_title)
                if (title === this || (title == null && (colorMode == HEADER || attrFontStyle >= BOLD))) {
                    root.setTag(R.id.sk_dialog_title, this)
                    ShiroikumaPreferences.DIALOG_TITLE
                } else {
                    ShiroikumaPreferences.DIALOG_TEXT
                }
            }
            SECONDARY, TERTIARY, QUATERNARY -> ShiroikumaPreferences.DIALOG_NOTE
            else -> null
        }
        if (forkDialogRole != null) setTextColor(false)
    }

    /** Fork (白い熊 音楽 UI): colours the compound icon by what the row named [titleResId] opens. */
    fun setForkRoleFromTitle(titleResId: Int) {
        val name = try {
            resources.getResourceEntryName(titleResId)
        } catch (_: Exception) {
            ""
        }
        forkIconRole = app.simple.felicity.decorations.shiroikuma.SkPills.listRoleForName(name)
        setDrawableTint(false)
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        unregisterSharedPreferenceChangeListener()
        ThemeManager.removeListener(this)
    }

    override fun onThemeChanged(theme: Theme, animate: Boolean) {
        setTextColor(animate = animate)
        setDrawableTint(animate = animate)
    }

    override fun setCompoundDrawablesWithIntrinsicBounds(left: Int, top: Int, right: Int, bottom: Int) {
        super.setCompoundDrawablesWithIntrinsicBounds(left, top, right, bottom)
        setDrawableTint(false)
    }

    private fun setTextColor(animate: Boolean) {
        forkDialogRole?.let {
            setTextColor(ShiroikumaPreferences.getEffectiveColor(it))
            return
        }
        if (animate) {
            when (colorMode) {
                HEADER -> this.animateColorChange(ThemeManager.theme.textViewTheme.headerTextColor)
                PRIMARY -> this.animateColorChange(ThemeManager.theme.textViewTheme.primaryTextColor)
                SECONDARY -> this.animateColorChange(ThemeManager.theme.textViewTheme.secondaryTextColor)
                TERTIARY -> this.animateColorChange(ThemeManager.theme.textViewTheme.tertiaryTextColor)
                QUATERNARY -> this.animateColorChange(ThemeManager.theme.textViewTheme.quaternaryTextColor)
                ACCENT -> this.animateColorChange(ThemeManager.accent.primaryAccentColor)
                WHITE -> this.animateColorChange(Color.WHITE)
                SECONDARY_WHITE -> this.animateColorChange(Color.LTGRAY)
            }
        } else {
            when (colorMode) {
                HEADER -> setTextColor(ThemeManager.theme.textViewTheme.headerTextColor)
                PRIMARY -> setTextColor(ThemeManager.theme.textViewTheme.primaryTextColor)
                SECONDARY -> setTextColor(ThemeManager.theme.textViewTheme.secondaryTextColor)
                TERTIARY -> setTextColor(ThemeManager.theme.textViewTheme.tertiaryTextColor)
                QUATERNARY -> setTextColor(ThemeManager.theme.textViewTheme.quaternaryTextColor)
                ACCENT -> setTextColor(ThemeManager.accent.primaryAccentColor)
                WHITE -> setTextColor(ColorStateList.valueOf(Color.WHITE))
                SECONDARY_WHITE -> setTextColor(ColorStateList.valueOf(Color.LTGRAY))
            }
        }
    }

    /**
     * Fork (白い熊 音楽 UI): a subclass that colours its compound icon by what it does returns
     * that colour here, and upstream's tint mode is then skipped.
     */
    protected open fun forkDrawableTint(): Int? {
        val role = forkIconRole ?: return null
        val pills = app.simple.felicity.decorations.shiroikuma.SkPills
        return if (pills.enabled()) pills.roleColor(role) else null
    }

    private fun setDrawableTint(animate: Boolean) {
        forkDrawableTint()?.let {
            TextViewCompat.setCompoundDrawableTintList(this, ColorStateList.valueOf(it))
            lastDrawableColor = it
            return
        }

        if (animate) {
            when (drawableTintMode) {
                DRAWABLE_ACCENT -> animateDrawableColorChange(lastDrawableColor, ThemeManager.accent.primaryAccentColor)
                DRAWABLE_REGULAR -> animateDrawableColorChange(lastDrawableColor, ThemeManager.theme.iconTheme.regularIconColor)
                DRAWABLE_SECONDARY -> animateDrawableColorChange(lastDrawableColor, ThemeManager.theme.iconTheme.secondaryIconColor)
                DRAWABLE_WARNING -> animateDrawableColorChange(lastDrawableColor, Color.RED)
                DRAWABLE_NONE -> {
                    /* no-op */
                }
            }
        } else {
            when (drawableTintMode) {
                DRAWABLE_ACCENT -> TextViewCompat.setCompoundDrawableTintList(this, ColorStateList.valueOf(ThemeManager.accent.primaryAccentColor))
                DRAWABLE_REGULAR -> TextViewCompat.setCompoundDrawableTintList(this, ColorStateList.valueOf(ThemeManager.theme.iconTheme.regularIconColor))
                DRAWABLE_SECONDARY -> TextViewCompat.setCompoundDrawableTintList(this, ColorStateList.valueOf(ThemeManager.theme.iconTheme.secondaryIconColor))
                DRAWABLE_WARNING -> TextViewCompat.setCompoundDrawableTintList(this, ColorStateList.valueOf(Color.RED))
                DRAWABLE_NONE -> {
                    /* no-op */
                }
            }
        }

        setLastDrawableColor()
    }

    private fun setLastDrawableColor() {
        lastDrawableColor = when (drawableTintMode) {
            DRAWABLE_ACCENT -> ThemeManager.accent.primaryAccentColor
            DRAWABLE_REGULAR -> ThemeManager.theme.iconTheme.regularIconColor
            DRAWABLE_SECONDARY -> ThemeManager.theme.iconTheme.secondaryIconColor
            DRAWABLE_WARNING -> Color.RED
            else -> Color.GRAY
        }
    }

    fun setTextWithAnimation(text: String, duration: Long = 250, completion: (() -> Unit)? = null) {
        fadeOutAnimation(duration) {
            this.text = text
            fadeInAnimation(duration) {
                completion?.let {
                    it()
                }
            }
        }
    }

    fun setTextWithSlideAnimation(text: String, duration: Long = 250, direction: Int = ViewUtils.LEFT, delay: Long = 0L, completion: (() -> Unit)? = null) {
        slideOutAnimation(duration, delay / 2L, direction) {
            this.text = text
            slideInAnimation(duration, delay / 2L, direction) {
                completion?.let {
                    it()
                }
            }
        }
    }

    fun setTextWithAnimation(resId: Int, duration: Long = 250, completion: (() -> Unit)? = null) {
        fadeOutAnimation(duration) {
            this.text = context.getString(resId)
            fadeInAnimation(duration) {
                completion?.let {
                    it()
                }
            }
        }
    }

    fun setDrawableTineMode(drawableTintMode: Int) {
        this.drawableTintMode = drawableTintMode
        setDrawableTint(animate = false)
    }

    fun setTextColorMode(colorMode: Int) {
        this.colorMode = colorMode
        setTextColor(animate = false)
    }

    fun setTypeFaceStyle(fontStyle: Int) {
        this.fontStyle = fontStyle
        typeface = TypeFace.getTypeFace(AppearancePreferences.getAppFont(), fontStyle, context)
    }

    /**
     * Fork (白い熊 音楽 UI): global text-size scale on top of the XML/style size.
     */
    private fun applyTextScale() {
        val scale = ShiroikumaPreferences.getTextScale()
        if (textSize != baseTextSizePx * scale) {
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, baseTextSizePx * scale)
        }
    }

    override fun onSharedPreferenceChanged(sharedPreferences: SharedPreferences?, key: String?) {
        when (key) {
            AppearancePreferences.ACCENT_COLOR -> {
                setTextColor(animate = true)
                setDrawableTint(animate = true)
            }
            AppearancePreferences.APP_FONT -> {
                typeface = TypeFace.getTypeFace(AppearancePreferences.getAppFont(), fontStyle, context)
                invalidate()
            }
            ShiroikumaPreferences.TEXT_SCALE -> {
                applyTextScale()
            }
            ShiroikumaPreferences.FONT_WEIGHT_DELTA -> {
                typeface = TypeFace.getTypeFace(AppearancePreferences.getAppFont(), fontStyle, context)
                invalidate()
            }
        }
    }

    override fun onAccentChanged(accent: Accent) {
        super.onAccentChanged(accent)
        setTextColor(animate = true)
        setDrawableTint(animate = true)
    }

    companion object {
        const val EXTRALIGHT = -1
        const val LIGHT = 0
        const val REGULAR = 1
        const val MEDIUM = 2
        const val BOLD = 3
        const val BLACK = 4

        const val HEADER = 0
        const val PRIMARY = 1
        const val SECONDARY = 2
        const val TERTIARY = 3
        const val QUATERNARY = 4
        const val ACCENT = 5
        const val WHITE = 6
        const val SECONDARY_WHITE = 7

        const val DRAWABLE_ACCENT = 0
        const val DRAWABLE_REGULAR = 1
        const val DRAWABLE_SECONDARY = 2
        const val DRAWABLE_WARNING = 3
        const val DRAWABLE_NONE = 4
    }
}
