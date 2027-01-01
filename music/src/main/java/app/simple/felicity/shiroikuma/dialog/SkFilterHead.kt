package app.simple.felicity.shiroikuma.dialog

import app.simple.felicity.preferences.ShiroikumaPreferences
import android.annotation.SuppressLint
import android.app.Activity
import android.content.ClipData
import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.util.AttributeSet
import android.util.TypedValue
import android.view.DragEvent
import android.view.GestureDetector
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.ScrollView
import android.widget.TextView
import androidx.annotation.ColorInt
import androidx.appcompat.app.AlertDialog
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import app.simple.felicity.R

/*
 * Fork (白い熊 音楽): the house look of filters - "Filters - one look for every list that is narrowed" of the
 * black-yellow theme - as one view a screen puts above its list. Ported from 白い熊 書類管理 (skui/SkFilterHead.kt);
 * keep the two alike. From the top: the share bar of the exclusive states; the row with the count, what is on, and the
 * fold button; the fold-under, in place under the row, one line per group. Chips are dragged: within their group, up
 * into the row to pin, back down to unpin. The screen owns the state and answers [SkFilterHead.Listener]; after each
 * change it hands a fresh [SkFilterModel] to [SkFilterHead.setModel]. Order and pins are kept by [SkFilterPrefs].
 *
 * On = a 3 dp frame in the filter's colour, bold text and a soft glow; never a fill.
 */

/** What one screen's filters are at this moment. */
class SkFilterModel {
    /** One exclusive state: every item is in exactly one. */
    class State(
        val id: String,
        val label: CharSequence,
        val icon: SkIcons.Icon?,
        @ColorInt val color: Int,
        val count: Int
    )

    /** One filter chip. */
    class Chip(
        val id: String,
        val label: CharSequence,
        val icon: SkIcons.Icon?,
        @ColorInt val color: Int
    ) {
        /** Below zero: no count is shown. */
        var count = -1
        var on = false
        /** What it does, for the held-and-let-go dialog. */
        var help: CharSequence? = null
        /** Whether it may be carried up into the row. */
        var pinnable = true
        /** Whether it may be carried within its group. */
        var movable = true
    }

    /** One line of the fold-under. */
    class Group(
        val id: String,
        val label: CharSequence,
        val icon: SkIcons.Icon?,
        @ColorInt val color: Int
    ) {
        val chips = ArrayList<Chip>()
    }

    val states = ArrayList<State>()
    /** The name, icon and colour of the line of states and of its "All" chip. */
    var stateLabel: CharSequence = ""
    var stateIcon: SkIcons.Icon? = null
    @ColorInt
    var allColor = 0
    /** The chosen state, or null for "All". */
    var chosenState: String? = null
    val groups = ArrayList<Group>()
    /** Below zero: no count. */
    var found = -1
    var total = -1
    /** The list is still being read: the count grows. */
    var isCounting = false
    /** Something the screen has to say above the bar (a query that cannot be read). */
    var error: CharSequence? = null

    fun state(id: String?): State? = states.firstOrNull { it.id == id }

    fun group(id: String): Group? = groups.firstOrNull { it.id == id }

    fun statesTotal(): Int = states.sumOf { maxOf(0, it.count) }

    /** How many things are on — the fold button's badge. */
    fun onCount(): Int =
        (if (chosenState != null) 1 else 0) + groups.sumOf { group -> group.chips.count { it.on } }
}

/** The measures of the filter look, in dp: the glow and the badge are set on the UI page, the others are fixed. */
enum class SkFilterMeasure { CHIP_HEIGHT, GLOW, BAR_HEIGHT, BAR_CHOSEN, BADGE }

/**
 * What the filter look remembers: per screen whether the fold-under is open and in which
 * size, the order of the group lines, the order of the chips of a group, and the pins (in
 * their row order). Keys `sk_filter.<screen>.open`, `.wide`, `.groups`,
 * `.chips.<group>`, `.pins`. Lists are joined with U+001F, a pin
 * is `<group>U+001E<chip>`. A screen key and a group or chip id are stored: never rename.
 */
object SkFilterPrefs {
    private const val SEPARATOR = "\u001F"
    const val PIN_SEPARATOR = "\u001E"

    private val prefs: SharedPreferences
        get() = app.simple.felicity.manager.SharedPreferences.getSharedPreferences()

    fun isOpen(screen: String): Boolean = prefs.getBoolean("sk_filter.$screen.open", false)

    fun setOpen(screen: String, open: Boolean) {
        prefs.edit().putBoolean("sk_filter.$screen.open", open).apply()
    }

    fun isWide(screen: String): Boolean = prefs.getBoolean("sk_filter.$screen.wide", false)

    fun setWide(screen: String, wide: Boolean) {
        prefs.edit().putBoolean("sk_filter.$screen.wide", wide).apply()
    }

    private fun list(key: String): List<String> =
        prefs.getString(key, null)?.takeIf { it.isNotEmpty() }?.split(SEPARATOR).orEmpty()

    private fun putList(key: String, list: List<String>) {
        prefs.edit().putString(key, list.joinToString(SEPARATOR)).apply()
    }

    fun groupOrder(screen: String): List<String> = list("sk_filter.$screen.groups")

    fun setGroupOrder(screen: String, order: List<String>) {
        putList("sk_filter.$screen.groups", order)
    }

    fun chipOrder(screen: String, group: String): List<String> =
        list("sk_filter.$screen.chips.$group")

    fun setChipOrder(screen: String, group: String, order: List<String>) {
        putList("sk_filter.$screen.chips.$group", order)
    }

    fun pins(screen: String): List<String> = list("sk_filter.$screen.pins")

    fun setPins(screen: String, pins: List<String>) {
        putList("sk_filter.$screen.pins", pins)
    }

    fun pin(group: String, chip: String): String = group + PIN_SEPARATOR + chip

    fun measure(measure: SkFilterMeasure): Float = when (measure) {
        SkFilterMeasure.CHIP_HEIGHT -> 30f
        SkFilterMeasure.GLOW -> ShiroikumaPreferences.getFilterGlow()
        SkFilterMeasure.BAR_HEIGHT -> 5f
        SkFilterMeasure.BAR_CHOSEN -> 9f
        SkFilterMeasure.BADGE -> ShiroikumaPreferences.getFilterBadgeSize()
    }
}

// The measures that are not 白い熊's to set: the frames are the pill's, the rest is the look.
private const val GLOW_STRENGTH = 0.7f
private const val BAR_DIM = 0.38f
private const val BAR_MIN_DP = 14f
private const val ROUND_BUTTON_DP = 34f
private const val CHIP_TEXT_SP = 13f
private const val PANEL_RADIUS_DP = 14f

private fun withAlpha(@ColorInt ink: Int, factor: Float): Int =
    (ink and 0x00FFFFFF) or (Math.round(Color.alpha(ink) * factor) shl 24)

/** The frame of a filter outside of a [SkFilterHead]: thin when off; thick and glowing when on. */
internal fun skFilterFrame(context: Context, @ColorInt ink: Int, on: Boolean): Drawable {
    val density = context.resources.displayMetrics.density
    val glow = SkFilterPrefs.measure(SkFilterMeasure.GLOW) * density
    val width = (if (on) ShiroikumaPreferences.getFilterFrameOn() else ShiroikumaPreferences.getFilterFrameOff()) * density
    return SkGlowFrame(ink, width, -1f, glow + (ShiroikumaPreferences.getFilterFrameOn() * density - width) / 2f, if (on) glow else 0f)
}

/**
 * The frame of a chip, token, round button or panel: an outline, never a fill, with the
 * soft glow of a chosen filter. The outline is drawn inset by [pad], so a chip that lights
 * up does not change its size: the room for the glow is always there.
 */
private class SkGlowFrame(
    @ColorInt ink: Int,
    private val width: Float,
    /** Below zero: fully round. */
    private val radius: Float,
    private val pad: Float,
    glow: Float,
    @ColorInt fill: Int = 0,
    dashed: Boolean = false
) : Drawable() {
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = width
        color = ink
        if (dashed) {
            pathEffect = DashPathEffect(floatArrayOf(width * 3, width * 2.5f), 0f)
        }
        if (glow > 0) {
            setShadowLayer(glow, 0f, 0f, withAlpha(ink, GLOW_STRENGTH))
        }
    }
    private val ground = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = fill
    }
    private val rect = RectF()

    override fun draw(canvas: Canvas) {
        val inset = pad + width / 2f
        rect.set(bounds.left + inset, bounds.top + inset, bounds.right - inset, bounds.bottom - inset)
        if (rect.width() <= 0 || rect.height() <= 0) {
            return
        }
        val corner = if (radius < 0) rect.height() / 2f else radius
        if (ground.color != 0) {
            canvas.drawRoundRect(rect, corner, corner, ground)
        }
        canvas.drawRoundRect(rect, corner, corner, stroke)
    }

    override fun setAlpha(alpha: Int) {
        stroke.alpha = alpha
        invalidateSelf()
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        stroke.colorFilter = colorFilter
        invalidateSelf()
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}

/**
 * The share bar: one rounded segment per exclusive state, as wide as its share and in its
 * state's colour. A tap on a segment chooses that state, a tap on the chosen one goes back
 * to "All". The chosen segment is thicker and glows, the others dim. Held, a segment shows
 * a bubble with the state's icon, name and count. A segment has a smallest width.
 */
@SuppressLint("ViewConstructor")
private class SkShareBar(context: Context, private val onChoose: (String?) -> Unit) : View(context) {
    private val density = resources.displayMetrics.density
    private var states: List<SkFilterModel.State> = emptyList()
    private var chosen: String? = null
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val rect = RectF()
    private var lefts = FloatArray(0)
    private var rights = FloatArray(0)
    private var bubble: PopupWindow? = null

    private val gestures = GestureDetector(
        context,
        object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent): Boolean = true

            override fun onSingleTapUp(e: MotionEvent): Boolean {
                val index = indexAt(e.x)
                if (index < 0) {
                    return false
                }
                val id = states[index].id
                onChoose(if (id == chosen) null else id)
                return true
            }

            override fun onLongPress(e: MotionEvent) {
                val index = indexAt(e.x)
                if (index >= 0) {
                    showBubble(index)
                }
            }
        }
    )

    init {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            setLayerType(LAYER_TYPE_SOFTWARE, null)
        }
        contentDescription = context.getString(R.string.sk_filter_share_bar)
    }

    fun setStates(states: List<SkFilterModel.State>, chosen: String?) {
        this.states = states
        this.chosen = chosen
        requestLayout()
        invalidate()
    }

    private fun glow(): Float = SkFilterPrefs.measure(SkFilterMeasure.GLOW) * density

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val height = SkFilterPrefs.measure(SkFilterMeasure.BAR_CHOSEN) * density + 2 * glow()
        // The bar is thin but the finger is not: at least 20 dp to hit.
        setMeasuredDimension(
            MeasureSpec.getSize(widthMeasureSpec), maxOf(Math.round(height), Math.round(20 * density))
        )
    }

    private fun layoutSegments() {
        val count = states.size
        lefts = FloatArray(count)
        rights = FloatArray(count)
        if (count == 0) {
            return
        }
        val gap = 3 * density
        val glow = glow()
        val available = width - paddingLeft - paddingRight - 2 * glow - gap * (count - 1)
        if (available <= 0) {
            return
        }
        val min = minOf(BAR_MIN_DP * density, available / count)
        val total = states.sumOf { maxOf(0, it.count) }
        fun share(index: Int): Float = if (total > 0) maxOf(0, states[index].count).toFloat() else 1f
        // Segments whose share is below the smallest width take the smallest width; the
        // rest share what is left in proportion.
        val atMin = BooleanArray(count)
        var fixed = 0f
        var flexible = 0f
        for (pass in 0 until count + 1) {
            fixed = 0f
            flexible = 0f
            for (index in 0 until count) {
                if (atMin[index]) fixed += min else flexible += share(index)
            }
            var changed = false
            for (index in 0 until count) {
                if (!atMin[index] &&
                    (if (flexible > 0) (available - fixed) * share(index) / flexible else 0f) < min) {
                    atMin[index] = true
                    changed = true
                }
            }
            if (!changed) {
                break
            }
        }
        var x = paddingLeft + glow
        for (index in 0 until count) {
            val segment = when {
                atMin[index] -> min
                flexible > 0 -> (available - fixed) * share(index) / flexible
                else -> min
            }
            lefts[index] = x
            rights[index] = x + segment
            x += segment + gap
        }
    }

    override fun onDraw(canvas: Canvas) {
        layoutSegments()
        val thin = SkFilterPrefs.measure(SkFilterMeasure.BAR_HEIGHT) * density
        val thick = SkFilterPrefs.measure(SkFilterMeasure.BAR_CHOSEN) * density
        val glow = glow()
        val centre = height / 2f
        states.forEachIndexed { index, state ->
            val isChosen = state.id == chosen
            val segment = if (isChosen) thick else thin
            rect.set(lefts[index], centre - segment / 2f, rights[index], centre + segment / 2f)
            paint.color = if (chosen != null && !isChosen) withAlpha(state.color, BAR_DIM) else state.color
            if (isChosen && glow > 0) {
                paint.setShadowLayer(glow, 0f, 0f, withAlpha(state.color, GLOW_STRENGTH))
            } else {
                paint.clearShadowLayer()
            }
            canvas.drawRoundRect(rect, segment / 2f, segment / 2f, paint)
        }
        paint.clearShadowLayer()
    }

    private fun indexAt(x: Float): Int {
        if (lefts.size != states.size) {
            layoutSegments()
        }
        var best = -1
        var bestDistance = Float.MAX_VALUE
        for (index in states.indices) {
            if (x >= lefts[index] && x <= rights[index]) {
                return index
            }
            val distance = minOf(Math.abs(x - lefts[index]), Math.abs(x - rights[index]))
            if (distance < bestDistance) {
                bestDistance = distance
                best = index
            }
        }
        return best
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        val handled = gestures.onTouchEvent(event)
        if (event.actionMasked == MotionEvent.ACTION_UP ||
            event.actionMasked == MotionEvent.ACTION_CANCEL) {
            dismissBubble()
        }
        return handled || super.onTouchEvent(event)
    }

    private fun showBubble(index: Int) {
        dismissBubble()
        val state = states[index]
        val glow = glow()
        val frame = ShiroikumaPreferences.getFilterFrameOn() * density
        val text = TextView(context).apply {
            val label = SpannableStringBuilder(state.label).append("  ")
            val start = label.length
            label.append(state.count.toString())
            label.setSpan(
                StyleSpan(Typeface.BOLD), start, label.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
            this.text = label
            setTextColor(state.color)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, CHIP_TEXT_SP)
            typeface = Typeface.create(letters(context, true), Typeface.ITALIC)
            gravity = Gravity.CENTER_VERTICAL
            if (state.icon != null) {
                SkIcons.drawable(context, state.icon, state.color, 20f).let { icon ->
                    val size = Math.round(textSize * 1.2f)
                    icon.setBounds(0, 0, size, size)
                    setCompoundDrawablesRelative(icon, null, null, null)
                    compoundDrawablePadding = Math.round(5 * density)
                }
            }
            val pad = Math.round(glow + frame)
            setPadding(
                pad + Math.round(8 * density), pad + Math.round(3 * density),
                pad + Math.round(8 * density), pad + Math.round(3 * density)
            )
            background = SkGlowFrame(
                state.color, frame, -1f, glow, glow, SkRoles.get(context, SkRole.FILTER_PANEL_GROUND)
            )
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
                setLayerType(LAYER_TYPE_SOFTWARE, null)
            }
            measure(MeasureSpec.UNSPECIFIED, MeasureSpec.UNSPECIFIED)
        }
        val location = IntArray(2)
        getLocationInWindow(location)
        val middle = (lefts[index] + rights[index]) / 2f
        val x = Math.round(location[0] + middle - text.measuredWidth / 2f)
            .coerceIn(0, maxOf(0, rootView.width - text.measuredWidth))
        bubble = PopupWindow(text, text.measuredWidth, text.measuredHeight, false).apply {
            setBackgroundDrawable(null)
            showAtLocation(
                this@SkShareBar, Gravity.TOP or Gravity.START, x,
                location[1] + this@SkShareBar.height
            )
        }
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
    }

    private fun dismissBubble() {
        bubble?.dismiss()
        bubble = null
    }

    override fun onDetachedFromWindow() {
        dismissBubble()
        super.onDetachedFromWindow()
    }
}

/** A scroll view that grows with its content up to a height, and scrolls beyond it. */
@SuppressLint("ViewConstructor")
private class SkBoundedScrollView(context: Context) : ScrollView(context) {
    var maxHeight = Int.MAX_VALUE

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        super.onMeasure(
            widthMeasureSpec,
            MeasureSpec.makeMeasureSpec(minOf(maxHeight, (1 shl 30) - 1), MeasureSpec.AT_MOST)
        )
    }
}

class SkFilterHead @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : LinearLayout(context, attrs) {
    interface Listener {
        /** "✕ All" and "Clear": every filter off. The search text is not a filter. */
        fun onClearAll()

        /** A state was chosen on the bar, in the fold-under or in the row; null is "All". */
        fun onState(stateId: String?)

        /** A chip, a pinned chip or a token's ✕ was tapped: switch it. */
        fun onChip(group: SkFilterModel.Group, chip: SkFilterModel.Chip)
    }

    var listener: Listener? = null

    /** Told after the fold-under was opened or folded: the dialog gives it room. */
    var onFold: (() -> Unit)? = null

    val isUnfolded: Boolean
        get() = isOpen

    /** The most height the lines of the fold-under may take, in pixels; the rest scrolls. */
    var mostRoom = Int.MAX_VALUE
        set(value) {
            if (field != value) {
                field = value
                applyRoom()
            }
        }

    /** In little room the share bar steps aside while the filters are folded. */
    var isLittle = false
        set(value) {
            if (field != value) {
                field = value
                bar.isVisible = hasBar && (!value || isOpen)
            }
        }
    private var hasBar = false

    /** The key this screen's open state, order and pins are kept under. */
    var screen = ""
        set(value) {
            field = value
            isOpen = SkFilterPrefs.isOpen(value)
            isWide = SkFilterPrefs.isWide(value)
            render()
        }

    private val density = resources.displayMetrics.density
    private var model: SkFilterModel? = null
    private var isOpen = false
    private var isWide = false
    // The open fold-under is out of sight because the list was scrolled down.
    private var isScrolledAway = false
    private var scrollToChosen = false
    private var renderAfterDrag = false

    private val errorText = TextView(context).apply {
        setTextSize(TypedValue.COMPLEX_UNIT_SP, CHIP_TEXT_SP)
        setPadding(dp(6f), dp(2f), dp(6f), dp(2f))
    }
    private val bar = SkShareBar(context) { listener?.onState(it) }
    private val row = LinearLayout(context).apply {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    private val countText = TextView(context).apply {
        maxLines = 1
        setPadding(dp(6f), 0, dp(4f), 0)
    }
    private val tokens = LinearLayout(context).apply {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    private val tokenScroll = HorizontalScrollView(context).apply {
        isHorizontalScrollBarEnabled = false
        addView(
            tokens,
            ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )
    }.keepInside()
    private val clearAllPill = TextView(context).apply {
        setText(R.string.sk_filter_all)
        contentDescription = context.getString(R.string.sk_filter_clear_every)
        setOnClickListener { listener?.onClearAll() }
    }
    private val foldChevron = ImageView(context).apply {
        scaleType = ImageView.ScaleType.CENTER_INSIDE
    }
    private val badge = TextView(context).apply {
        gravity = Gravity.CENTER
        typeface = letters(context, true)
    }
    private val fold = FrameLayout(context).apply {
        addView(foldChevron)
        addView(badge)
        contentDescription = context.getString(R.string.sk_filter_fold_button)
        setOnClickListener { setOpen(!isOpen) }
        setOnLongClickListener {
            explain(
                context.getString(R.string.sk_filter_fold_button),
                context.getString(R.string.sk_filter_fold_help)
            )
            true
        }
    }
    private val lines = LinearLayout(context).apply { orientation = VERTICAL }
    private val linesScroll = SkBoundedScrollView(context).apply {
        isVerticalScrollBarEnabled = false
        addView(
            lines,
            ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )
    }
    private val sizePill = TextView(context).apply {
        setOnClickListener {
            isWide = !isWide
            SkFilterPrefs.setWide(screen, isWide)
            render()
        }
    }
    private val helpText = TextView(context).apply {
        setText(R.string.sk_filter_help_line)
        setPadding(dp(8f), 0, dp(8f), 0)
    }
    private val clearPill = TextView(context).apply {
        setText(R.string.sk_filter_clear)
        setOnClickListener { listener?.onClearAll() }
    }
    private val panel = LinearLayout(context).apply {
        orientation = VERTICAL
        addView(
            linesScroll,
            LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        )
        addView(
            LinearLayout(context).apply {
                orientation = HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                addView(sizePill)
                addView(helpText, LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                addView(clearPill)
            },
            LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                .apply { topMargin = dp(4f) }
        )
    }

    private val lineScrollers = HashMap<String, HorizontalScrollView>()
    private val lineChips = HashMap<String, ViewGroup>()

    init {
        orientation = VERTICAL
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            setLayerType(LAYER_TYPE_SOFTWARE, null)
        }
        // the dialog gives the sides their room
        setPadding(0, 0, 0, 0)
        addView(errorText)
        addView(bar, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        row.addView(countText)
        row.addView(
            tokenScroll,
            LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                leftMargin = dp(2f)
                rightMargin = dp(2f)
            }
        )
        row.addView(clearAllPill)
        row.addView(fold)
        addView(row, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        addView(
            panel,
            LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                .apply {
                    topMargin = dp(2f)
                    bottomMargin = dp(2f)
                }
        )
        setOnDragListener { _, event -> onDrag(event) }
        render()
    }

    fun setModel(model: SkFilterModel) {
        this.model = model
        // A chip in the hand is a view of the old model: redraw when it is let go.
        if (drag != null) {
            renderAfterDrag = true
            return
        }
        render()
    }

    fun setOpen(open: Boolean) {
        isOpen = open
        isScrolledAway = false
        SkFilterPrefs.setOpen(screen, open)
        if (open) {
            scrollToChosen = true
        }
        render()
        onFold?.invoke()
    }

    private fun applyRoom() {
        val wide = if (isWide) Math.round(resources.displayMetrics.heightPixels * 0.42f) else Int.MAX_VALUE
        linesScroll.maxHeight = minOf(mostRoom, wide)
        linesScroll.requestLayout()
    }

    /** Lets the open fold-under scroll away with the list and come back when it is scrolled up. */
    fun attachScrolling(list: RecyclerView) {
        list.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            private var travelled = 0

            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                if (dy > 0) {
                    travelled = maxOf(0, travelled) + dy
                    if (travelled > dp(24f)) {
                        setScrolledAway(true)
                    }
                } else if (dy < 0) {
                    travelled = minOf(0, travelled) + dy
                    if (travelled < -dp(12f) || !recyclerView.canScrollVertically(-1)) {
                        setScrolledAway(false)
                    }
                }
            }
        })
    }

    private fun setScrolledAway(away: Boolean) {
        if (isScrolledAway == away || drag != null) {
            return
        }
        isScrolledAway = away
        panel.isVisible = isOpen && !isScrolledAway
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        // A colour or measure changed on the UI page shows when the screen comes back.
        if (visibility == VISIBLE && drag == null) {
            render()
        }
    }

    // ------------------------------------------------------------------------ drawing

    private fun dp(value: Float): Int = Math.round(value * density)

    private fun measure(measure: SkFilterMeasure): Float = SkFilterPrefs.measure(measure) * density

    private val frameOn: Float
        get() = ShiroikumaPreferences.getFilterFrameOn() * density
    private val frameOff: Float
        get() = ShiroikumaPreferences.getFilterFrameOff() * density
    private val chipTextPx: Float
        get() = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_SP, CHIP_TEXT_SP, resources.displayMetrics
        )

    /** A chip's frame: thin when off; thick, in its colour, glowing when on. */
    private fun frame(@ColorInt ink: Int, on: Boolean): SkGlowFrame {
        val glow = measure(SkFilterMeasure.GLOW)
        val width = if (on) frameOn else frameOff
        return SkGlowFrame(ink, width, -1f, glow + (frameOn - width) / 2f, if (on) glow else 0f)
    }

    private fun setIcon(text: TextView, icon: SkIcons.Icon?, @ColorInt ink: Int, scale: Float = 1.15f) {
        if (icon == null) {
            return
        }
        val drawable = SkIcons.drawable(context, icon, ink, 20f)
        val size = Math.round(text.textSize * scale)
        drawable.setBounds(0, 0, size, size)
        text.setCompoundDrawablesRelative(drawable, null, null, null)
        text.compoundDrawablePadding = dp(5f)
    }

    /**
     * A chip: an icon, the label, a count where there is one. The background is the frame;
     * the padding leaves the glow its room, so lighting a chip never moves its neighbours.
     */
    private fun chip(
        label: CharSequence,
        icon: SkIcons.Icon?,
        @ColorInt ink: Int,
        count: Int,
        on: Boolean
    ): TextView = TextView(context).apply {
        val text = SpannableStringBuilder(label)
        if (count >= 0) {
            val start = text.length
            text.append("  │ ").append(count.toString())
            text.setSpan(
                StyleSpan(Typeface.BOLD), start + 4, text.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
        }
        this.text = text
        maxLines = 1
        setTextColor(ink)
        setTextSize(TypedValue.COMPLEX_UNIT_PX, chipTextPx)
        typeface = letters(context, on)
        gravity = Gravity.CENTER_VERTICAL
        setIcon(this, icon, ink)
        val glow = measure(SkFilterMeasure.GLOW)
        val pad = Math.round(glow + frameOn)
        setPadding(pad + dp(8f), 0, pad + dp(10f), 0)
        background = frame(ink, on)
        height = Math.round(measure(SkFilterMeasure.CHIP_HEIGHT) + 2 * glow)
        isSelected = on
    }

    /** One token of the row: icon and label, bold, in a thick frame of its colour, and a ✕. */
    private fun token(
        label: CharSequence,
        icon: SkIcons.Icon?,
        @ColorInt ink: Int,
        onRemove: () -> Unit,
        onHeld: () -> Unit
    ): View = LinearLayout(context).apply {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        val glow = measure(SkFilterMeasure.GLOW)
        val pad = Math.round(glow + frameOn)
        setPadding(pad + dp(8f), 0, pad + dp(2f), 0)
        background = frame(ink, true)
        minimumHeight = Math.round(measure(SkFilterMeasure.CHIP_HEIGHT) + 2 * glow)
        val text = TextView(context).apply {
            text = label
            maxLines = 1
            setTextColor(ink)
            setTextSize(TypedValue.COMPLEX_UNIT_PX, chipTextPx)
            typeface = letters(context, true)
            setIcon(this, icon, ink)
        }
        addView(text)
        val size = Math.round(chipTextPx * 1.6f)
        addView(
            ImageView(context).apply {
                setImageDrawable(SkIcons.drawable(context, SkIcons.Icon.CLOSE, ink, 24f))
                setPadding(dp(4f), dp(4f), dp(4f), dp(4f))
                contentDescription = context.getString(R.string.sk_filter_switch_off, label)
                setOnClickListener { onRemove() }
            },
            LayoutParams(size, size)
        )
        setOnClickListener { setOpen(true) }
        setOnLongClickListener {
            onHeld()
            true
        }
        layoutParams = rowItemParams()
    }

    private fun rowItemParams(): LayoutParams =
        LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            .apply { rightMargin = dp(1f) }

    /** A thin pill of the head itself: "✕ All", "⌄ All", "✕ Clear". */
    private fun stylePill(pill: TextView, icon: SkIcons.Icon?) {
        val base = SkRoles.get(context, SkRole.FILTER_BASE)
        pill.setTextColor(base)
        pill.setTextSize(TypedValue.COMPLEX_UNIT_PX, chipTextPx)
        pill.gravity = Gravity.CENTER_VERTICAL
        pill.maxLines = 1
        pill.setPadding(dp(8f), 0, dp(10f), 0)
        pill.height = Math.round(measure(SkFilterMeasure.CHIP_HEIGHT))
        pill.background = SkGlowFrame(base, frameOff, -1f, 0f, 0f)
        setIcon(pill, icon, base, 1.1f)
        pill.compoundDrawablePadding = dp(3f)
    }

    private fun render() {
        val model = model ?: SkFilterModel()
        val glow = measure(SkFilterMeasure.GLOW)
        val base = SkRoles.get(context, SkRole.FILTER_BASE)

        errorText.isVisible = model.error != null
        errorText.text = model.error
        errorText.setTextColor(SkRoles.get(context, SkRole.FILE_WARNING))

        // 2. The share bar: the states that have something, and the chosen one.
        val barStates = model.states.filter { it.count > 0 || it.id == model.chosenState }
        hasBar = barStates.isNotEmpty()
        bar.isVisible = hasBar && (!isLittle || isOpen)
        bar.setStates(barStates, model.chosenState)

        // 3. The row.
        if (model.found >= 0) {
            val text = SpannableStringBuilder(model.found.toString())
            text.setSpan(StyleSpan(Typeface.BOLD), 0, text.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            text.setSpan(
                ForegroundColorSpan(SkRoles.get(context, SkRole.FILTER_COUNT_FOUND)), 0, text.length,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
            if (model.total >= 0) {
                val start = text.length
                text.append(" / ").append(model.total.toString())
                if (model.isCounting) {
                    text.append("…")
                }
                text.setSpan(
                    ForegroundColorSpan(SkRoles.get(context, SkRole.FILTER_COUNT_TOTAL)), start, text.length,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
                )
            }
            countText.text = text
        }
        countText.isVisible = model.found >= 0
        countText.setTextSize(TypedValue.COMPLEX_UNIT_PX, chipTextPx * 1.05f)
        renderTokens(model)
        val on = model.onCount()
        stylePill(clearAllPill, SkIcons.Icon.CLOSE)
        clearAllPill.isVisible = on >= 2
        val round = Math.round(ROUND_BUTTON_DP * density + 2 * glow)
        fold.layoutParams = LayoutParams(round, round)
        foldChevron.setImageDrawable(
            SkIcons.drawable(context, if (isOpen) SkIcons.Icon.UP else SkIcons.Icon.DOWN, base, 24f)
        )
        foldChevron.layoutParams = FrameLayout.LayoutParams(round, round)
        foldChevron.background = frame(base, isOpen)
        val badgeSize = Math.round(measure(SkFilterMeasure.BADGE))
        badge.minWidth = badgeSize
        badge.layoutParams = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, badgeSize, Gravity.TOP or Gravity.END
        )
        badge.setPadding(dp(3f), 0, dp(3f), 0)
        badge.text = on.toString()
        badge.setTextSize(TypedValue.COMPLEX_UNIT_PX, badgeSize * 0.62f)
        badge.setTextColor(SkRoles.get(context, SkRole.FILTER_BADGE_TEXT))
        // The one filled thing of the look: a number on a disc.
        badge.background = GradientDrawable().apply {
            cornerRadius = badgeSize / 2f
            setColor(SkRoles.get(context, SkRole.FILTER_BADGE_GROUND))
        }
        badge.isVisible = on > 0

        // 4. The fold-under.
        panel.isVisible = isOpen && !isScrolledAway
        setPanelDropMark(false)
        panel.setPadding(dp(8f), dp(8f), dp(8f), dp(6f))
        applyRoom()
        if (isOpen) {
            renderLines(model)
        }
        sizePill.setText(if (isWide) R.string.sk_filter_less else R.string.sk_filter_all)
        stylePill(sizePill, if (isWide) SkIcons.Icon.UP else SkIcons.Icon.DOWN)
        helpText.setTextColor(SkRoles.get(context, SkRole.FILTER_HELP))
        helpText.setTextSize(TypedValue.COMPLEX_UNIT_PX, chipTextPx * 0.85f)
        stylePill(clearPill, SkIcons.Icon.CLOSE)
    }

    private fun renderTokens(model: SkFilterModel) {
        val scrollX = tokenScroll.scrollX
        tokens.removeAllViews()
        // The chosen state first (never "All"), then the chips that are on.
        model.state(model.chosenState)?.let { state ->
            tokens.addView(
                token(state.label, state.icon, state.color, { listener?.onState(null) }) {
                    explain(state.label, context.getString(R.string.sk_filter_state_help, state.label))
                }
            )
        }
        for (group in orderedGroups(model)) {
            for (chip in orderedChips(group)) {
                if (chip.on) {
                    tokens.addView(
                        token(chip.label, chip.icon, chip.color, { listener?.onChip(group, chip) }) {
                            held(chip)
                        }
                    )
                }
            }
        }
        if (tokens.childCount == 0) {
            // Nothing is on: the pinned filters, as thin chips; a tap switches one on.
            for (pin in SkFilterPrefs.pins(screen)) {
                val cut = pin.indexOf(SkFilterPrefs.PIN_SEPARATOR)
                if (cut <= 0) {
                    continue
                }
                val groupId = pin.substring(0, cut)
                val chipId = pin.substring(cut + 1)
                val view = if (groupId == GROUP_STATE) {
                    val state = model.state(chipId) ?: continue
                    chip(state.label, state.icon, state.color, -1, false).apply {
                        setOnClickListener { listener?.onState(state.id) }
                    }
                } else {
                    val group = model.group(groupId) ?: continue
                    val chip = group.chips.firstOrNull { it.id == chipId } ?: continue
                    chip(chip.label, chip.icon, chip.color, -1, false).apply {
                        setOnClickListener { listener?.onChip(group, chip) }
                    }
                }
                view.setTag(R.id.sk_filter_tag_pin, pin)
                view.setOnLongClickListener { startDrag(it, Drag(KIND_PIN, "", pin, it, false, true)) }
                tokens.addView(view, rowItemParams())
            }
        }
        if (tokens.childCount == 0) {
            tokens.addView(
                TextView(context).apply {
                    setText(R.string.sk_filter_nothing_on)
                    setTextColor(SkRoles.get(context, SkRole.FILTER_HELP))
                    setTextSize(TypedValue.COMPLEX_UNIT_PX, chipTextPx * 0.9f)
                    setPadding(dp(8f), dp(8f), dp(8f), dp(8f))
                }
            )
        }
        if (scrollX > 0) {
            tokenScroll.post { tokenScroll.scrollTo(scrollX, 0) }
        }
    }

    /** The groups in the order 白い熊 dragged them into. */
    private fun orderedGroups(model: SkFilterModel): List<SkFilterModel.Group> {
        val ordered = ArrayList<SkFilterModel.Group>()
        for (id in SkFilterPrefs.groupOrder(screen)) {
            model.group(id)?.let { if (it !in ordered) ordered += it }
        }
        model.groups.forEach { if (it !in ordered) ordered += it }
        return ordered
    }

    /** The movable chips of a group in 白い熊's order; the others as the screen gives them. */
    private fun orderedChips(group: SkFilterModel.Group): List<SkFilterModel.Chip> {
        val order = SkFilterPrefs.chipOrder(screen, group.id)
        if (order.isEmpty()) {
            return group.chips
        }
        val moved = ArrayList<SkFilterModel.Chip>()
        for (id in order) {
            group.chips.firstOrNull { it.id == id && it.movable }?.let { if (it !in moved) moved += it }
        }
        return group.chips.filter { !it.movable } + moved +
            group.chips.filter { it.movable && it !in moved }
    }

    private fun renderLines(model: SkFilterModel) {
        val scrolls = lineScrollers.mapValues { it.value.scrollX }
        lines.removeAllViews()
        lineScrollers.clear()
        lineChips.clear()
        if (model.states.isNotEmpty()) {
            val ink = if (model.allColor != 0) model.allColor else SkRoles.get(context, SkRole.FILTER_BASE)
            val chips = ArrayList<View>()
            val allLabel = context.getString(R.string.sk_filter_all)
            chips += chip(
                allLabel, SkIcons.Icon.LAYERS, ink, model.statesTotal(),
                model.chosenState == null
            ).apply {
                setOnClickListener { listener?.onState(null) }
                setOnLongClickListener {
                    explain(allLabel, context.getString(R.string.sk_filter_all_help))
                    true
                }
            }
            val order = SkFilterPrefs.chipOrder(screen, GROUP_STATE)
            val states = ArrayList<SkFilterModel.State>()
            order.forEach { id -> model.state(id)?.let { if (it !in states) states += it } }
            model.states.forEach { if (it !in states) states += it }
            for (state in states) {
                chips += chip(
                    state.label, state.icon, state.color, state.count, state.id == model.chosenState
                ).apply {
                    setOnClickListener {
                        listener?.onState(if (state.id == model.chosenState) null else state.id)
                    }
                    setTag(R.id.sk_filter_tag_chip, state.id)
                    setOnLongClickListener {
                        startDrag(it, Drag(KIND_CHIP, GROUP_STATE, state.id, it, true, true))
                    }
                }
            }
            addLine(GROUP_STATE, model.stateLabel, model.stateIcon, ink, chips, false, scrolls)
        }
        for (group in orderedGroups(model)) {
            val chips = ArrayList<View>()
            for (chip in orderedChips(group)) {
                chips += chip(chip.label, chip.icon, chip.color, chip.count, chip.on).apply {
                    setOnClickListener { listener?.onChip(group, chip) }
                    setTag(R.id.sk_filter_tag_chip, chip.id)
                    setOnLongClickListener {
                        if (chip.movable || chip.pinnable) {
                            startDrag(
                                it, Drag(KIND_CHIP, group.id, chip.id, it, chip.movable, chip.pinnable)
                            )
                        } else {
                            held(chip)
                            true
                        }
                    }
                }
            }
            addLine(group.id, group.label, group.icon, group.color, chips, true, scrolls)
        }
        if (scrollToChosen) {
            scrollToChosen = false
            post {
                for ((id, box) in lineChips) {
                    val scroller = lineScrollers[id] ?: continue
                    for (index in 0 until box.childCount) {
                        val view = box.getChildAt(index)
                        if (view.isSelected) {
                            scroller.smoothScrollTo(maxOf(0, view.left - dp(24f)), 0)
                            break
                        }
                    }
                }
            }
        }
    }

    private fun addLine(
        id: String,
        label: CharSequence,
        icon: SkIcons.Icon?,
        @ColorInt ink: Int,
        chips: List<View>,
        movable: Boolean,
        scrolls: Map<String, Int>
    ) {
        val heading = TextView(context).apply {
            text = label
            setTextColor(ink)
            typeface = letters(context, true)
            setTextSize(TypedValue.COMPLEX_UNIT_PX, chipTextPx)
            gravity = Gravity.CENTER_VERTICAL
            maxLines = 2
            setIcon(this, icon, ink)
            setTag(R.id.sk_filter_tag_group, id)
        }
        val line = LinearLayout(context).apply { setTag(R.id.sk_filter_tag_group, id) }
        if (movable) {
            heading.setOnLongClickListener { startDrag(it, Drag(KIND_LINE, id, "", line, true, false)) }
        } else {
            heading.setOnLongClickListener {
                explain(label, context.getString(R.string.sk_filter_group_fixed_help, label))
                true
            }
        }
        val box: ViewGroup
        if (isWide) {
            line.orientation = VERTICAL
            line.addView(
                heading,
                LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            )
            box = SkFlowLayout(context, dp(1f))
            chips.forEach { box.addView(it) }
            line.addView(
                box,
                LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            )
        } else {
            line.orientation = HORIZONTAL
            line.gravity = Gravity.CENTER_VERTICAL
            line.addView(heading, LayoutParams(dp(84f), ViewGroup.LayoutParams.WRAP_CONTENT))
            box = LinearLayout(context).apply {
                orientation = HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            chips.forEach { box.addView(it, rowItemParams()) }
            val scroller = HorizontalScrollView(context).apply {
                isHorizontalScrollBarEnabled = false
                addView(box)
            }.keepInside()
            line.addView(scroller, LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            lineScrollers[id] = scroller
            scrolls[id]?.takeIf { it > 0 }?.let { x -> scroller.post { scroller.scrollTo(x, 0) } }
        }
        lineChips[id] = box
        lines.addView(
            line,
            LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                .apply { bottomMargin = if (isWide) dp(4f) else 0 }
        )
    }

    // -------------------------------------------------------------- held: what it does

    private fun held(chip: SkFilterModel.Chip) {
        explain(chip.label, chip.help ?: context.getString(R.string.sk_filter_chip_help, chip.label))
    }

    private fun explain(title: CharSequence, what: CharSequence) {
        val activity = activityOf(context) ?: return
        AlertDialog.Builder(activity)
            .setTitle(title)
            .setMessage(
                SpannableStringBuilder(what).append("\n\n")
                    .append(context.getString(R.string.sk_filter_drag_help))
            )
            .setPositiveButton(R.string.close, null)
            .showDressed()
    }

    private fun activityOf(context: Context): Activity? {
        var current: Context? = context
        while (current is ContextWrapper) {
            if (current is Activity) {
                return current
            }
            current = current.baseContext
        }
        return null
    }

    // ------------------------------------------------------------------------ dragging

    private class Drag(
        val kind: Int,
        val group: String,
        /** The chip's id; for a pin, the whole pin. */
        val chip: String,
        val view: View,
        val movable: Boolean,
        val pinnable: Boolean
    ) {
        var startX = Float.NaN
        var startY = Float.NaN
        var moved = false
        var overRow = false
        var overPanel = false
    }

    private var drag: Drag? = null

    private fun startDrag(view: View, newDrag: Drag): Boolean {
        drag = newDrag
        // The tick that says "ready to move".
        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        val data = ClipData.newPlainText("filter", "")
        val shadow = DragShadowBuilder(view)
        val started = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            view.startDragAndDrop(data, shadow, newDrag, 0)
        } else {
            @Suppress("DEPRECATION")
            view.startDrag(data, shadow, newDrag, 0)
        }
        if (!started) {
            drag = null
            heldFromDrag(newDrag)
        }
        return true
    }

    private fun rectOf(view: View): Rect {
        val rect = Rect()
        view.getDrawingRect(rect)
        offsetDescendantRectToMyCoords(view, rect)
        return rect
    }

    private fun onDrag(event: DragEvent): Boolean {
        val drag = drag
        if (drag == null || event.localState !== drag) {
            return false
        }
        when (event.action) {
            DragEvent.ACTION_DRAG_LOCATION -> {
                if (drag.startX.isNaN()) {
                    drag.startX = event.x
                    drag.startY = event.y
                }
                val slop = ViewConfiguration.get(context).scaledTouchSlop * 2
                if (!drag.moved &&
                    Math.hypot((event.x - drag.startX).toDouble(), (event.y - drag.startY).toDouble()) > slop) {
                    drag.moved = true
                    drag.view.alpha = 0.35f
                }
                if (drag.moved) {
                    track(drag, event.x, event.y)
                }
            }
            DragEvent.ACTION_DROP -> if (drag.moved) {
                commit(drag)
            }
            DragEvent.ACTION_DRAG_ENDED -> {
                drag.view.alpha = 1f
                this.drag = null
                row.background = null
                if (!drag.moved) {
                    heldFromDrag(drag)
                    if (renderAfterDrag) {
                        render()
                    }
                } else {
                    render()
                }
                renderAfterDrag = false
            }
        }
        return true
    }

    // Held and let go: it says what it does.
    private fun heldFromDrag(drag: Drag) {
        val model = model ?: return
        if (drag.kind == KIND_LINE) {
            model.group(drag.group)?.let {
                explain(it.label, context.getString(R.string.sk_filter_group_help, it.label))
            }
            return
        }
        var groupId = drag.group
        var chipId = drag.chip
        if (drag.kind == KIND_PIN) {
            val cut = drag.chip.indexOf(SkFilterPrefs.PIN_SEPARATOR)
            groupId = drag.chip.substring(0, cut)
            chipId = drag.chip.substring(cut + 1)
        }
        if (groupId == GROUP_STATE) {
            model.state(chipId)?.let {
                explain(it.label, context.getString(R.string.sk_filter_state_help, it.label))
            }
            return
        }
        model.group(groupId)?.chips?.firstOrNull { it.id == chipId }?.let { held(it) }
    }

    private fun track(drag: Drag, x: Float, y: Float) {
        val rowRect = rectOf(row)
        val panelRect = if (panel.isVisible) rectOf(panel) else Rect()
        val overRow = rowRect.contains(x.toInt(), y.toInt())
        when (drag.kind) {
            KIND_CHIP -> {
                drag.overRow = overRow && drag.pinnable
                setRowDropMark(drag.overRow)
                val box = lineChips[drag.group]
                if (box != null && !overRow && drag.movable) {
                    val boxRect = rectOf(box)
                    // A line one finger high is hard to stay in: take a band around it.
                    if (y >= boxRect.top - dp(6f) && y <= boxRect.bottom + dp(6f)) {
                        moveWithin(box, drag.view, x, y, isWide)
                        autoScroll(lineScrollers[drag.group], x)
                    }
                }
            }
            KIND_PIN -> {
                drag.overPanel = panelRect.contains(x.toInt(), y.toInt()) ||
                    (!overRow && y > rowRect.bottom)
                setPanelDropMark(drag.overPanel)
                if (overRow) {
                    moveWithin(tokens, drag.view, x, y, false)
                    autoScroll(tokenScroll, x)
                }
            }
            KIND_LINE -> {
                for (index in 0 until lines.childCount) {
                    val line = lines.getChildAt(index)
                    if (line === drag.view || line.getTag(R.id.sk_filter_tag_group) == GROUP_STATE) {
                        continue
                    }
                    val lineRect = rectOf(line)
                    if (y >= lineRect.top && y <= lineRect.bottom) {
                        lines.removeView(drag.view)
                        lines.addView(drag.view, index)
                        break
                    }
                }
            }
        }
    }

    /** Moves the carried view to the place under the finger; the others make room. */
    private fun moveWithin(box: ViewGroup, carried: View, x: Float, y: Float, twoDimensional: Boolean) {
        if (box.indexOfChild(carried) < 0) {
            return
        }
        for (index in 0 until box.childCount) {
            val view = box.getChildAt(index)
            // A fixed chip ("All") keeps its place.
            if (view === carried || (view.getTag(R.id.sk_filter_tag_chip) == null &&
                    view.getTag(R.id.sk_filter_tag_pin) == null)) {
                continue
            }
            val rect = rectOf(view)
            val hit = if (twoDimensional) {
                rect.contains(x.toInt(), y.toInt())
            } else {
                x >= rect.left && x <= rect.right
            }
            if (hit) {
                val params = carried.layoutParams
                box.removeView(carried)
                box.addView(carried, index, params)
                return
            }
        }
    }

    private fun autoScroll(scroller: HorizontalScrollView?, x: Float) {
        scroller ?: return
        val rect = rectOf(scroller)
        if (x < rect.left + dp(28f)) {
            scroller.scrollBy(-dp(10f), 0)
        } else if (x > rect.right - dp(28f)) {
            scroller.scrollBy(dp(10f), 0)
        }
    }

    // The broken frame that says "let go here".
    private fun setRowDropMark(on: Boolean) {
        row.background = if (on) {
            SkGlowFrame(
                SkRoles.get(context, SkRole.FILTER_DROP_MARK), frameOff, -1f, density, 0f, dashed = true
            )
        } else {
            null
        }
    }

    private fun setPanelDropMark(on: Boolean) {
        val ground = SkRoles.get(context, SkRole.FILTER_PANEL_GROUND)
        panel.background = if (on) {
            SkGlowFrame(
                SkRoles.get(context, SkRole.FILTER_DROP_MARK), frameOn, PANEL_RADIUS_DP * density, 0f, 0f,
                ground, true
            )
        } else {
            SkGlowFrame(
                SkRoles.get(context, SkRole.FILTER_PANEL_FRAME), frameOff, PANEL_RADIUS_DP * density, 0f,
                0f, ground
            )
        }
    }

    private fun commit(drag: Drag) {
        setRowDropMark(false)
        setPanelDropMark(false)
        when (drag.kind) {
            KIND_CHIP -> {
                if (drag.overRow) {
                    val pin = SkFilterPrefs.pin(drag.group, drag.chip)
                    val pins = SkFilterPrefs.pins(screen)
                    if (pin !in pins) {
                        SkFilterPrefs.setPins(screen, pins + pin)
                    }
                    return
                }
                val box = lineChips[drag.group]
                if (box == null || !drag.movable) {
                    return
                }
                SkFilterPrefs.setChipOrder(screen, drag.group, tagsOf(box, R.id.sk_filter_tag_chip))
            }
            KIND_PIN -> {
                val pins = SkFilterPrefs.pins(screen)
                if (drag.overPanel) {
                    SkFilterPrefs.setPins(screen, pins - drag.chip)
                    return
                }
                val order = tagsOf(tokens, R.id.sk_filter_tag_pin)
                // Pins that are not on view now keep their place at the end.
                SkFilterPrefs.setPins(screen, order + pins.filter { it !in order })
            }
            KIND_LINE -> SkFilterPrefs.setGroupOrder(
                screen, tagsOf(lines, R.id.sk_filter_tag_group).filter { it != GROUP_STATE }
            )
        }
    }

    private fun tagsOf(box: ViewGroup, key: Int): List<String> {
        val tags = ArrayList<String>()
        for (index in 0 until box.childCount) {
            (box.getChildAt(index).getTag(key) as? String)?.let { tags += it }
        }
        return tags
    }

    companion object {
        /** The id of the line of states, as pins and the chip order name it. */
        const val GROUP_STATE = "state"

        private const val KIND_CHIP = 0
        private const val KIND_PIN = 1
        private const val KIND_LINE = 2
    }
}
