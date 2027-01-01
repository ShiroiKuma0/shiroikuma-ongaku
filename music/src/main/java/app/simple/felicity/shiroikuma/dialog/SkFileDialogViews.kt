package app.simple.felicity.shiroikuma.dialog

import app.simple.felicity.decorations.typeface.TypeFace
import app.simple.felicity.decorations.typeface.TypeFaceTextView
import app.simple.felicity.preferences.AppearancePreferences
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.content.res.ColorStateList
import android.os.Build
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.widget.AppCompatEditText
import androidx.appcompat.widget.AppCompatImageView
import androidx.appcompat.widget.AppCompatTextView
import androidx.core.view.ViewCompat
import androidx.core.widget.TextViewCompat
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ExecutorService
import app.simple.felicity.R

// Fork (白い熊 音楽): the pieces the file dialog (SkFileDialogActivity) is built of: words, pills, the list in its five looks,
// the grip. Every measure is the theme's ("File dialog - one for every disk operation"); none is made larger here.

internal const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT
internal const val FILL = ViewGroup.LayoutParams.MATCH_PARENT

internal fun View.dp(value: Float): Int = SkPills.dp(context, value)
internal fun View.ink(role: SkRole): Int = SkRoles.get(context, role)

/** A line of text. [line] is its height in sp, where the look asks for one. */
internal fun words(context: Context, size: Float, role: SkRole, text: CharSequence = "", bold: Boolean = false, most: Int = 0, cut: TextUtils.TruncateAt? = TextUtils.TruncateAt.END, line: Float = 0f): AppCompatTextView =
    AppCompatTextView(context).apply {
        setTextSize(TypedValue.COMPLEX_UNIT_SP, size)
        setTextColor(SkRoles.get(context, role))
        typeface = letters(context, bold)
        // a word cut at its beginning or in its middle has to be a single line
        if (most == 1) setSingleLine() else if (most > 0) maxLines = most
        if (most > 0) ellipsize = cut
        if (line > 0) {
            includeFontPadding = false
            // Japanese letters must not make a line higher than Latin ones
            if (Build.VERSION.SDK_INT >= 28) isFallbackLineSpacing = false
            TextViewCompat.setLineHeight(this, Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, line, resources.displayMetrics)))
        }
        this.text = text
    }

/** The app's own font, in the two weights the dialogs use. */
internal fun letters(context: Context, bold: Boolean): Typeface =
    TypeFace.getTypeFace(AppearancePreferences.getAppFont(), if (bold) TypeFaceTextView.BOLD else TypeFaceTextView.REGULAR, context)

/** A text view in the app's font, for what sets its own size and colour. */
internal fun plainText(context: Context): TextView = TextView(context).apply { typeface = letters(context, false) }

internal fun picture(context: Context, icon: SkIcons.Icon, color: Int, size: Float): AppCompatImageView =
    AppCompatImageView(context).apply { setImageDrawable(SkIcons.drawable(context, icon, color, size)) }

internal fun row(context: Context): LinearLayout = LinearLayout(context).apply {
    orientation = LinearLayout.HORIZONTAL
    gravity = Gravity.CENTER_VERTICAL
}

internal fun column(context: Context): LinearLayout = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }

internal fun lp(width: Int, height: Int, weight: Float = 0f, start: Int = 0, top: Int = 0, end: Int = 0, bottom: Int = 0): LinearLayout.LayoutParams =
    LinearLayout.LayoutParams(width, height, weight).apply {
        marginStart = start
        topMargin = top
        marginEnd = end
        bottomMargin = bottom
    }

internal fun View.shown(on: Boolean) {
    val to = if (on) View.VISIBLE else View.GONE
    if (visibility != to) visibility = to
}

internal fun View.rounded(radius: Float) {
    outlineProvider = object : ViewOutlineProvider() {
        override fun getOutline(view: View, outline: Outline) = outline.setRoundRect(0, 0, view.width, view.height, dp(radius).toFloat())
    }
    clipToOutline = true
}

/** Something round to tap: a tool of the list, a cross. */
@SuppressLint("ViewConstructor")
internal class RoundTap(context: Context, box: Float, private val icon: Float, tap: () -> Unit) : AppCompatImageView(context) {
    init {
        scaleType = ScaleType.CENTER
        background = SkPills.ring(context, 0f, Color.TRANSPARENT, Color.TRANSPARENT)
        minimumWidth = dp(box)
        minimumHeight = dp(box)
        setOnClickListener { tap() }
    }

    fun show(what: SkIcons.Icon, says: Int) {
        setImageDrawable(SkIcons.drawable(context, what, ink(SkRole.FILE_TOOL), icon))
        contentDescription = context.getString(says)
    }
}

/** A pill with an icon in a colour of its own: the actions of the dialog. */
@SuppressLint("ViewConstructor")
internal class Pill(context: Context, private val main: Boolean, size: Float) : AppCompatTextView(context) {
    init {
        setTextSize(TypedValue.COMPLEX_UNIT_SP, size)
        setTextColor(ink(SkRole.BUTTON_TEXT))
        typeface = letters(context, main)
        gravity = Gravity.CENTER_VERTICAL
        setSingleLine()
        ellipsize = TextUtils.TruncateAt.END
        background = SkPills.frame(context, main, ink(SkRole.BUTTON_FRAME))
        setPaddingRelative(dp(18f), dp(9f), dp(18f), dp(9f))
        compoundDrawablePadding = dp(8f)
    }

    fun icon(icon: SkIcons.Icon, color: Int): Pill {
        val drawable = SkIcons.drawable(context, icon, color, 20f)
        val size = SkIcons.labelSize(this)
        drawable.setBounds(0, 0, size, size)
        setCompoundDrawablesRelative(drawable, null, null, null)
        return this
    }

    fun can(on: Boolean) {
        isEnabled = on
        alpha = if (on) 1f else 0.38f
    }
}

/** A small pill of the search: outlined, thick while it is [on]. What stands in it is added by the caller. */
internal fun small(context: Context, on: Boolean, frame: Int, tap: () -> Unit): LinearLayout = row(context).apply {
    background = SkPills.frame(context, on, frame)
    minimumHeight = dp(34f)
    setPaddingRelative(dp(11f), dp(5f), dp(11f), dp(5f))
    isSelected = on
    setOnClickListener { tap() }
}

/** A field in the look of the theme, for the small dialogs. */
internal fun field(context: Context, hint: Int, text: String): AppCompatEditText = AppCompatEditText(context).apply {
    setSingleLine()
    setHint(hint)
    setText(text)
    setSelection(text.length)
    bare(this)
    background = SkPills.panel(context, SkPills.REGULAR_DP, 14f, ink(SkRole.FIELD_LINE), Color.TRANSPARENT)
    setPaddingRelative(dp(12f), dp(11f), dp(12f), dp(11f))
}

/** Only the letters and the cursor of a field; its frame is drawn around it. */
internal fun bare(field: AppCompatEditText) {
    field.background = null
    field.typeface = letters(field.context, false)
    field.setPadding(0, 0, 0, 0)
    field.setTextColor(field.ink(SkRole.FIELD_TEXT))
    field.setHintTextColor(field.ink(SkRole.NOTE))
    field.highlightColor = field.ink(SkRole.TEXT_SELECTION)
    if (Build.VERSION.SDK_INT >= 29) field.textCursorDrawable = GradientDrawable().apply {
        setColor(field.ink(SkRole.FIELD_LINE))
        setSize(field.dp(2f), 0)
    }
}

/** The two pills at the bottom right: beside each other 12 dp apart, or, too wide for that, under each other 8 dp apart. */
internal class Foot(context: Context) : ViewGroup(context) {
    private var stacked = false

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        val width = MeasureSpec.getSize(widthSpec)
        var wide = 0
        var high = 0
        var tall = 0
        for (i in 0 until childCount) {
            val c = getChildAt(i)
            c.measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.AT_MOST), MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED))
            wide += c.measuredWidth + if (i > 0) dp(12f) else 0
            high += c.measuredHeight + if (i > 0) dp(8f) else 0
            tall = maxOf(tall, c.measuredHeight)
        }
        stacked = wide > width
        setMeasuredDimension(width, if (stacked) high else tall)
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val width = r - l
        val rtl = layoutDirection == LAYOUT_DIRECTION_RTL
        var from = width
        var top = 0
        for (i in (if (stacked) (0 until childCount).toList() else (0 until childCount).reversed().toList())) {
            val c = getChildAt(i)
            val end = if (stacked) width else from
            val left = if (rtl) width - end else end - c.measuredWidth
            c.layout(left, top, left + c.measuredWidth, top + c.measuredHeight)
            if (stacked) top += c.measuredHeight + dp(8f) else from -= c.measuredWidth + dp(12f)
        }
    }
}

/** How full a storage is, as a bar. */
internal class RoomBar(context: Context) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    var part = 0f
        set(value) { field = value; invalidate() }
    var low = false
        set(value) { field = value; invalidate() }

    override fun onDraw(canvas: Canvas) {
        val r = height / 2f
        paint.color = ink(SkRole.FILE_ROOM_TRACK)
        canvas.drawRoundRect(0f, 0f, width.toFloat(), height.toFloat(), r, r, paint)
        if (part <= 0) return
        paint.color = ink(if (low) SkRole.FILE_WARNING else SkRole.FILE_ROOM)
        canvas.drawRoundRect(0f, 0f, maxOf(height.toFloat(), width * part.coerceAtMost(1f)), height.toFloat(), r, r, paint)
    }
}

/** The icon of a file, by what its name ends in. */
internal fun fileIcon(name: String): SkIcons.Icon = when (val ending = SkFiles.ending(name)) {
    "pdf" -> SkIcons.Icon.PDF
    "ttf", "otf", "ttc" -> SkIcons.Icon.FONT
    "txt", "md", "org", "json", "xml", "html", "htm", "csv", "tsv", "yaml", "yml", "ini", "conf", "srt" -> SkIcons.Icon.DOCUMENT
    else -> when {
        ending in SkFoundKind.PICTURES.endings -> SkIcons.Icon.IMAGE
        ending in SkFoundKind.VIDEOS.endings -> SkIcons.Icon.VIDEO
        ending in SkFoundKind.AUDIO.endings -> SkIcons.Icon.SOUND
        ending in SkFoundKind.APPS.endings -> SkIcons.Icon.APP
        ending in SkFoundKind.ARCHIVES.endings -> SkIcons.Icon.ARCHIVE
        else -> SkIcons.Icon.FILE
    }
}

/** An entry as the open form takes it: what a tap does (null: nothing), whether it is marked, whether it stands in full colour. */
internal class Stand(val tap: (() -> Unit)?, val marked: Boolean, val bright: Boolean)

/** A frame that draws the thin line between two entries: under itself, and beside itself where another column follows. */
private class Lined(context: Context) : FrameLayout(context) {
    private val line = Paint().apply { color = ink(SkRole.FILE_ROW_LINE) }
    var lines = true
    var beside = false

    override fun dispatchDraw(canvas: Canvas) {
        super.dispatchDraw(canvas)
        if (!lines) return
        val thick = dp(1f)
        canvas.drawRect(0f, (height - thick).toFloat(), width.toFloat(), height.toFloat(), line)
        if (beside) {
            val x = if (layoutDirection == LAYOUT_DIRECTION_RTL) 0 else width - thick
            canvas.drawRect(x.toFloat(), 0f, (x + thick).toFloat(), height.toFloat(), line)
        }
    }
}

/** The picture box of a tile: as high as its width and its shape say. */
private class TileBox(context: Context, private val shape: Float) : FrameLayout(context) {
    init { rounded(8f) }

    override fun onMeasure(widthSpec: Int, heightSpec: Int) =
        super.onMeasure(widthSpec, MeasureSpec.makeMeasureSpec(Math.round(MeasureSpec.getSize(widthSpec) / shape), MeasureSpec.EXACTLY))
}

/**
 * The list of the dialog: what lies in the open directory, or what a search found, by directory; in one of the five looks.
 */
internal class Entries(private val context: Context, private val pictures: ExecutorService, private val stand: (SkFiles.Entry) -> Stand) : RecyclerView.Adapter<Entries.Holder>() {
    /** A heading with how much was found in its directory, or an entry in its column. */
    private class Item(val heading: String?, val count: Int, val entry: SkFiles.Entry?, val at: Int, val row: Int)

    class Holder(view: View) : RecyclerView.ViewHolder(view) {
        lateinit var name: TextView
        lateinit var about: TextView
        lateinit var icon: ImageView
        var body: View? = null
        var entry: SkFiles.Entry? = null
    }

    private var items: List<Item> = emptyList()
    private var starts = IntArray(0)
    private var groups: List<Pair<String?, List<SkFiles.Entry>>> = emptyList()
    private var root = File("/")
    private var here = ""
    var look = SkFiles.Look.COLUMNS
        private set
    private var wide = false
    var columns = 1
        private set

    val rows: Int get() = starts.size

    fun startOf(row: Int): Int = starts.getOrElse(row) { 0 }

    fun rowOf(position: Int): Int = items.getOrNull(position)?.row ?: 0

    fun columnsFor(width: Int, look: SkFiles.Look): Int {
        val inDp = width / context.resources.displayMetrics.density
        return when (look) {
            SkFiles.Look.COLUMNS -> (inDp / 300f).toInt()
            SkFiles.Look.LIST, SkFiles.Look.COMPACT -> 1
            SkFiles.Look.TILES -> (inDp / 104f).toInt()
            SkFiles.Look.LARGE -> (inDp / 168f).toInt()
        }.coerceAtLeast(1)
    }

    @SuppressLint("NotifyDataSetChanged")
    fun show(root: File, here: String, groups: List<Pair<String?, List<SkFiles.Entry>>>, look: SkFiles.Look, columns: Int, wide: Boolean) {
        if (groups !== this.groups || columns != this.columns || root != this.root) {
            val all = ArrayList<Item>()
            val rows = ArrayList<Int>()
            for ((dir, of) in groups) {
                if (dir != null) {
                    rows += all.size
                    all += Item(dir, of.size, null, 0, rows.size - 1)
                }
                of.forEachIndexed { i, e ->
                    if (i % columns == 0) rows += all.size
                    all += Item(null, 0, e, i % columns, rows.size - 1)
                }
            }
            items = all
            starts = rows.toIntArray()
        }
        this.root = root
        this.here = here
        this.groups = groups
        this.look = look
        this.columns = columns
        this.wide = wide
        notifyDataSetChanged()
    }

    val spans = object : GridLayoutManager.SpanSizeLookup() {
        override fun getSpanSize(position: Int): Int = if (items.getOrNull(position)?.heading != null) columns else 1
        // known beforehand: the search of the usual lookup would walk the whole list
        override fun getSpanIndex(position: Int, spanCount: Int): Int = items.getOrNull(position)?.at?.coerceAtMost(spanCount - 1) ?: 0
    }

    override fun getItemCount(): Int = items.size

    override fun getItemViewType(position: Int): Int = if (items[position].heading != null) HEADING else look.ordinal

    override fun onCreateViewHolder(parent: ViewGroup, type: Int): Holder {
        val frame = Lined(context)
        frame.layoutParams = ViewGroup.LayoutParams(FILL, WRAP)
        val holder = Holder(frame)
        when (type) {
            HEADING -> {
                val line = row(context).apply { setPaddingRelative(dp(14f), dp(7f), dp(14f), dp(7f)) }
                holder.icon = picture(context, SkIcons.Icon.DIRECTORY, line.ink(SkRole.FILE_DIRECTORY), 20f)
                holder.name = words(context, 15f, SkRole.DIALOG_TEXT, bold = true, most = 1, cut = TextUtils.TruncateAt.START)
                holder.about = words(context, 14f, SkRole.NOTE, most = 1)
                line.addView(holder.icon)
                line.addView(holder.name, lp(0, WRAP, 1f, start = line.dp(10f)))
                line.addView(holder.about, lp(WRAP, WRAP, start = line.dp(8f)))
                ViewCompat.setAccessibilityHeading(holder.name, true)
                frame.addView(line, FrameLayout.LayoutParams(FILL, WRAP))
            }
            SkFiles.Look.TILES.ordinal, SkFiles.Look.LARGE.ordinal -> {
                val large = type == SkFiles.Look.LARGE.ordinal
                frame.lines = false
                frame.setPadding(frame.dp(1f), frame.dp(1f), frame.dp(1f), frame.dp(1f))
                val tile = column(context).apply {
                    gravity = Gravity.CENTER_HORIZONTAL
                    setPadding(dp(4f), dp(4f), dp(4f), dp(2f))
                }
                val box = TileBox(context, if (large) 4f / 3f else 5f / 4f)
                holder.icon = AppCompatImageView(context)
                box.addView(holder.icon, FrameLayout.LayoutParams(FILL, FILL))
                holder.name = words(context, 13f, SkRole.DIALOG_TEXT, most = 2, line = 15f).apply { gravity = Gravity.CENTER_HORIZONTAL }
                holder.about = words(context, 12f, SkRole.NOTE, most = 1, line = 14f)
                tile.addView(box, lp(FILL, WRAP))
                tile.addView(holder.name, lp(WRAP, WRAP, top = tile.dp(1f)))
                tile.addView(holder.about, lp(WRAP, WRAP))
                holder.about.shown(large)
                holder.body = tile
                frame.addView(tile, FrameLayout.LayoutParams(FILL, FILL))
            }
            SkFiles.Look.COMPACT.ordinal -> {
                frame.setPadding(frame.dp(4f), 0, frame.dp(4f), 0)
                val line = row(context).apply { setPaddingRelative(dp(8f), dp(1f), dp(8f), dp(1f)) }
                holder.icon = AppCompatImageView(context)
                holder.name = words(context, 14f, SkRole.DIALOG_TEXT, most = 1, cut = TextUtils.TruncateAt.MIDDLE, line = 17f)
                holder.about = words(context, 12f, SkRole.NOTE, most = 1, line = 16f)
                line.addView(holder.icon, lp(line.dp(16f), line.dp(16f)))
                line.addView(holder.name, lp(0, WRAP, 1f, start = line.dp(8f)))
                line.addView(holder.about, lp(WRAP, WRAP, start = line.dp(10f)))
                holder.body = line
                frame.addView(line, FrameLayout.LayoutParams(FILL, FILL))
            }
            else -> {
                frame.setPadding(frame.dp(4f), 0, frame.dp(4f), 0)
                val line = row(context).apply { setPaddingRelative(dp(10f), dp(3f), dp(10f), dp(3f)) }
                holder.icon = AppCompatImageView(context)
                val text = column(context)
                holder.name = words(context, 16f, SkRole.DIALOG_TEXT, most = 2, line = 19f)
                holder.about = words(context, 13f, SkRole.NOTE, most = 1, line = 15f)
                text.addView(holder.name, lp(FILL, WRAP))
                text.addView(holder.about, lp(FILL, WRAP))
                line.addView(holder.icon, lp(line.dp(24f), line.dp(24f)))
                line.addView(text, lp(0, WRAP, 1f, start = line.dp(12f)))
                holder.body = line
                frame.addView(line, FrameLayout.LayoutParams(FILL, FILL))
            }
        }
        return holder
    }

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val item = items[position]
        (holder.itemView as Lined).beside = item.heading == null && item.at < columns - 1
        holder.itemView.invalidate()
        if (item.heading != null) {
            holder.entry = null
            holder.name.text = if (item.heading.isEmpty()) here else "/ " + item.heading.replace("/", " / ")
            holder.about.text = item.count.toString()
            return
        }
        val e = item.entry!!
        holder.entry = e
        val s = stand(e)
        val ink = holder.itemView.ink(if (s.bright) SkRole.DIALOG_TEXT else SkRole.FILE_BACK)
        holder.name.text = e.name
        holder.name.setTextColor(ink)
        holder.about.text = when (look) {
            SkFiles.Look.COMPACT -> listOfNotNull(if (wide) stamp(e) else null, if (e.directory) null else SkFiles.size(e.size)).joinToString(" · ")
            SkFiles.Look.TILES -> ""
            SkFiles.Look.LARGE -> if (e.directory) stamp(e) else SkFiles.size(e.size)
            else -> if (e.directory) stamp(e) else stamp(e) + " · " + SkFiles.size(e.size)
        }
        if (look == SkFiles.Look.COMPACT) holder.about.shown(holder.about.text.isNotEmpty())
        val kind = if (e.directory) SkIcons.Icon.DIRECTORY else fileIcon(e.name)
        val color = if (e.directory) holder.itemView.ink(SkRole.FILE_DIRECTORY) else ink
        if (look == SkFiles.Look.TILES || look == SkFiles.Look.LARGE) tile(holder, e, s, kind, color)
        else holder.icon.setImageDrawable(SkIcons.drawable(context, kind, color, if (look == SkFiles.Look.COMPACT) 16f else 24f))
        val body = holder.body!!
        body.background = mark(s, if (look == SkFiles.Look.COMPACT) 2f else 3f)
        body.isSelected = s.marked
        val tap = s.tap
        if (tap != null) body.setOnClickListener { tap() } else {
            body.setOnClickListener(null)
            body.isClickable = false
        }
    }

    private fun mark(s: Stand, thick: Float): Drawable {
        val frame = SkPills.panel(context, if (s.marked) thick else 0f, 12f, SkRoles.get(context, SkRole.FILE_MARK), Color.TRANSPARENT)
        if (s.tap == null) return frame
        val mask = SkPills.panel(context, 0f, 12f, 0, Color.WHITE)
        return RippleDrawable(ColorStateList.valueOf(SkRoles.alpha(SkRoles.get(context, SkRole.ACCENT), 0.3f)), frame, mask)
    }

    private fun tile(holder: Holder, e: SkFiles.Entry, s: Stand, kind: SkIcons.Icon, color: Int) {
        fun show(picture: android.graphics.Bitmap) = holder.icon.run {
            scaleType = ImageView.ScaleType.CENTER_CROP
            scaleX = 1f
            scaleY = 1f
            imageAlpha = if (s.bright) 255 else 115
            setImageBitmap(picture)
        }
        val file = File(root, e.path)
        if (SkFilePictures.has(e)) SkFilePictures.kept(file, e)?.let { return show(it) }
        holder.icon.run {
            scaleType = ImageView.ScaleType.FIT_CENTER
            // an icon is drawn with a margin inside its square: it is enlarged by that margin
            val by = if (e.directory) 1.5f else 1.2f
            scaleX = by
            scaleY = by
            imageAlpha = 255
            setImageDrawable(SkIcons.large(context, kind, color, 24f, 1f))
        }
        if (!SkFilePictures.has(e) || pictures.isShutdown) return
        pictures.execute {
            // scrolled away before its turn came
            if (holder.entry === e) SkFilePictures.make(context.applicationContext, file, e)?.let { made -> holder.icon.post { if (holder.entry === e) show(made) } }
        }
    }

    override fun onViewRecycled(holder: Holder) {
        holder.entry = null
    }

    companion object {
        private const val HEADING = 100

        /** When an entry was changed, the same in every language. */
        fun stamp(e: SkFiles.Entry): String = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ROOT).format(Date(e.changed))
    }
}

/**
 * The grip of a list that does not fit, on a thin line at its right edge. Only the grip is dragged; every other touch goes
 * to the list. While it is held it follows the finger, and the list follows it - whatever the list shows meanwhile.
 */
@SuppressLint("ViewConstructor")
internal class Grip(context: Context, private val list: RecyclerView, private val entries: Entries) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val shape = RectF()
    private var held = false
    private var pulled = 0f
    private var last = 0f

    init {
        list.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) = invalidate()
        })
        list.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> invalidate() }
    }

    private val layout get() = list.layoutManager as GridLayoutManager

    /** How many rows are out of sight; none, and there is no grip. */
    private fun more(): Int {
        if (!list.canScrollVertically(1) && !list.canScrollVertically(-1)) return 0
        val first = layout.findFirstVisibleItemPosition()
        val end = layout.findLastVisibleItemPosition()
        if (first < 0 || end < 0) return 0
        return (entries.rows - (entries.rowOf(end) - entries.rowOf(first) + 1)).coerceAtLeast(1)
    }

    private fun part(more: Int): Float {
        if (!list.canScrollVertically(1)) return 1f
        val first = layout.findFirstVisibleItemPosition()
        val view = layout.findViewByPosition(first) ?: return 0f
        val gone = if (view.height == 0) 0f else (list.paddingTop - view.top).coerceAtLeast(0).toFloat() / view.height
        return ((entries.rowOf(first) + gone) / more).coerceIn(0f, 1f)
    }

    private val grip: Float get() = minOf(dp(72f).toFloat(), height / 3f)

    private fun top(): Float {
        val more = more()
        return (height - grip) * if (held) pulled else if (more == 0) 0f else part(more)
    }

    override fun onDraw(canvas: Canvas) {
        if (more() == 0 && !held) return
        val rtl = layoutDirection == LAYOUT_DIRECTION_RTL
        fun bar(from: Float, wide: Float, top: Float, bottom: Float) {
            val right = if (rtl) from + wide else width - from
            shape.set(right - wide, top, right, bottom)
            canvas.drawRoundRect(shape, wide / 2, wide / 2, paint)
        }
        val one = resources.displayMetrics.density
        paint.color = ink(SkRole.LIST_DIVIDER)
        bar(2.5f * one, 1.25f * one, 0f, height.toFloat())
        val top = top()
        paint.color = ink(SkRole.FILE_GRIP)
        bar(0f, (if (held) 8f else 6f) * one, top, top + grip)
        if (Build.VERSION.SDK_INT >= 29) systemGestureExclusionRects = listOf(Rect(0, top.toInt(), width, (top + grip).toInt()))
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                val more = more()
                val top = top()
                if (more == 0 || event.y < top - dp(10f) || event.y > top + grip + dp(10f)) return false
                parent.requestDisallowInterceptTouchEvent(true)
                list.stopScroll()
                pulled = part(more)
                held = true
                last = event.y
            }
            MotionEvent.ACTION_MOVE -> if (held) {
                pulled = (pulled + (event.y - last) / (height - grip).coerceAtLeast(1f)).coerceIn(0f, 1f)
                last = event.y
                val more = more()
                if (pulled >= 1f) list.scrollToPosition(entries.itemCount - 1)
                else if (more > 0) {
                    val to = pulled * more
                    val size = list.getChildAt(0)?.height ?: 0
                    layout.scrollToPositionWithOffset(entries.startOf(to.toInt()), -((to - to.toInt()) * size).toInt())
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> held = false
        }
        invalidate()
        return true
    }
}
