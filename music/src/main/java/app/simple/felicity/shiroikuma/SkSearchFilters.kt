package app.simple.felicity.shiroikuma

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.view.ViewConfiguration
import android.view.DragEvent
import android.graphics.drawable.Drawable
import android.graphics.RectF
import android.graphics.PixelFormat
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import androidx.annotation.StringRes
import androidx.appcompat.app.AlertDialog
import app.simple.felicity.R
import app.simple.felicity.constants.CommonPreferencesConstants
import app.simple.felicity.databinding.HeaderSearchBinding
import app.simple.felicity.decorations.typeface.TypeFaceTextView
import app.simple.felicity.dialogs.shiroikuma.SkDialogChrome
import app.simple.felicity.models.SearchResults
import app.simple.felicity.preferences.SearchPreferences
import app.simple.felicity.preferences.ShiroikumaPreferences
import kotlin.math.hypot

/**
 * Fork (白い熊 音楽): the head of the Search page after the black-yellow theme's filter rule.
 *
 * The count of what was found sits at the end of the search field, with a cross that clears
 * every filter while one is on and the three dots for the page's other actions. Under the
 * field is one row: only what is on, as tokens with a cross — or, while nothing is on, the
 * pinned kinds as thin chips — and at the right the round fold button with the number of
 * things that are on. The fold button opens the fold-under in place: one line of chips per
 * group, 「Show」 and 「Sort by」, in two sizes. Filtering is live; there is no dialog.
 *
 * A chosen chip has the thick frame, bold text and a soft glow, never a fill. A chip is
 * carried by holding it: within its group, up into the row to pin it, back down to unpin it.
 * Colours and measures are roles of the UI page's section 「Filters」.
 *
 * The filters themselves are upstream's: which kinds of result are searched
 * ([SearchPreferences]), and the order of the songs. With every kind on, nothing is narrowed.
 */
class SkSearchFilters(
        private val context: Context,
        private val header: HeaderSearchBinding,
        private val openUiPage: () -> Unit
) {

    private class Kind(val id: String, @StringRes val label: Int, val isOn: () -> Boolean, val setOn: (Boolean) -> Unit,
                       val count: (SearchResults) -> Int)

    private val kinds = listOf(
            Kind("k:songs", R.string.songs, { SearchPreferences.isSongsEnabled() }, { SearchPreferences.setSongsEnabled(it) }, { it.songs.size }),
            Kind("k:albums", R.string.albums, { SearchPreferences.isAlbumsEnabled() }, { SearchPreferences.setAlbumsEnabled(it) }, { it.albums.size }),
            Kind("k:artists", R.string.artists, { SearchPreferences.isArtistsEnabled() }, { SearchPreferences.setArtistsEnabled(it) }, { it.artists.size }),
            Kind("k:genres", R.string.genres, { SearchPreferences.isGenresEnabled() }, { SearchPreferences.setGenresEnabled(it) }, { it.genres.size }),
            Kind("k:composers", R.string.composers, { SearchPreferences.isComposersEnabled() }, { SearchPreferences.setComposersEnabled(it) }, { it.composers.size }),
            Kind("k:years", R.string.years, { SearchPreferences.isYearsEnabled() }, { SearchPreferences.setYearsEnabled(it) }, { it.years.size }))

    private val sorts = listOf(
            CommonPreferencesConstants.BY_TITLE to R.string.title,
            CommonPreferencesConstants.BY_ARTIST to R.string.artist,
            CommonPreferencesConstants.BY_ALBUM to R.string.album,
            CommonPreferencesConstants.BY_PATH to R.string.path,
            CommonPreferencesConstants.BY_DATE_ADDED to R.string.date_added,
            CommonPreferencesConstants.BY_DATE_MODIFIED to R.string.date_modified,
            CommonPreferencesConstants.BY_DURATION to R.string.duration,
            CommonPreferencesConstants.BY_YEAR to R.string.year,
            CommonPreferencesConstants.BY_TRACK_NUMBER to R.string.track_number,
            CommonPreferencesConstants.BY_COMPOSER to R.string.composer)

    private val density = context.resources.displayMetrics.density
    private fun dp(value: Float): Int = (value * density).toInt()

    private var results = SearchResults()

    private val count: TypeFaceTextView
    private val clearAll: ImageView
    private val rowChips: LinearLayout
    private val rowScroll: HorizontalScrollView
    private val fold: FoldButton
    private val panel: LinearLayout

    /** Where a carried chip may be let go. */
    private enum class Zone { ROW, SHOW, SORT, PANEL }

    /** A chip that is being carried: where it came from, and the gap that shows where it would land. */
    private class Drag(val id: String, val group: Zone, val fromRow: Boolean, val placeholder: View) {
        var startX = Float.NaN
        var startY = 0F
        var startZone: Zone? = null
        var moved = false
        var dropZone: Zone? = null
    }

    private var drag: Drag? = null
    private var renderWaits = false

    init {
        // Upstream's strip of chips goes; its shuffle, total time and list style move behind the dots.
        header.strip.visibility = View.GONE

        // The count, the clearing cross and the dots stand inside the field, at its end: they
        // are laid over the field's own ground, and the text keeps clear of them.
        val field = header.editText.parent as LinearLayout
        val tail = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        count = SkDialogChrome.text(context, "", 16F, TypeFaceTextView.BOLD, accent()).apply {
            setPadding(dp(8F), 0, dp(4F), 0)
        }
        tail.addView(count)
        clearAll = icon(R.drawable.ic_cross_16dp, 32F) { clear() }
        tail.addView(clearAll)
        tail.addView(icon(R.drawable.ic_more_vert, 36F) { showActions() })
        val tailParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            gravity = Gravity.CENTER_VERTICAL
        }
        field.addView(tail, field.indexOfChild(header.editText) + 1, tailParams)
        val ownPadding = header.editText.paddingEnd
        tail.addOnLayoutChangeListener { _, left, _, right, _, _, _, _, _ ->
            val width = right - left
            if (tailParams.marginStart != -width) {
                tailParams.marginStart = -width
                tail.layoutParams = tailParams
            }
            if (header.editText.paddingEnd != ownPadding + width) {
                header.editText.setPaddingRelative(header.editText.paddingStart, header.editText.paddingTop,
                                                   ownPadding + width, header.editText.paddingBottom)
            }
        }

        val root = header.root as LinearLayout
        val below = root.indexOfChild(header.strip)

        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(15F), dp(6F), dp(15F), 0)
        }
        rowChips = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        rowScroll = HorizontalScrollView(context).apply {
            isHorizontalScrollBarEnabled = false
            minimumHeight = dp(40F)
            addView(rowChips)
        }
        rowScroll.setOnDragListener { host, event -> onDrag(Zone.ROW, host, rowChips, event) }
        row.addView(rowScroll, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1F))
        fold = FoldButton(context).apply {
            setOnClickListener {
                ShiroikumaPreferences.setFilterFoldOpen(SCREEN, !ShiroikumaPreferences.isFilterFoldOpen(SCREEN))
                render()
            }
        }
        row.addView(fold, LinearLayout.LayoutParams(dp(40F), dp(40F)).apply { marginStart = dp(8F) })
        root.addView(row, below)

        panel = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        panel.setOnDragListener { host, event -> onDrag(Zone.PANEL, host, null, event) }
        root.addView(panel, below + 1, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            setMargins(dp(15F), dp(8F), dp(15F), 0)
        })
        render()
    }

    /** The newest results: their counts go on the chips and into the field. */
    fun update(results: SearchResults) {
        this.results = results
        render()
    }

    private fun accent(): Int = ShiroikumaPreferences.getEffectiveColor(ShiroikumaPreferences.FILTER_BASE)
    private fun kindColor(): Int = ShiroikumaPreferences.getEffectiveColor(ShiroikumaPreferences.FILTER_KIND)

    // ---- Order and pins ----

    private fun sortId(key: Int) = "s:$key"

    private fun <T> ordered(all: List<T>, group: String, id: (T) -> String): List<T> {
        val stored = ShiroikumaPreferences.getFilterOrder(SCREEN, group)
        val known = stored.mapNotNull { wanted -> all.firstOrNull { id(it) == wanted } }
        return known + all.filter { it !in known }
    }

    private fun orderedKinds(): List<Kind> = ordered(kinds, GROUP_SHOW) { it.id }
    private fun orderedSorts(): List<Pair<Int, Int>> = ordered(sorts, GROUP_SORT) { sortId(it.first) }

    private fun pins(): List<String> {
        val all = kinds.map { it.id } + sorts.map { sortId(it.first) }
        return (ShiroikumaPreferences.getFilterPins(SCREEN) ?: kinds.take(PINNED).map { it.id }).filter { it in all }
    }
    private fun dim(): Int = SkDialogChrome.secondaryTextColor()

    private fun narrowed(): Boolean = kinds.any { !it.isOn() }

    private fun sortIsDefault(): Boolean =
        SearchPreferences.getSongSort() == CommonPreferencesConstants.BY_TITLE &&
                SearchPreferences.getSortingStyle() == CommonPreferencesConstants.ASCENDING

    private fun showAll() = kinds.forEach { if (!it.isOn()) it.setOn(true) }

    /** A tap on a kind: from "everything" it narrows to that kind, otherwise it adds or removes it. */
    private fun choose(kind: Kind) {
        if (!narrowed()) {
            kinds.forEach { if (it !== kind) it.setOn(false) }
        } else {
            kind.setOn(!kind.isOn())
            if (kinds.none { it.isOn() }) showAll()
        }
        render()
    }

    private fun chooseSort(key: Int) {
        if (SearchPreferences.getSongSort() == key) {
            val reversed = SearchPreferences.getSortingStyle() == CommonPreferencesConstants.DESCENDING
            SearchPreferences.setSortingStyle(
                    if (reversed) CommonPreferencesConstants.ASCENDING else CommonPreferencesConstants.DESCENDING)
        } else {
            SearchPreferences.setSongSort(key)
            SearchPreferences.setSortingStyle(CommonPreferencesConstants.ASCENDING)
        }
        render()
    }

    private fun resetSort() {
        SearchPreferences.setSongSort(CommonPreferencesConstants.BY_TITLE)
        SearchPreferences.setSortingStyle(CommonPreferencesConstants.ASCENDING)
    }

    private fun clear() {
        showAll()
        resetSort()
        render()
    }

    private fun sortLabel(): String {
        val name = context.getString(sorts.firstOrNull { it.first == SearchPreferences.getSongSort() }?.second ?: R.string.title)
        val arrow = if (SearchPreferences.getSortingStyle() == CommonPreferencesConstants.DESCENDING) "↓" else "↑"
        return "$name $arrow"
    }

    fun render() {
        // A chip in the air is not pulled from under the finger; the head is rebuilt when it lands.
        if (drag != null) {
            renderWaits = true
            return
        }
        renderWaits = false
        val narrowed = narrowed()
        val sorted = !sortIsDefault()
        val on = (if (narrowed) kinds.count { it.isOn() } else 0) + (if (sorted) 1 else 0)
        val open = ShiroikumaPreferences.isFilterFoldOpen(SCREEN)

        val found = kinds.sumOf { it.count(results) }
        count.text = found.toString()
        clearAll.visibility = if (on > 0) View.VISIBLE else View.GONE

        // The row: what is on, or the pinned kinds while nothing is.
        rowChips.removeAllViews()
        if (on == 0) {
            pins().forEach { id ->
                val kind = kinds.firstOrNull { it.id == id }
                val sort = sorts.firstOrNull { sortId(it.first) == id }
                val view = when {
                    kind != null -> chip(context.getString(kind.label), kind.count(results), kindColor(), false, false) { choose(kind) }
                    sort != null -> chip(context.getString(sort.second), null, accent(), false, false) { chooseSort(sort.first) }
                    else -> null
                } ?: return@forEach
                carry(view, id, if (kind != null) Zone.SHOW else Zone.SORT, fromRow = true)
                rowChips.addView(view)
            }
        } else {
            if (narrowed) kinds.filter { it.isOn() }.forEach { kind ->
                rowChips.addView(chip(context.getString(kind.label), null, kindColor(), true, true) { choose(kind) })
            }
            if (sorted) rowChips.addView(chip(sortLabel(), null, accent(), true, true) {
                resetSort()
                render()
            })
        }

        fold.set(open, on, accent(), ShiroikumaPreferences.getEffectiveColor(ShiroikumaPreferences.FILTER_BADGE),
                 SkDialogChrome.backgroundColor())

        // The fold-under.
        panel.removeAllViews()
        panel.visibility = if (open) View.VISIBLE else View.GONE
        if (!open) return
        val wrapped = ShiroikumaPreferences.isFilterFoldWrapped(SCREEN)
        panel.setPadding(dp(10F), dp(8F), dp(10F), dp(8F))
        panel.background = GradientDrawable().apply {
            cornerRadius = 14F * density
            setStroke(dp(ShiroikumaPreferences.getFilterFrameOff()).coerceAtLeast(1), accent())
        }
        panel.addView(group(Zone.SHOW, R.string.sk_filter_show, kindColor(), wrapped, orderedKinds().map { kind ->
            chip(context.getString(kind.label), if (kind.isOn()) kind.count(results) else null,
                 kindColor(), narrowed && kind.isOn(), false) { choose(kind) }.also {
                carry(it, kind.id, Zone.SHOW, fromRow = false)
            }
        }))
        panel.addView(group(Zone.SORT, R.string.sort_by, accent(), wrapped, orderedSorts().map { (key, label) ->
            val chosen = SearchPreferences.getSongSort() == key
            chip(if (chosen) sortLabel() else context.getString(label), null, accent(), chosen, false) { chooseSort(key) }.also {
                carry(it, sortId(key), Zone.SORT, fromRow = false)
            }
        }))

        val foot = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(6F), 0, 0)
        }
        foot.addView(chip(context.getString(if (wrapped) R.string.sk_filter_less else R.string.sk_filter_all),
                          null, accent(), false, false) {
            ShiroikumaPreferences.setFilterFoldWrapped(SCREEN, !wrapped)
            render()
        })
        foot.addView(SkDialogChrome.text(context, context.getString(R.string.sk_filter_help), 11F,
                                         TypeFaceTextView.REGULAR, dim()).apply {
            setPadding(dp(8F), 0, dp(8F), 0)
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1F))
        foot.addView(chip(context.getString(R.string.sk_filter_clear), null, accent(), false, true) { clear() })
        panel.addView(foot)
    }

    /** One line of the fold-under: the group's name in its colour, then its chips. */
    private fun group(zone: Zone, @StringRes name: Int, color: Int, wrapped: Boolean, chips: List<View>): View {
        val line = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = if (wrapped) Gravity.TOP else Gravity.CENTER_VERTICAL
            setPadding(0, dp(3F), 0, dp(3F))
        }
        line.addView(SkDialogChrome.text(context, context.getString(name), 13F, TypeFaceTextView.BOLD, color).apply {
            setPadding(0, if (wrapped) dp(6F) else 0, dp(10F), 0)
        }, LinearLayout.LayoutParams(dp(84F), ViewGroup.LayoutParams.WRAP_CONTENT))
        if (wrapped) {
            val flow = SkFlowLayout(context)
            chips.forEach { flow.addView(it) }
            flow.setOnDragListener { host, event -> onDrag(zone, host, flow, event) }
            line.addView(flow, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1F))
        } else {
            val strip = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
            chips.forEach { strip.addView(it) }
            line.addView(HorizontalScrollView(context).apply {
                isHorizontalScrollBarEnabled = false
                addView(strip)
                setOnDragListener { host, event -> onDrag(zone, host, strip, event) }
            }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1F))
        }
        return line
    }

    /**
     * A chip or a token: an outlined pill, never filled. On, it has the 3 dp frame in its
     * filter's colour and bold text; off, the thin frame. [cross] adds the cross of a token.
     */
    private fun chip(label: String, count: Int?, color: Int, on: Boolean, cross: Boolean, onClick: () -> Unit): View {
        val text = SpannableStringBuilder(label)
        if (count != null) {
            text.append("  ")
            val start = text.length
            text.append(count.toString())
            text.setSpan(ForegroundColorSpan(color), start, text.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        // Every chip keeps room for the glow around its pill, so that a chosen one is no larger.
        val room = (ShiroikumaPreferences.getFilterGlow() * 0.7F * density).toInt()
        val frame = (if (on) ShiroikumaPreferences.getFilterFrameOn() else ShiroikumaPreferences.getFilterFrameOff()) * density
        return SkDialogChrome.text(context, text, 13F, if (on) TypeFaceTextView.BOLD else TypeFaceTextView.REGULAR, accent()).apply {
            setPadding(dp(12F) + room, dp(6F) + room, dp(if (cross) 8F else 12F) + room, dp(6F) + room)
            maxLines = 1
            background = PillDrawable(color, SkDialogChrome.backgroundColor(), frame, room.toFloat(),
                                      if (on) ShiroikumaPreferences.getFilterGlow() * density else 0F)
            if (cross) {
                setCompoundDrawablesRelativeWithIntrinsicBounds(0, 0, R.drawable.ic_cross_16dp, 0)
                compoundDrawablePadding = dp(4F)
                compoundDrawableTintList = ColorStateList.valueOf(color)
            }
            isClickable = true
            setOnClickListener { onClick() }
            layoutParams = ViewGroup.MarginLayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                marginEnd = dp(2F)
            }
        }
    }

    /**
     * An outlined pill with room around it: the ground, the frame in the filter's colour, and —
     * for a chosen filter — a soft glow of the same colour around the frame. Never a fill.
     */
    private class PillDrawable(private val color: Int, private val ground: Int, private val frame: Float,
                               private val room: Float, private val glow: Float) : Drawable() {

        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val rect = RectF()

        override fun draw(canvas: Canvas) {
            rect.set(bounds)
            rect.inset(room + frame / 2F, room + frame / 2F)
            val radius = rect.height() / 2F
            if (glow > 0F) {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = frame
                paint.color = color
                paint.setShadowLayer(glow, 0F, 0F, color)
                canvas.drawRoundRect(rect, radius, radius, paint)
                paint.clearShadowLayer()
            }
            paint.style = Paint.Style.FILL
            paint.color = ground
            canvas.drawRoundRect(rect, radius, radius, paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = frame
            paint.color = color
            canvas.drawRoundRect(rect, radius, radius, paint)
        }

        override fun setAlpha(alpha: Int) = Unit
        override fun setColorFilter(colorFilter: ColorFilter?) = Unit

        @Deprecated("Deprecated in Java")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }

    // ---- Carrying a chip ----

    /**
     * Makes [view] a chip that can be carried. Held, the phone ticks once and the chip is in
     * the air, the others making room where it would land; let go without moving, it says
     * what it does. In the fold-under a chip moves within its own group; carried up into the
     * row it is pinned, and a pinned one carried back down is unpinned.
     */
    private fun carry(view: View, id: String, group: Zone, fromRow: Boolean) {
        view.isHapticFeedbackEnabled = true
        view.setOnLongClickListener { chip ->
            val parent = chip.parent as? ViewGroup ?: return@setOnLongClickListener false
            val placeholder = View(context).apply {
                background = GradientDrawable().apply {
                    cornerRadius = 100F * density
                    setStroke(dp(1F).coerceAtLeast(1), dim(), 4F * density, 3F * density)
                }
                layoutParams = ViewGroup.MarginLayoutParams(chip.width, chip.height).apply { marginEnd = dp(2F) }
            }
            val state = Drag(id, group, fromRow, placeholder)
            drag = state
            val started = chip.startDragAndDrop(null, View.DragShadowBuilder(chip), null, 0)
            if (!started) {
                drag = null
                return@setOnLongClickListener false
            }
            // The tick that says the chip is ready to move is the system's own long-press
            // haptic (LONG_PRESS), which the framework performs because this returns true.
            parent.addView(placeholder, parent.indexOfChild(chip))
            chip.visibility = View.GONE
            true
        }
    }

    private fun onDrag(zone: Zone, host: View, container: ViewGroup?, event: DragEvent): Boolean {
        val state = drag ?: return false
        when (event.action) {
            DragEvent.ACTION_DRAG_LOCATION -> {
                if (!state.moved) {
                    if (state.startX.isNaN()) {
                        state.startX = event.x
                        state.startY = event.y
                        state.startZone = zone
                    } else if (zone != state.startZone ||
                            hypot(event.x - state.startX, event.y - state.startY) > ViewConfiguration.get(context).scaledTouchSlop) {
                        state.moved = true
                    }
                }
                if (state.moved) {
                    val accepts = when (zone) {
                        // The row takes a gap only while it shows the pins; with filters on it shows tokens.
                        Zone.ROW -> rowShowsPins()
                        Zone.SHOW, Zone.SORT -> !state.fromRow && zone == state.group
                        Zone.PANEL -> false
                    }
                    if (accepts && container != null) {
                        place(state.placeholder, container, event.x + (if (host !== container) host.scrollX else 0), event.y)
                    } else if (state.fromRow && zone != Zone.ROW) {
                        // A pinned chip over the fold-under: the gap in the row closes — it would be unpinned.
                        (state.placeholder.parent as? ViewGroup)?.removeView(state.placeholder)
                    }
                }
            }
            DragEvent.ACTION_DROP -> state.dropZone = zone
            DragEvent.ACTION_DRAG_ENDED -> {
                if (drag === state) {
                    drag = null
                    // The views are rebuilt after the drag has been taken apart by the system.
                    host.post { land(state, event.result) }
                }
            }
        }
        return true
    }

    private fun rowShowsPins(): Boolean = !narrowed() && sortIsDefault()

    /** The place among the chips of [container] under the point, counted without the gap itself. */
    private fun place(placeholder: View, container: ViewGroup, x: Float, y: Float) {
        var index = 0
        var viewIndex = container.childCount
        for (i in 0 until container.childCount) {
            val child = container.getChildAt(i)
            if (child === placeholder || child.visibility == View.GONE) continue
            if (y < child.top || (y <= child.bottom && x < child.left + child.width / 2F)) {
                viewIndex = i
                break
            }
            index++
        }
        if (placeholder.parent === container && position(placeholder) == index) return
        (placeholder.parent as? ViewGroup)?.let { old ->
            if (old === container && old.indexOfChild(placeholder) < viewIndex) viewIndex--
            old.removeView(placeholder)
        }
        container.addView(placeholder, viewIndex.coerceIn(0, container.childCount))
    }

    /** The gap's place among the chips that are in view. */
    private fun position(placeholder: View): Int {
        val parent = placeholder.parent as? ViewGroup ?: return 0
        var index = 0
        for (i in 0 until parent.childCount) {
            val child = parent.getChildAt(i)
            if (child === placeholder) break
            if (child.visibility != View.GONE) index++
        }
        return index
    }

    /** The chip was let go: keep what the gap says, or — when it never moved — explain the chip. */
    private fun land(state: Drag, dropped: Boolean) {
        val parent = state.placeholder.parent
        when {
            !state.moved -> explain(state.id)
            !dropped -> Unit
            // Let go on the row while it shows tokens: pinned at the end.
            !state.fromRow && state.dropZone == Zone.ROW && parent !== rowChips -> {
                if (state.id !in pins()) ShiroikumaPreferences.setFilterPins(SCREEN, pins() + state.id)
            }
            parent === rowChips -> {
                val pinned = pins().toMutableList()
                pinned.remove(state.id)
                pinned.add(position(state.placeholder).coerceAtMost(pinned.size), state.id)
                ShiroikumaPreferences.setFilterPins(SCREEN, pinned)
            }
            parent != null && !state.fromRow -> {
                val group = if (state.group == Zone.SHOW) GROUP_SHOW else GROUP_SORT
                val order = (if (state.group == Zone.SHOW) orderedKinds().map { it.id }
                else orderedSorts().map { sortId(it.first) }).toMutableList()
                order.remove(state.id)
                order.add(position(state.placeholder).coerceAtMost(order.size), state.id)
                ShiroikumaPreferences.setFilterOrder(SCREEN, group, order)
            }
            state.fromRow && state.dropZone != null && state.dropZone != Zone.ROW ->
                ShiroikumaPreferences.setFilterPins(SCREEN, pins() - state.id)
        }
        render()
    }

    /** What a chip does, said when it is held and let go; with the way to the UI page. */
    private fun explain(id: String) {
        val kind = kinds.firstOrNull { it.id == id }
        val sort = sorts.firstOrNull { sortId(it.first) == id }
        val text = when {
            kind != null -> context.getString(R.string.sk_filter_explain_kind, context.getString(kind.label))
            sort != null -> context.getString(R.string.sk_filter_explain_sort, context.getString(sort.second))
            else -> return
        }
        val dialog = AlertDialog.Builder(context)
            .setMessage(text)
            .setPositiveButton(R.string.shiroikuma_ui) { _, _ -> openUiPage() }
            .setNegativeButton(R.string.close, null)
            .create()
        dialog.setOnShowListener { SkDialogChrome.style(dialog) }
        dialog.show()
    }

    private fun icon(drawable: Int, sizeDp: Float, onClick: () -> Unit): ImageView = ImageView(context).apply {
        setImageResource(drawable)
        imageTintList = ColorStateList.valueOf(accent())
        scaleType = ImageView.ScaleType.CENTER
        setOnClickListener { onClick() }
        layoutParams = LinearLayout.LayoutParams(dp(sizeDp), dp(40F)).apply { gravity = Gravity.CENTER_VERTICAL }
    }

    /** The page's other actions, which were chips of upstream's strip: pills in a small dialog. */
    private fun showActions() {
        val box = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20F), dp(16F), dp(20F), dp(8F))
        }
        val dialog = AlertDialog.Builder(context).setView(box).setNegativeButton(R.string.close, null).create()
        fun action(@StringRes label: Int, target: View) {
            box.addView(SkDialogChrome.pill(context, context.getString(label)) {
                dialog.dismiss()
                target.performClick()
            }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(8F)
            })
        }
        if (results.songs.isNotEmpty()) {
            action(R.string.shuffle, header.shuffle)
            action(R.string.sk_filter_total_time, header.hours)
        }
        action(R.string.list_style, header.listStyle)
        dialog.setOnShowListener { SkDialogChrome.style(dialog) }
        dialog.show()
    }

    /** The round fold button: a chevron, a 3 dp frame while unfolded, and the badge. */
    private class FoldButton(context: Context) : View(context) {

        private val density = resources.displayMetrics.density
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val path = Path()
        private var open = false
        private var badge = 0
        private var color = 0
        private var badgeColor = 0
        private var ground = 0

        fun set(open: Boolean, badge: Int, color: Int, badgeColor: Int, ground: Int) {
            this.open = open
            this.badge = badge
            this.color = color
            this.badgeColor = badgeColor
            this.ground = ground
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            val cx = width / 2F
            val cy = height / 2F
            val stroke = (if (open) ShiroikumaPreferences.getFilterFrameOn() else ShiroikumaPreferences.getFilterFrameOff()) * density
            val radius = minOf(cx, cy) - 3F * density
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = stroke
            paint.color = color
            canvas.drawCircle(cx, cy, radius - stroke / 2F, paint)

            val reach = 6F * density
            val tip = (if (open) -3F else 3F) * density
            path.reset()
            path.moveTo(cx - reach, cy - tip)
            path.lineTo(cx, cy + tip)
            path.lineTo(cx + reach, cy - tip)
            paint.strokeWidth = 2F * density
            paint.strokeCap = Paint.Cap.ROUND
            paint.strokeJoin = Paint.Join.ROUND
            canvas.drawPath(path, paint)

            if (badge > 0) {
                val r = ShiroikumaPreferences.getFilterBadgeSize() / 2F * density
                val bx = width - r
                val by = r
                paint.style = Paint.Style.FILL
                paint.color = badgeColor
                canvas.drawCircle(bx, by, r, paint)
                paint.color = ground
                paint.typeface = Typeface.DEFAULT_BOLD
                paint.textAlign = Paint.Align.CENTER
                paint.textSize = r * 1.33F
                canvas.drawText(badge.toString(), bx, by - (paint.descent() + paint.ascent()) / 2F, paint)
            }
        }
    }

    companion object {
        /** The name under which this screen keeps its fold-under's state. */
        private const val SCREEN = "search"
        private const val GROUP_SHOW = "show"
        private const val GROUP_SORT = "sort"

        /** How many kinds the row shows while nothing is on. */
        private const val PINNED = 3
    }
}
