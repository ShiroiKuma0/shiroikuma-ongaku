package app.simple.felicity.shiroikuma.dialog

import android.annotation.SuppressLint
import android.content.Context
import android.text.Editable
import android.text.InputType
import android.text.Spanned
import android.text.TextUtils
import android.text.TextWatcher
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.graphics.Typeface
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import androidx.appcompat.widget.AppCompatEditText
import androidx.core.view.ViewCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import app.simple.felicity.R

// Fork (白い熊 音楽): the search of the file dialog as it is seen: the field, the pills under it, the help with the tags,
// "How to search", and the filters above what was found. What it finds, and how the text changes, is SkFileSearch.kt's.
// After 白い熊 走査 (sk/SkFileSearchUi.kt).

/** The three ways to search; the sign of each stands in the place of an icon. */
internal enum class SkSearchWay(val sign: String, val label: Int, val role: SkRole) {
    NAME("Aa", R.string.sk_search_name, SkRole.SEARCH_NAME),
    TAGS("--", R.string.sk_search_tags, SkRole.SEARCH_TAGS),
    REGEX("^…$", R.string.sk_search_regex, SkRole.SEARCH_REGEX),
}

/** What stands in the place of the path and the list while it is open. */
internal enum class SkSearchPanel { HOW, TAGS }

/** One search, from the tap on its tool until it ends; it begins with the name. [changed] is told of every change. */
internal class SkSearchState(private val changed: () -> Unit) {
    var text = ""
        private set
    var regex = false
        private set
    var panel: SkSearchPanel? = null
        private set
    var kind: SkFoundKind? = null
        private set
    var tags = emptySet<String>()
        private set
    var untagged = false
        private set

    /** The tags are searched as soon as " -- " stands in the text, and no longer when it is taken out. */
    val way: SkSearchWay
        get() = when {
            regex -> SkSearchWay.REGEX
            SkSearchText.tagsFrom(text) >= 0 -> SkSearchWay.TAGS
            else -> SkSearchWay.NAME
        }

    /** What is looked for; null with an empty field, where the open directory stays in sight. */
    val spec: SkSearchSpec?
        get() = if (text.isBlank()) null else SkSearchSpec(if (regex) text else text.trim(), regex, kind, tags, untagged)

    private fun put(to: String) {
        text = to
        if (panel == SkSearchPanel.TAGS && way != SkSearchWay.TAGS) panel = null
    }

    fun write(to: String) {
        if (to == text) return
        put(to)
        changed()
    }

    fun sample(of: String) {
        panel = null
        put(of)
        changed()
    }

    fun show(what: SkSearchPanel?) {
        panel = what
        changed()
    }

    fun go(to: SkSearchWay) {
        if (to != SkSearchWay.TAGS && panel == SkSearchPanel.TAGS) panel = null
        if (to != way) when (to) {
            SkSearchWay.NAME -> {
                regex = false
                put(SkSearchText.toName(text))
            }
            SkSearchWay.TAGS -> {
                regex = false
                put(SkSearchText.toTags(text))
            }
            SkSearchWay.REGEX -> {
                // a sign with nothing behind it was only the way of the tags
                if (SkSearchText.word(text)?.isEmpty() == true && text.trimEnd().endsWith("--")) put(SkSearchText.toName(text))
                regex = true
            }
        }
        changed()
    }

    fun only(kind: SkFoundKind?) {
        this.kind = kind
        changed()
    }

    fun tag(tag: String) {
        tags = if (tag in tags) tags - tag else tags + tag
        changed()
    }

    fun switchUntagged() {
        untagged = !untagged
        changed()
    }

    fun clearFilters() {
        kind = null
        tags = emptySet()
        untagged = false
        changed()
    }

    fun clear() {
        regex = false
        panel = null
        kind = null
        tags = emptySet()
        untagged = false
        put("")
        changed()
    }
}

/** The field with the pills and the offered tags under it. [end] closes the search. */
@SuppressLint("ViewConstructor")
internal class SearchHead(context: Context, private val end: () -> Unit) : LinearLayout(context) {
    private var search: SkSearchState? = null
    private var writing = false
    val field = AppCompatEditText(context)
    private val cross = RoundTap(context, 40f, 20f) { search?.let { if (it.text.isEmpty()) end() else it.clear() } }
    private val pills = SkFlowLayout(context, dp(6f))
    private val offers = row(context)
    private val offerLine = row(context)
    private val offerScroll = HorizontalScrollView(context).apply { isHorizontalScrollBarEnabled = false }.keepInside()
    private val every = FrameLayout(context)
    private var pillsAre = ""
    private var offersAre: Any? = null

    init {
        orientation = VERTICAL
        setPadding(dp(14f), 0, dp(14f), dp(8f))
        val box = row(context).apply {
            background = SkPills.panel(context, SkPills.REGULAR_DP, 100f, ink(SkRole.BUTTON_FRAME), 0)
            setPaddingRelative(dp(12f), 0, 0, 0)
        }
        box.addView(picture(context, SkIcons.Icon.SEARCH, ink(SkRole.FILE_TOOL), 20f))
        bare(field)
        field.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
        field.setHint(R.string.sk_search_field)
        field.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        field.imeOptions = EditorInfo.IME_ACTION_SEARCH or EditorInfo.IME_FLAG_NO_EXTRACT_UI
        field.setPadding(0, dp(10f), 0, dp(10f))
        field.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable) {
                colour(s)
                if (!writing) search?.write(s.toString())
            }
        })
        box.addView(field, lp(0, WRAP, 1f, start = dp(8f)))
        box.addView(cross, lp(dp(40f), dp(40f)))
        addView(box, lp(FILL, WRAP))
        addView(pills, lp(FILL, WRAP, top = dp(8f)))
        offerScroll.addView(offers)
        offerLine.addView(offerScroll, lp(0, WRAP, 1f))
        offerLine.addView(every, lp(WRAP, WRAP, start = dp(8f)))
        addView(offerLine, lp(FILL, WRAP, top = dp(8f)))
    }

    /** The part of the text that asks for tags stands bold and in their colour. */
    private fun colour(s: Editable) {
        s.getSpans(0, s.length, TagInk::class.java).forEach { s.removeSpan(it) }
        s.getSpans(0, s.length, TagWeight::class.java).forEach { s.removeSpan(it) }
        val from = if (search?.regex == true) -1 else SkSearchText.tagsFrom(s.toString())
        if (from < 0) return
        s.setSpan(TagInk(ink(SkRole.SEARCH_TAGS)), from, s.length, Spanned.SPAN_EXCLUSIVE_INCLUSIVE)
        s.setSpan(TagWeight(), from, s.length, Spanned.SPAN_EXCLUSIVE_INCLUSIVE)
    }

    private class TagInk(color: Int) : ForegroundColorSpan(color)
    private class TagWeight : StyleSpan(Typeface.BOLD)

    fun show(s: SkSearchState, all: SkCounted, list: List<SkTag>, withPills: Boolean, withOffers: Boolean) {
        val new = search !== s
        search = s
        if (field.text.toString() != s.text) {
            writing = true
            field.setText(s.text)
            field.setSelection(s.text.length)
            writing = false
        } else field.text?.let { colour(it) }
        cross.show(SkIcons.Icon.CLOSE, if (s.text.isEmpty()) R.string.sk_files_search_end else R.string.sk_search_empty)

        pills.shown(withPills)
        val are = "${s.way}|${s.panel}"
        if (are != pillsAre || new) {
            pillsAre = are
            pills.removeAllViews()
            val frame = ink(SkRole.BUTTON_FRAME)
            for (w in SkSearchWay.values()) {
                val on = w == s.way
                pills.addView(small(context, on, frame) { s.go(w) }.apply {
                    addView(words(context, 15f, w.role, w.sign, bold = true, most = 1))
                    addView(words(context, 15f, SkRole.BUTTON_TEXT, context.getString(w.label), on, 1), lp(WRAP, WRAP, start = dp(6f)))
                })
            }
            val open = s.panel == SkSearchPanel.HOW
            pills.addView(small(context, open, frame) { s.show(if (open) null else SkSearchPanel.HOW) }.apply {
                addView(picture(context, SkIcons.Icon.BOOK, ink(SkRole.SEARCH_HOW), 18f))
                addView(words(context, 15f, SkRole.BUTTON_TEXT, context.getString(R.string.sk_search_how), open, 1), lp(WRAP, WRAP, start = dp(6f)))
            })
        }

        val offering = withOffers && s.way == SkSearchWay.TAGS && s.panel != SkSearchPanel.HOW
        offerLine.shown(offering)
        if (!offering) return
        val now = listOf(s.text, all, list, s.panel)
        if (now == offersAre) return
        offersAre = now
        offers.removeAllViews()
        SkSearchText.offers(s.text, all, list).forEachIndexed { i, o ->
            offers.addView(tagChip(context, o, false) { s.write(SkSearchText.completed(s.text, o.tag)) }, lp(WRAP, WRAP, start = if (i > 0) dp(6f) else 0))
        }
        offerScroll.scrollTo(0, 0)
        every.removeAllViews()
        val open = s.panel == SkSearchPanel.TAGS
        every.addView(small(context, open, ink(SkRole.BUTTON_FRAME)) { s.show(if (open) null else SkSearchPanel.TAGS) }.apply {
            addView(words(context, 14f, SkRole.BUTTON_TEXT, context.getString(R.string.sk_search_all_tags), open, 1))
            addView(picture(context, if (open) SkIcons.Icon.UP else SkIcons.Icon.DOWN, ink(SkRole.BUTTON_TEXT), 18f))
        })
    }
}

private fun tagChip(context: Context, o: SkSearchText.Offer, on: Boolean, tap: () -> Unit): View =
    small(context, on, SkRoles.get(context, SkRole.SEARCH_TAGS), tap).apply {
        addView(words(context, 14f, SkRole.DIALOG_TEXT, o.tag, on, 1), LinearLayout.LayoutParams(WRAP, WRAP))
        if (o.also.isNotEmpty()) addView(words(context, 13f, SkRole.NOTE, o.also, most = 1), lp(WRAP, WRAP, start = dp(6f)))
        addView(words(context, 13f, SkRole.SEARCH_TAGS, o.count.toString(), most = 1), lp(WRAP, WRAP, start = dp(6f)))
    }

/** What stands in the place of the path and the list: "How to search", or all tags. Its blocks are made as they come into sight. */
@SuppressLint("ViewConstructor")
internal class SearchPanelView(context: Context) : LinearLayout(context) {
    private var search: SkSearchState? = null
    private var narrow = false
    private val title = words(context, 18f, SkRole.DIALOG_TITLE, bold = true)
    private val blocks = Blocks()
    private val list = RecyclerView(context)
    private var showing = ""
    private var from: Any? = null

    private class Blocks : RecyclerView.Adapter<RecyclerView.ViewHolder>() {
        var made: List<() -> View> = emptyList()

        override fun getItemCount() = made.size
        override fun onCreateViewHolder(parent: ViewGroup, type: Int): RecyclerView.ViewHolder =
            object : RecyclerView.ViewHolder(FrameLayout(parent.context).apply {
                layoutParams = RecyclerView.LayoutParams(FILL, WRAP)
                setPadding(0, 0, 0, dp(6f))
            }) {}

        override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) = (holder.itemView as FrameLayout).run {
            removeAllViews()
            addView(made[position](), FrameLayout.LayoutParams(FILL, WRAP))
        }
    }

    init {
        orientation = VERTICAL
        background = SkPills.panel(context, SkPills.REGULAR_DP, 16f, ink(SkRole.BUTTON_FRAME), 0)
        rounded(16f)
        val head = row(context).apply { setPaddingRelative(dp(16f), dp(6f), dp(6f), 0) }
        ViewCompat.setAccessibilityHeading(title, true)
        head.addView(title, lp(0, WRAP, 1f))
        head.addView(RoundTap(context, 40f, 20f) { search?.show(null) }.apply { show(SkIcons.Icon.CLOSE, R.string.sk_search_panel_close) }, lp(dp(40f), dp(40f)))
        addView(head, lp(FILL, WRAP))
        list.layoutManager = LinearLayoutManager(context)
        list.itemAnimator = null
        list.adapter = blocks
        list.clipToPadding = false
        list.setPadding(dp(16f), 0, dp(16f), dp(12f))
        addView(list, lp(FILL, 0, 1f))
    }

    @SuppressLint("NotifyDataSetChanged")
    fun show(s: SkSearchState, all: SkCounted, tags: List<SkTag>, narrow: Boolean) {
        search = s
        this.narrow = narrow
        val what = "${s.panel}|${s.way}"
        val now = if (s.panel == SkSearchPanel.TAGS) listOf(what, s.text, all, tags) else listOf(what, narrow)
        if (now == from) return
        from = now
        title.setText(
            when {
                s.panel == SkSearchPanel.TAGS -> R.string.sk_search_choose
                s.way == SkSearchWay.TAGS -> R.string.sk_search_how_tags
                s.way == SkSearchWay.REGEX -> R.string.sk_search_how_regex
                else -> R.string.sk_search_how_name
            },
        )
        blocks.made = if (s.panel == SkSearchPanel.TAGS) tags(s, all, tags) else how(s)
        blocks.notifyDataSetChanged()
        if (what != showing) list.scrollToPosition(0)
        showing = what
    }

    private fun heading(text: String): () -> View = { words(context, 14f, SkRole.NOTE, text, bold = true).apply { setPadding(0, dp(8f), 0, 0) } }

    private fun line(text: Int, role: SkRole): () -> View = { words(context, 15f, role, context.getString(text), line = 20f) }

    private fun tags(s: SkSearchState, all: SkCounted, tags: List<SkTag>): List<() -> View> {
        val panel = SkSearchText.panel(s.text, all, tags)
        val made = ArrayList<() -> View>()
        fun chips(name: Int, of: List<SkSearchText.Offer>, own: String = "") {
            if (of.isEmpty()) return
            made += heading(own.ifEmpty { context.getString(name) })
            // laid in blocks, so that thousands of tags do not have to be made at once
            of.chunked(60).forEach { some ->
                made += {
                    SkFlowLayout(context, dp(6f)).apply {
                        some.forEach { o -> addView(tagChip(context, o, SkSearchText.has(s.text, o.tag, tags)) { s.write(SkSearchText.toggled(s.text, o.tag, tags)) }) }
                    }
                }
            }
        }
        made += { words(context, 14f, SkRole.NOTE, context.getString(R.string.sk_search_choose_note)) }
        chips(R.string.sk_search_chosen, panel.chosen)
        panel.groups.forEach { (name, of) -> chips(R.string.sk_search_group_tags, of, name) }
        chips(R.string.sk_search_group_codes, panel.codes)
        chips(R.string.sk_search_group_years, panel.years)
        // without a list every tag is only what was found
        chips(if (tags.isEmpty()) R.string.sk_search_group_tags else R.string.sk_search_unlisted, panel.unlisted)
        return made
    }

    /** What is explained and its explanation: side by side, or on a narrow screen under each other. */
    private fun explained(says: Int, what: () -> View): () -> View = {
        if (narrow) column(context).apply {
            addView(what(), lp(WRAP, WRAP))
            addView(words(context, 14f, SkRole.DIALOG_TEXT, context.getString(says), line = 18f), lp(FILL, WRAP, start = dp(12f), top = dp(2f)))
        } else row(context).apply {
            addView(FrameLayout(context).apply { addView(what(), FrameLayout.LayoutParams(WRAP, WRAP)) }, lp(0, WRAP, 0.35f))
            addView(words(context, 15f, SkRole.DIALOG_TEXT, context.getString(says), line = 19f), lp(0, WRAP, 0.65f))
        }
    }

    private fun samples(s: SkSearchState, of: List<Pair<String, Int>>, role: SkRole): List<() -> View> = of.map { (sample, says) ->
        explained(says) { small(context, false, ink(role)) { s.sample(sample) }.apply { addView(words(context, 14f, role, sample, bold = true, most = 1)) } }
    }

    private fun how(s: SkSearchState): List<() -> View> = when (s.way) {
        SkSearchWay.NAME -> listOf(line(R.string.sk_search_name_1, SkRole.DIALOG_TEXT), line(R.string.sk_search_name_2, SkRole.DIALOG_TEXT), line(R.string.sk_search_name_3, SkRole.NOTE))
        SkSearchWay.TAGS -> listOf(line(R.string.sk_search_tags_1, SkRole.DIALOG_TEXT), line(R.string.sk_search_tags_2, SkRole.DIALOG_TEXT), heading(context.getString(R.string.sk_search_examples))) +
            samples(s, TAG_SAMPLES, SkRole.SEARCH_TAGS) + listOf(line(R.string.sk_search_tags_3, SkRole.NOTE), line(R.string.sk_search_tags_4, SkRole.NOTE))
        SkSearchWay.REGEX -> listOf(line(R.string.sk_search_regex_1, SkRole.DIALOG_TEXT), heading(context.getString(R.string.sk_search_signs))) +
            REGEX_SIGNS.map { (sign, says) -> explained(says) { words(context, 15f, SkRole.SEARCH_REGEX, sign, bold = true, most = 1) } } +
            listOf(heading(context.getString(R.string.sk_search_examples))) + samples(s, REGEX_SAMPLES, SkRole.SEARCH_REGEX)
    }

    private companion object {
        val TAG_SAMPLES = listOf(
            "sumo -- 相撲" to R.string.sk_search_eg_both, "-- [227]" to R.string.sk_search_eg_code, "-- 2019" to R.string.sk_search_eg_year,
            "-- 相撲 歴史" to R.string.sk_search_eg_and, "-- 相撲|歴史" to R.string.sk_search_eg_or, "-- 相撲 -歴史" to R.string.sk_search_eg_not, "--" to R.string.sk_search_eg_all,
        )
        val REGEX_SIGNS = listOf(
            "." to R.string.sk_search_sign_any, ".*" to R.string.sk_search_sign_many, "^   $" to R.string.sk_search_sign_ends, "[abc]   [0-9]" to R.string.sk_search_sign_set,
            "\\d" to R.string.sk_search_sign_digit, "*   +   ?   {4}" to R.string.sk_search_sign_times, "a|b   ( )" to R.string.sk_search_sign_or,
            "\\.   \\[   \\(" to R.string.sk_search_sign_self,
        )
        val REGEX_SAMPLES = listOf(
            "\\.pdf$" to R.string.sk_search_eg_pdf, "^IMG_2026" to R.string.sk_search_eg_img, "\\.(jpg|png)$" to R.string.sk_search_eg_pictures, "\\[227\\]" to R.string.sk_search_eg_contains,
        )
    }
}

/** The filters over what was found, in the house look: the kinds as the states, then codes, years and tags. */
internal object SkFileFilters {
    /** Stored with the order and the pins: never rename. */
    const val SCREEN = "search"
    private const val TAG = "tag:"
    private const val UNTAGGED = "untagged"

    /** Chips of one line: the most used; the rest is reached by typing. */
    private const val MOST = 80

    private class Look(val label: Int, val role: SkRole, val icon: SkIcons.Icon)

    private fun look(kind: SkFoundKind) = when (kind) {
        SkFoundKind.DIRECTORIES -> Look(R.string.sk_search_kind_directories, SkRole.FOUND_DIRECTORIES, SkIcons.Icon.DIRECTORY)
        SkFoundKind.PICTURES -> Look(R.string.sk_search_kind_pictures, SkRole.FOUND_PICTURES, SkIcons.Icon.IMAGE)
        SkFoundKind.VIDEOS -> Look(R.string.sk_search_kind_videos, SkRole.FOUND_VIDEOS, SkIcons.Icon.VIDEO)
        SkFoundKind.AUDIO -> Look(R.string.sk_search_kind_audio, SkRole.FOUND_AUDIO, SkIcons.Icon.SOUND)
        SkFoundKind.DOCUMENTS -> Look(R.string.sk_search_kind_documents, SkRole.FOUND_DOCUMENTS, SkIcons.Icon.DOCUMENT)
        SkFoundKind.ARCHIVES -> Look(R.string.sk_search_kind_archives, SkRole.FOUND_ARCHIVES, SkIcons.Icon.ARCHIVE)
        SkFoundKind.APPS -> Look(R.string.sk_search_kind_apps, SkRole.FOUND_APPS, SkIcons.Icon.APP)
        SkFoundKind.OTHER -> Look(R.string.sk_search_kind_other, SkRole.FOUND_OTHER, SkIcons.Icon.MORE)
    }

    fun listen(head: SkFilterHead, search: () -> SkSearchState?) {
        head.listener = object : SkFilterHead.Listener {
            override fun onClearAll() { search()?.clearFilters() }
            override fun onState(stateId: String?) {
                search()?.let { s ->
                    val kind = SkFoundKind.values().firstOrNull { it.name == stateId }
                    s.only(if (kind == s.kind) null else kind)
                }
            }
            override fun onChip(group: SkFilterModel.Group, chip: SkFilterModel.Chip) {
                if (chip.id == UNTAGGED) search()?.switchUntagged() else search()?.tag(chip.id.removePrefix(TAG))
            }
        }
    }

    fun model(context: Context, s: SkSearchState, found: SkFound): SkFilterModel {
        val model = SkFilterModel()
        val pins = SkFilterPrefs.pins(SCREEN)
        fun pinned(group: String): List<String> = SkFilterPrefs.pin(group, "").let { p -> pins.filter { it.startsWith(p) }.map { it.removePrefix(p) } }
        model.found = found.count
        model.total = found.total
        model.isCounting = !found.done
        model.stateLabel = context.getString(R.string.sk_search_group_kind)
        model.stateIcon = SkIcons.Icon.KINDS
        model.allColor = SkRoles.get(context, SkRole.FOUND_KINDS)
        model.chosenState = s.kind?.name
        val pinnedKinds = pinned(SkFilterHead.GROUP_STATE)
        for (k in SkFoundKind.values()) {
            val count = found.kinds[k] ?: 0
            if (count > 0 || k == s.kind || k.name in pinnedKinds) look(k).let { model.states += SkFilterModel.State(k.name, context.getString(it.label), it.icon, SkRoles.get(context, it.role), count) }
        }
        fun group(id: String, label: Int, icon: SkIcons.Icon, role: SkRole, counted: List<Pair<String, Int>>, untagged: Boolean, mine: (String) -> Boolean) {
            val color = SkRoles.get(context, role)
            val group = SkFilterModel.Group(id, context.getString(label), icon, color)
            val pinnedHere = pinned(id)
            if (untagged && (found.tags.untagged > 0 || s.untagged || UNTAGGED in pinnedHere)) {
                group.chips += SkFilterModel.Chip(UNTAGGED, context.getString(R.string.sk_search_untagged), icon, color).apply {
                    count = found.tags.untagged
                    on = s.untagged
                    movable = false
                    help = context.getString(R.string.sk_filter_untagged_help)
                }
            }
            val counts = counted.toMap()
            val tags = LinkedHashSet<String>()
            // what is on or pinned stays in sight, although nothing that was found may carry it any more
            counted.take(MOST).forEach { tags += it.first }
            s.tags.filterTo(tags, mine)
            pinnedHere.filter { it.startsWith(TAG) }.mapTo(tags) { it.removePrefix(TAG) }
            for (tag in tags) {
                group.chips += SkFilterModel.Chip(TAG + tag, tag, icon, color).apply {
                    count = counts[tag] ?: 0
                    on = tag in s.tags
                    // what was found, the most used first: no order to set
                    movable = false
                    help = context.getString(R.string.sk_filter_tag_help, tag)
                }
            }
            if (group.chips.isNotEmpty()) model.groups += group
        }
        group("codes", R.string.sk_search_group_codes, SkIcons.Icon.BRACKETS, SkRole.FOUND_CODES, found.tags.codes, false) { SkTags.isCode(it) }
        group("years", R.string.sk_search_group_years, SkIcons.Icon.CALENDAR, SkRole.FOUND_YEARS, found.tags.years, false) { !SkTags.isCode(it) && SkTags.isYear(it) }
        group("tags", R.string.sk_search_group_tags, SkIcons.Icon.TAG, SkRole.SEARCH_TAGS, found.tags.words, true) { !SkTags.isCode(it) && !SkTags.isYear(it) }
        return model
    }
}
