package app.simple.felicity.shiroikuma.dialog

import app.simple.felicity.utils.SkFlash
import android.annotation.SuppressLint
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.InputType
import android.text.TextUtils
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.widget.AppCompatEditText
import androidx.core.content.IntentCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import java.io.File
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import app.simple.felicity.R

/**
 * Fork (白い熊 音楽): the one file dialog of the house (白い熊, 2026-12-31; the theme's "File dialog - one for every disk
 * operation"), in its three forms: a file saved, files opened, a directory chosen. Almost the whole screen, the app dimmed
 * around it. From the top: what is done; the list's tools, the path, the storage; the list in a box of its own, in one of
 * five looks; the name, where a file is saved; Cancel and the main pill. In little room the head and the storage step
 * aside, then the tools and the name's label. After 白い熊 走査 (sk/SkFileDialog.kt), drawn here as views.
 *
 * Opened only through [SkFileChoice], never from outside the app. It needs the access to all files and asks for it once; where
 * that is refused, or the system is older than Android 11, Android's own picker is started instead and its answer passed on.
 */
class SkFileDialogActivity : SkDialogActivity() {
    private enum class Menu { ORDER, LOOK, PLACES }

    private class Read(val dir: File, val entries: List<SkFiles.Entry>?)

    private val main = Handler(Looper.getMainLooper())
    private val disk: ExecutorService = Executors.newCachedThreadPool()
    private val pictures: ExecutorService = Executors.newFixedThreadPool(3)
    private val prefs
        get() = app.simple.felicity.manager.SharedPreferences.getSharedPreferences()

    private lateinit var mode: SkFileMode
    private var endings: Set<String>? = null
    private var several = false
    private lateinit var lookKey: String
    private lateinit var volumes: List<SkFiles.Volume>
    private var used: List<String> = emptyList()

    private lateinit var at: File
    private var volume: SkFiles.Volume? = null
    private var order = SkFiles.Order.NAME
    private var hidden = false
    private var look = SkFiles.Look.COLUMNS
    private var read: Read? = null
    private var lying: List<SkFiles.Entry> = emptyList()
    private var lately: List<File> = emptyList()
    /** By the path from the open directory, since a search finds what lies further down. */
    private var marked = emptySet<String>()

    private var search: SkSearchState? = null
    private var spec: SkSearchSpec? = null
    private var tree: SkFileTree? = null
    private var found: SkFound? = null
    private var tagList: List<SkTag> = emptyList()

    // each number belongs to the newest work of its kind; older work finds its number gone and stops
    @Volatile private var reading = 0
    @Volatile private var walking = 0
    @Volatile private var finding = 0

    private var built = false
    private var asking: AlertDialog? = null
    private var waitingForAccess = false
    private var restoredAt: String? = null
    private var restoredName: String? = null

    private lateinit var panel: FrameLayout
    private lateinit var head: View
    private lateinit var headLine: View
    private lateinit var tools: LinearLayout
    private lateinit var noTools: View
    private lateinit var searchTool: RoundTap
    private lateinit var orderTool: RoundTap
    private lateinit var lookTool: RoundTap
    private lateinit var hiddenTool: RoundTap
    private lateinit var searchHead: SearchHead
    private lateinit var searchPanel: SearchPanelView
    private lateinit var pathBox: LinearLayout
    private lateinit var roomBox: View
    private lateinit var roomUsed: androidx.appcompat.widget.AppCompatTextView
    private lateinit var roomFree: androidx.appcompat.widget.AppCompatTextView
    private lateinit var roomBar: RoomBar
    private lateinit var filters: SkFilterHead
    private lateinit var listBox: View
    private lateinit var count: androidx.appcompat.widget.AppCompatTextView
    private lateinit var listAction: Pill
    private lateinit var says: androidx.appcompat.widget.AppCompatTextView
    private lateinit var listHost: View
    private lateinit var list: RecyclerView
    private lateinit var entries: Entries
    private lateinit var nameLabel: View
    private var nameField: AppCompatEditText? = null
    private lateinit var go: Pill
    private var menuLayer: View? = null
    private var listIs: Any? = null
    private var groups: List<Pair<String?, List<SkFiles.Entry>>> = emptyList()
    private var shown: List<SkFiles.Entry> = emptyList()

    private val system = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { answer ->
        val data = answer.data
        if (answer.resultCode == Activity.RESULT_OK && data != null) {
            // a directory is kept for later: what may be kept is taken here, while the grant is fresh
            if (mode == SkFileMode.DIRECTORY) data.data?.let { uri ->
                runCatching { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION) }
            }
            data.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            setResult(Activity.RESULT_OK, data)
        }
        leave()
    }

    private val back = object : OnBackPressedCallback(true) {
        override fun handleOnBackPressed() {
            when {
                menuLayer != null -> closeMenu()
                search?.panel != null -> search?.show(null)
                else -> leave()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(Activity.RESULT_CANCELED)
        onBackPressedDispatcher.addCallback(this, back)

        mode = SkFileMode.values().firstOrNull { it.name == intent.getStringExtra(SkFileChoice.MODE) } ?: return leave()
        endings = intent.getStringArrayExtra(SkFileChoice.ENDINGS)?.toSet()
        several = intent.getBooleanExtra(SkFileChoice.SEVERAL, false)
        restoredAt = savedInstanceState?.getString(AT)
        restoredName = savedInstanceState?.getString(WRITTEN)
        // Android's picker is open above this activity, which was made anew under it: its answer is on the way
        if (savedInstanceState?.getBoolean(OUTSIDE) == true) {
            outside = true
            return
        }
        when {
            SkFiles.allowed -> build()
            !SkFiles.askable || SkFileAccess.declined -> android()
            else -> ask()
        }
    }

    private var outside = false

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(OUTSIDE, outside)
        if (built) {
            outState.putString(AT, at.path)
            outState.putString(WRITTEN, nameField?.text?.toString())
        }
    }

    override fun onResume() {
        super.onResume()
        if (!waitingForAccess) return
        waitingForAccess = false
        if (SkFiles.allowed) build() else ask()
    }

    override fun onDestroy() {
        reading++
        walking++
        finding++
        main.removeCallbacksAndMessages(null)
        disk.shutdownNow()
        pictures.shutdownNow()
        asking?.dismiss()
        super.onDestroy()
    }

    private fun leave() = finish()

    private fun work(on: ExecutorService, what: () -> Unit) = try {
        on.execute(what)
    } catch (e: RejectedExecutionException) {
        // the dialog is closing
    }

    // ------------------------------------------------------------------ the access, and Android's picker without it

    private fun ask() {
        asking = AlertDialog.Builder(this)
            .setTitle(R.string.sk_files_access)
            .setMessage(R.string.sk_files_access_why)
            .setPositiveButton(R.string.sk_files_access_yes) { _, _ -> if (SkFiles.openSettings(this)) waitingForAccess = true else android() }
            .setNegativeButton(R.string.sk_files_access_no) { _, _ ->
                SkFileAccess.declined = true
                android()
            }
            .setOnCancelListener { leave() }
            .showDressed()
    }

    private fun android() {
        val picker = IntentCompat.getParcelableExtra(intent, SkFileChoice.SYSTEM, Intent::class.java) ?: return leave()
        outside = true
        try {
            system.launch(picker)
        } catch (e: ActivityNotFoundException) {
            // a phone without the documents app: any app that hands content over
            val other = if (mode == SkFileMode.OPEN) runCatching { system.launch(Intent(picker).setAction(Intent.ACTION_GET_CONTENT)) }.isSuccess else false
            if (!other) {
                SkFlash.show(this, R.string.sk_files_no_app, true)
                leave()
            }
        }
    }

    // ------------------------------------------------------------------ the dialog

    private fun build() {
        if (built) return
        built = true
        volumes = SkFiles.volumes(this)
        used = prefs.getString(USED, null).orEmpty().split('\n').filter { it.isNotEmpty() }
        val pictured = mode == SkFileMode.OPEN && endings?.contains("jpg") == true
        lookKey = LOOK + if (pictured) "pictures" else mode.name.lowercase()
        look = prefs.getString(lookKey, null)?.let { kept -> SkFiles.Look.values().firstOrNull { it.name == kept } } ?: if (pictured) SkFiles.Look.TILES else SkFiles.Look.COLUMNS
        order = SkFiles.Order.values().getOrElse(prefs.getInt(ORDER, 0)) { SkFiles.Order.NAME }
        hidden = prefs.getBoolean(HIDDEN, false)
        val start = restoredAt ?: intent.getStringExtra(SkFileChoice.START) ?: used.firstOrNull()
        at = SkFiles.nearest(start?.let { File(it) }, volumes)

        val surround = FrameLayout(this).apply { setBackgroundColor(ink(SkRole.FILE_SURROUND)) }
        panel = FrameLayout(this).apply {
            background = SkPills.panel(context, SkPills.MAIN_DP, 24f, ink(SkRole.DIALOG_FRAME), ink(SkRole.DIALOG_GROUND))
            rounded(24f)
            setPadding(dp(3f), dp(3f), dp(3f), dp(3f))
            // a tap between the controls stays in the dialog, and no field takes the focus by itself
            isClickable = true
            isFocusableInTouchMode = true
        }
        surround.addView(panel, FrameLayout.LayoutParams(FILL, FILL))
        ViewCompat.setOnApplyWindowInsetsListener(surround) { v, all ->
            val i = all.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout() or WindowInsetsCompat.Type.ime())
            val edge = v.dp(10f)
            v.setPadding(i.left + edge, i.top + edge, i.right + edge, i.bottom + edge)
            WindowInsetsCompat.CONSUMED
        }
        val all = column(this)
        panel.addView(all, FrameLayout.LayoutParams(FILL, FILL))
        makeHead(all)
        makeTools(all)
        makeSearch(all)
        makePath(all)
        makeRoom(all)
        filters = SkFilterHead(this).apply { screen = SkFileFilters.SCREEN }
        SkFileFilters.listen(filters) { search }
        filters.onFold = { arrange() }
        all.addView(filters, lp(FILL, WRAP, start = panel.dp(14f), end = panel.dp(14f)))
        makeList(all)
        makeFoot(all)
        setContentView(surround)
        panel.requestFocus()
        // another size - unfolded, turned, the keyboard - is another arrangement
        panel.addOnLayoutChangeListener { _, l, t, r, b, ol, ot, or, ob -> if (r - l != or - ol || b - t != ob - ot) panel.post { if (!isFinishing) { closeMenu(); arrange() } } }

        work(disk) {
            val tags = SkTagStore.tags()
            main.post {
                tagList = tags
                if (tags.isNotEmpty() && search != null) find(again = true)
            }
        }
        enter(at, first = true)
    }

    private fun line(into: LinearLayout): View = View(this).apply {
        setBackgroundColor(ink(SkRole.LIST_DIVIDER))
        into.addView(this, lp(FILL, dp(1f)))
    }

    private val modeIcon: SkIcons.Icon
        get() = when (mode) {
            SkFileMode.SAVE -> SkIcons.Icon.SAVE
            SkFileMode.OPEN -> SkIcons.Icon.FILE
            SkFileMode.DIRECTORY -> SkIcons.Icon.DIRECTORY
        }

    private val modeColor: Int
        get() = SkRoles.get(
            this,
            when (mode) {
                SkFileMode.SAVE -> SkRole.FILE_SAVE
                SkFileMode.OPEN -> SkRole.FILE_OPEN
                SkFileMode.DIRECTORY -> SkRole.FILE_DIRECTORY
            },
        )

    private fun makeHead(all: LinearLayout) {
        val box = row(this).apply { setPadding(dp(16f), dp(12f), dp(16f), dp(12f)) }
        val ring = FrameLayout(this).apply { background = SkPills.panel(context, 2.5f, 100f, modeColor, Color.TRANSPARENT) }
        ring.addView(picture(this, modeIcon, modeColor, 28f), FrameLayout.LayoutParams(WRAP, WRAP, Gravity.CENTER))
        box.addView(ring, lp(box.dp(50f), box.dp(50f)))
        val text = column(this)
        val title = when (mode) {
            SkFileMode.SAVE -> R.string.sk_files_save_title
            SkFileMode.OPEN -> R.string.sk_files_open_title
            SkFileMode.DIRECTORY -> R.string.sk_files_directory_title
        }
        text.addView(words(this, 22f, SkRole.DIALOG_TITLE, getString(title), bold = true).also { ViewCompat.setAccessibilityHeading(it, true) })
        val purpose = intent.getIntExtra(SkFileChoice.PURPOSE, 0)
        if (purpose != 0) text.addView(words(this, 14f, SkRole.NOTE, getString(purpose), most = 2), lp(WRAP, WRAP, top = box.dp(2f)))
        box.addView(text, lp(0, WRAP, 1f, start = box.dp(14f)))
        all.addView(box, lp(FILL, WRAP))
        head = box
        headLine = line(all)
    }

    private fun makeTools(all: LinearLayout) {
        tools = row(this).apply { setPaddingRelative(dp(18f), 0, dp(10f), 0) }
        tools.addView(words(this, 18f, SkRole.DIALOG_TITLE, getString(if (mode == SkFileMode.SAVE) R.string.sk_files_save_in else R.string.sk_files_location), most = 1), lp(0, WRAP, 1f))
        fun tool(tap: () -> Unit) = RoundTap(this, 44f, 24f, tap).also { tools.addView(it, lp(it.dp(44f), it.dp(44f))) }
        searchTool = tool { if (search == null) openSearch() else endSearch() }
        orderTool = tool { openMenu(Menu.ORDER) }
        lookTool = tool { openMenu(Menu.LOOK) }
        hiddenTool = tool {
            hidden = !hidden
            prefs.edit().putBoolean(HIDDEN, hidden).apply()
            sort()
            if (search != null) walk()
        }
        all.addView(tools, lp(FILL, tools.dp(52f)))
        noTools = View(this)
        all.addView(noTools, lp(FILL, noTools.dp(10f)))
    }

    private fun makeSearch(all: LinearLayout) {
        searchHead = SearchHead(this) { endSearch() }
        all.addView(searchHead, lp(FILL, WRAP))
        searchPanel = SearchPanelView(this)
        val side = panel.dp(14f)
        all.addView(searchPanel, lp(FILL, 0, 1f, start = side, end = side, bottom = panel.dp(4f)))
    }

    private fun makePath(all: LinearLayout) {
        pathBox = row(this).apply {
            background = SkPills.panel(context, SkPills.REGULAR_DP, 14f, ink(SkRole.FILE_BOX_FRAME), Color.TRANSPARENT)
            rounded(14f)
            setOnLongClickListener { typePath() }
        }
        all.addView(pathBox, lp(FILL, WRAP, start = panel.dp(14f), end = panel.dp(14f)))
    }

    private fun makeRoom(all: LinearLayout) {
        val box = column(this)
        val texts = row(this)
        roomUsed = words(this, 12f, SkRole.NOTE, " ", most = 1)
        roomFree = words(this, 12f, SkRole.NOTE, " ", most = 1)
        texts.addView(roomUsed, lp(0, WRAP, 1f))
        texts.addView(roomFree, lp(WRAP, WRAP))
        roomBar = RoomBar(this)
        box.addView(texts, lp(FILL, WRAP))
        box.addView(roomBar, lp(FILL, box.dp(4f), top = box.dp(2f)))
        all.addView(box, lp(FILL, WRAP, start = box.dp(18f), top = box.dp(8f), end = box.dp(18f)))
        roomBox = box
    }

    private fun makeList(all: LinearLayout) {
        val box = column(this).apply {
            background = SkPills.panel(context, SkPills.REGULAR_DP, 16f, ink(SkRole.FILE_BOX_FRAME), Color.TRANSPARENT)
            rounded(16f)
            val frame = dp(SkPills.REGULAR_DP)
            setPadding(frame, frame, frame, frame)
        }
        val top = row(this).apply {
            minimumHeight = dp(48f)
            setPaddingRelative(dp(16f), 0, dp(8f), 0)
        }
        count = words(this, 14f, SkRole.NOTE, most = 2)
        top.addView(count, lp(0, WRAP, 1f, end = top.dp(8f)))
        listAction = Pill(this, false, 14f)
        if (mode != SkFileMode.OPEN) {
            listAction.setText(R.string.sk_files_new_directory)
            listAction.icon(SkIcons.Icon.DIRECTORY_ADD, SkRoles.get(this, SkRole.FILE_DIRECTORY))
            listAction.setOnClickListener { newDirectory() }
        }
        top.addView(listAction, lp(WRAP, WRAP))
        box.addView(top, lp(FILL, WRAP))
        line(box)
        says = words(this, 15f, SkRole.NOTE).apply { setPadding(dp(16f), dp(16f), dp(16f), dp(16f)) }
        box.addView(says, lp(FILL, WRAP))

        val host = FrameLayout(this)
        entries = Entries(this, pictures, ::stand)
        list = RecyclerView(this).apply {
            itemAnimator = null
            clipToPadding = false
            isVerticalScrollBarEnabled = false
            layoutManager = GridLayoutManager(context, 1).apply { spanSizeLookup = entries.spans }
            adapter = entries
        }
        host.addView(list, FrameLayout.LayoutParams(FILL, FILL))
        host.addView(Grip(this, list, entries), FrameLayout.LayoutParams(host.dp(20f), FILL, Gravity.END))
        host.addOnLayoutChangeListener { _, l, _, r, _, ol, _, or, _ -> if (r - l != or - ol) host.post { if (!isFinishing) showList() } }
        listHost = host
        box.addView(host, lp(FILL, 0, 1f))
        all.addView(box, lp(FILL, 0, 1f, start = box.dp(14f), top = box.dp(10f), end = box.dp(14f), bottom = box.dp(4f)))
        listBox = box
    }

    private fun makeFoot(all: LinearLayout) {
        val foot = column(this).apply { setPadding(dp(14f), dp(6f), dp(14f), dp(14f)) }
        val label = row(this).apply { setPaddingRelative(dp(4f), 0, 0, dp(4f)) }
        label.addView(picture(this, SkIcons.Icon.EDIT, SkRoles.get(this, SkRole.FILE_NAME), 18f))
        label.addView(words(this, 14f, SkRole.DIALOG_TEXT, getString(R.string.sk_files_name), bold = true), lp(WRAP, WRAP, start = label.dp(6f)))
        nameLabel = label
        if (mode == SkFileMode.SAVE) {
            foot.addView(label, lp(FILL, WRAP))
            foot.addView(makeName(), lp(FILL, WRAP))
        }
        val pills = Foot(this)
        pills.addView(Pill(this, false, 16f).icon(SkIcons.Icon.CLOSE, SkRoles.get(this, SkRole.BUTTON_TEXT)).apply {
            setText(R.string.cancel)
            setOnClickListener { leave() }
        })
        go = Pill(this, true, 16f).icon(modeIcon, modeColor)
        go.setOnClickListener { taken() }
        pills.addView(go)
        foot.addView(pills, lp(FILL, WRAP, top = foot.dp(12f)))
        all.addView(foot, lp(FILL, WRAP))
    }

    private fun makeName(): View {
        val box = row(this).apply { setPaddingRelative(dp(12f), 0, dp(2f), 0) }
        fun frame(on: Boolean) {
            box.background = SkPills.panel(this, if (on) 2f else SkPills.REGULAR_DP, 14f, SkRoles.get(this, SkRole.FIELD_LINE), Color.TRANSPARENT)
        }
        frame(false)
        val icon = androidx.appcompat.widget.AppCompatImageView(this)
        box.addView(icon, lp(box.dp(24f), box.dp(24f)))
        val field = AppCompatEditText(this)
        bare(field)
        field.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
        // a long name wraps, but holds no line break
        field.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        field.setHorizontallyScrolling(false)
        field.maxLines = 3
        field.imeOptions = EditorInfo.IME_ACTION_DONE or EditorInfo.IME_FLAG_NO_EXTRACT_UI
        field.contentDescription = getString(R.string.sk_files_name)
        field.setPadding(0, field.dp(11f), field.dp(12f), field.dp(11f))
        field.setOnFocusChangeListener { _, on -> frame(on) }
        field.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable) {
                icon.setImageDrawable(SkIcons.drawable(this@SkFileDialogActivity, fileIcon(s.toString()), SkRoles.get(this@SkFileDialogActivity, SkRole.FILE_NAME), 24f))
                if (::go.isInitialized) showMain()
            }
        })
        field.setText(restoredName ?: intent.getStringExtra(SkFileChoice.NAME).orEmpty())
        box.addView(field, lp(0, WRAP, 1f, start = box.dp(12f)))
        nameField = field
        return box
    }

    // ------------------------------------------------------------------ what is shown

    /** What steps aside in the room there is, and everything that follows the search. */
    private fun arrange() {
        if (panel.height == 0) return
        val one = resources.displayMetrics.density
        val high = (panel.height - panel.paddingTop - panel.paddingBottom) / one
        val across = (panel.width - panel.paddingLeft - panel.paddingRight) / one
        val s = search
        val f = found
        val helping = s?.panel != null
        val canFilter = !helping && spec != null && f != null && f.error == null
        // opened filters take the room of the head, the path and the storage, never that of the list and the pills
        val filtering = canFilter && filters.isUnfolded && high < 1100
        val low = filtering || high < if (s == null) 560 else 700
        val veryLow = high < 330

        head.shown(!low)
        headLine.shown(!low)
        tools.shown(!veryLow)
        noTools.shown(veryLow)
        searchTool.show(if (s == null) SkIcons.Icon.SEARCH else SkIcons.Icon.SEARCH_OFF, if (s == null) R.string.sk_files_search_by else R.string.sk_files_search_end)
        orderTool.show(orderIcon(order), R.string.sk_files_sort)
        lookTool.show(lookIcon(look), R.string.sk_files_look)
        hiddenTool.show(if (hidden) SkIcons.Icon.EYE else SkIcons.Icon.EYE_OFF, if (hidden) R.string.sk_files_hidden else R.string.sk_files_hidden_off)

        searchHead.shown(s != null)
        val all = f?.all ?: NOTHING
        if (s != null) searchHead.show(s, all, tagList, !veryLow, !veryLow && !(filtering && high < 700))
        searchPanel.shown(helping)
        if (s != null && helping) searchPanel.show(s, all, tagList, across < 480)
        pathBox.shown(!helping && !filtering)
        roomBox.shown(!helping && !low)
        filters.shown(canFilter && !veryLow)
        if (canFilter && !veryLow) {
            filters.mostRoom = Math.round(((high - 390) / 2).coerceIn(80f, 330f) * one)
            filters.isLittle = low
            filters.setModel(SkFileFilters.model(this, s!!, f!!))
        }
        listBox.shown(!helping)
        nameLabel.shown(!veryLow)
        if (!helping) showList()
        showMain()
    }

    private fun showList() {
        val looking = spec != null
        val f = found
        if (looking) {
            groups = f?.groups.orEmpty()
        } else if (groups.singleOrNull()?.let { it.first == null && it.second === lying } != true) {
            groups = if (lying.isEmpty()) emptyList() else listOf(null to lying)
        }
        shown = if (looking) groups.flatMap { it.second } else lying
        val r = read
        count.text = when {
            looking -> getString(if (f == null || !f.done) R.string.sk_search_running else R.string.sk_search_results)
            r == null -> getString(R.string.sk_files_reading)
            r.entries == null -> ""
            else -> shown.count { it.directory }.let { getString(R.string.sk_files_count, it, shown.size - it) }
        }
        if (mode == SkFileMode.OPEN) {
            val can = if (several) shown.filter { takes(it) }.map { it.path } else emptyList()
            listAction.shown(can.isNotEmpty())
            if (can.isNotEmpty()) {
                val every = marked.containsAll(can)
                listAction.setText(if (every) R.string.sk_files_mark_none else R.string.sk_files_mark_all)
                listAction.icon(if (every) SkIcons.Icon.CHECK_NONE else SkIcons.Icon.CHECK_ALL, SkRoles.get(this, SkRole.BUTTON_TEXT))
                listAction.setOnClickListener { mark(if (every) emptySet() else marked + can) }
            }
        }
        val error = f?.error?.takeIf { looking }
        val message = when {
            error != null -> getString(R.string.sk_search_regex_error, error)
            shown.isNotEmpty() -> null
            looking -> if (f?.done == true) getString(R.string.sk_files_none) else null
            r == null -> null
            r.entries == null -> getString(R.string.sk_files_unreadable)
            r.entries.isEmpty() -> getString(R.string.sk_files_empty)
            else -> getString(R.string.sk_files_none)
        }
        says.shown(message != null)
        says.text = message
        says.setTextColor(SkRoles.get(this, if (error != null || !looking && r != null && r.entries == null) SkRole.FILE_WARNING else SkRole.NOTE))
        listHost.shown(message == null)
        if (message != null || listHost.width == 0) return

        val columns = entries.columnsFor(listHost.width, look)
        val manager = list.layoutManager as GridLayoutManager
        // rows of every look are of another kind: the old ones are not to be measured in the new columns
        if (entries.look != look) list.recycledViewPool.clear()
        if (manager.spanCount != columns) manager.spanCount = columns
        val tiles = look == SkFiles.Look.TILES || look == SkFiles.Look.LARGE
        list.setPadding(0, if (tiles) list.dp(2f) else 0, 0, list.dp(8f))
        val here = volume?.takeIf { it.root == at }?.label ?: at.name
        entries.show(at, here, groups, look, columns, panel.width / resources.displayMetrics.density >= 560)
        // another list begins at its top
        val now = listOf(at, order, hidden, spec, look)
        if (now != listIs) manager.scrollToPositionWithOffset(0, 0)
        listIs = now
    }

    private fun takenPaths(): List<String> = if (marked.isEmpty()) emptyList() else shown.filter { it.path in marked }.map { it.path }

    private fun showMain() {
        // what is out of sight is not taken along
        val taken = if (mode == SkFileMode.OPEN) takenPaths() else emptyList()
        go.text = when (mode) {
            SkFileMode.SAVE -> getString(R.string.sk_files_save)
            SkFileMode.OPEN -> if (several && taken.isNotEmpty()) getString(R.string.sk_files_open_several, taken.size) else getString(R.string.sk_files_open)
            SkFileMode.DIRECTORY -> getString(R.string.sk_files_use)
        }
        // nothing is saved into, or chosen as, a directory that cannot be read
        go.can(
            read?.entries != null && when (mode) {
                SkFileMode.SAVE -> written().isNotEmpty()
                SkFileMode.OPEN -> taken.isNotEmpty()
                SkFileMode.DIRECTORY -> true
            },
        )
    }

    private fun written(): String = nameField?.text?.toString()?.trim().orEmpty().let { if (it == "." || it == ".." || '/' in it) "" else it }

    private fun takes(e: SkFiles.Entry) = mode == SkFileMode.OPEN && !e.directory && endings.let { it == null || SkFiles.ending(e.name) in it }

    private fun stand(e: SkFiles.Entry): Stand = when {
        e.directory -> Stand({ enter(File(at, e.path)) }, marked = false, bright = true)
        takes(e) -> Stand({ mark(if (!several) setOf(e.path) else if (e.path in marked) marked - e.path else marked + e.path) }, e.path in marked, bright = true)
        // when saving, a file that is there lends its name
        mode == SkFileMode.SAVE -> Stand({ nameField?.setText(e.name) }, marked = false, bright = false)
        else -> Stand(null, marked = false, bright = false)
    }

    private fun mark(to: Set<String>) {
        marked = to
        showList()
        showMain()
    }

    // ------------------------------------------------------------------ reading and looking

    /** The marks are dropped, and a search ends, where another directory is entered. */
    private fun enter(dir: File, first: Boolean = false) {
        closeMenu()
        if (!first && dir == at) return
        at = dir
        marked = emptySet()
        // the storage that holds the open directory; null above all of them, where a typed path may lead
        volume = volumes.filter { at == it.root || at.path.startsWith(it.root.path + "/") }.maxByOrNull { it.root.path.length }
        endSearch()
        showPath()
        load()
    }

    private fun load() {
        val mine = ++reading
        val dir = at
        val by = order
        val withHidden = hidden
        read = null
        lying = emptyList()
        lately = emptyList()
        arrange()
        work(disk) {
            val entries = runCatching { SkFiles.list(dir) }.getOrNull()
            val sorted = arranged(entries, by, withHidden)
            main.post {
                if (mine != reading) return@post
                read = Read(dir, entries)
                lying = sorted
                if (by != order || withHidden != hidden) sort() else arrange()
            }
            val root = volume?.root ?: dir
            val all = root.totalSpace
            val free = root.usableSpace
            val before = used.map { File(it) }.filter { it != dir && it.isDirectory }.take(6)
            main.post {
                if (mine != reading) return@post
                lately = before
                showRoom(all, free)
            }
        }
    }

    private fun arranged(all: List<SkFiles.Entry>?, by: SkFiles.Order, withHidden: Boolean) = SkFiles.sorted(all.orEmpty().filter { withHidden || !it.name.startsWith(".") }, by)

    /** The same directory in another order, or with the hidden files or without them. */
    private fun sort() {
        val r = read
        if (r == null) return arrange()
        val mine = ++reading
        val by = order
        val withHidden = hidden
        work(disk) {
            val sorted = arranged(r.entries, by, withHidden)
            main.post {
                if (mine != reading) return@post
                lying = sorted
                arrange()
            }
        }
    }

    private fun showRoom(all: Long, free: Long) {
        val low = all > 0 && free < all / 10
        roomUsed.text = if (all > 0) getString(R.string.sk_files_used, SkFiles.size(all - free), SkFiles.size(all)) else " "
        roomFree.text = if (all > 0) getString(R.string.sk_files_free, SkFiles.size(free)) else " "
        roomFree.setTextColor(SkRoles.get(this, if (low) SkRole.FILE_WARNING else SkRole.NOTE))
        roomBar.part = if (all > 0) (all - free).toFloat() / all else 0f
        roomBar.low = low
    }

    private fun openSearch() {
        closeMenu()
        search = SkSearchState { searched() }
        walk()
        arrange()
        searchHead.field.requestFocus()
        searchHead.field.post { keyboard()?.showSoftInput(searchHead.field, 0) }
    }

    private fun endSearch() {
        if (search == null) return
        search = null
        spec = null
        tree = null
        found = null
        walking++
        finding++
        hideKeyboard()
        arrange()
    }

    private fun searched() {
        val s = search ?: return
        if (s.panel != null) hideKeyboard()
        if (s.spec != spec) find() else arrange()
    }

    /** The names are walked from the opening of the search on, so that they are there when something is typed. */
    private fun walk() {
        val mine = ++walking
        val names = SkFileTree(at, hidden)
        tree = names
        work(disk) { runCatching { names.walk { mine == walking } } }
        find(again = true)
    }

    private fun find(again: Boolean = false) {
        val s = search ?: return
        val names = tree ?: return
        val want = s.spec
        if (!again && want == spec) return
        spec = want
        val mine = ++finding
        if (want == null) {
            found = null
            return arrange()
        }
        val by = order
        val tags = tagList
        arrange()
        work(disk) {
            val finder = names.Finder(want, tags, by)
            var wait = 100L
            try {
                while (mine == finding) {
                    val now = finder.more { mine == finding } ?: break
                    main.post {
                        if (mine != finding) return@post
                        found = now
                        arrange()
                    }
                    if (now.done) break
                    Thread.sleep(wait)
                    wait = (wait * 2).coerceAtMost(1000)
                }
            } catch (e: InterruptedException) {
                // the dialog is closing
            }
        }
    }

    private fun keyboard() = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager

    private fun hideKeyboard() {
        keyboard()?.hideSoftInputFromWindow(panel.windowToken, 0)
        panel.requestFocus()
    }

    // ------------------------------------------------------------------ the path and the menus

    /**
     * The path in a box: the storage, which opens the places, and every directory down to the open one, each a way there.
     * A long press anywhere on it asks for a path to be typed.
     */
    private fun showPath() {
        pathBox.removeAllViews()
        val root = volume?.root
        val parts = generateSequence(at) { if (it == root) null else it.parentFile }.toList().reversed()
        val first = row(this).apply {
            setPaddingRelative(dp(12f), 0, 0, 0)
            contentDescription = getString(R.string.sk_files_places)
            background = SkPills.frame(context, 0f, ink(SkRole.ACCENT), Color.TRANSPARENT)
            setOnClickListener { openMenu(Menu.PLACES) }
            setOnLongClickListener { typePath() }
        }
        val alone = parts.size == 1
        first.addView(picture(this, SkIcons.Icon.DIRECTORY, SkRoles.get(this, SkRole.FILE_DIRECTORY), 22f))
        first.addView(
            words(this, 15f, if (alone) SkRole.DIALOG_TEXT else SkRole.NOTE, volume?.label ?: "/", alone, 1).apply {
                maxWidth = dp(180f)
                setPadding(0, dp(10f), 0, dp(10f))
            },
            lp(WRAP, WRAP, start = first.dp(8f)),
        )
        first.addView(picture(this, SkIcons.Icon.DOWN, SkRoles.get(this, SkRole.NOTE), 20f))
        pathBox.addView(first, lp(WRAP, WRAP))

        val steps = row(this).apply {
            setPaddingRelative(0, 0, dp(8f), 0)
            setOnLongClickListener { typePath() }
        }
        for (dir in parts.drop(1)) {
            val last = dir == at
            steps.addView(picture(this, SkIcons.Icon.CHEVRON, SkRoles.get(this, SkRole.NOTE), 18f))
            steps.addView(words(this, 15f, if (last) SkRole.DIALOG_TEXT else SkRole.NOTE, dir.name, last, 1, cut = null).apply {
                setPadding(dp(8f), dp(10f), dp(8f), dp(10f))
                background = SkPills.frame(context, 0f, ink(SkRole.ACCENT), Color.TRANSPARENT)
                setOnClickListener { if (!last) enter(dir) }
                setOnLongClickListener { typePath() }
            })
        }
        val scroll = HorizontalScrollView(this).keepInside().apply {
            isHorizontalScrollBarEnabled = false
            isFillViewport = true
            addView(steps, FrameLayout.LayoutParams(WRAP, WRAP))
            // the open directory is the end of the path, and the end is what is in sight
            addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ -> v.post { fullScroll(if (v.layoutDirection == View.LAYOUT_DIRECTION_RTL) View.FOCUS_LEFT else View.FOCUS_RIGHT) } }
        }
        pathBox.addView(scroll, lp(0, WRAP, 1f))
    }

    private fun closeMenu() {
        menuLayer?.let { panel.removeView(it) }
        menuLayer = null
    }

    /** Drawn inside the panel, not as a popup, so that it stays within it in every size. */
    private fun openMenu(which: Menu) {
        closeMenu()
        val places = which == Menu.PLACES
        val layer = FrameLayout(this).apply { setOnClickListener { closeMenu() } }
        val rows = column(this).apply { setPadding(dp(10f), dp(10f), dp(10f), dp(10f)) }
        val tool = SkRoles.get(this, SkRole.FILE_TOOL)
        val directory = SkRoles.get(this, SkRole.FILE_DIRECTORY)
        fun add(v: View) = rows.addView(v, lp(FILL, WRAP, top = if (rows.childCount > 0) rows.dp(8f) else 0))
        fun word(text: Int) = add(words(this, 13f, SkRole.NOTE, getString(text)).apply { setPaddingRelative(dp(6f), dp(2f), 0, 0) })
        when (which) {
            Menu.ORDER -> SkFiles.Order.values().forEach { o ->
                val label = when (o) {
                    SkFiles.Order.NAME -> R.string.sk_files_sort_name
                    SkFiles.Order.DATE -> R.string.sk_files_sort_date
                    SkFiles.Order.SIZE -> R.string.sk_files_sort_size
                    SkFiles.Order.KIND -> R.string.sk_files_sort_kind
                }
                add(menuRow(orderIcon(o), tool, getString(label), o == order) {
                    closeMenu()
                    order = o
                    prefs.edit().putInt(ORDER, o.ordinal).apply()
                    sort()
                    if (search != null) find(again = true)
                })
            }
            Menu.LOOK -> SkFiles.Look.values().forEach { l ->
                val label = when (l) {
                    SkFiles.Look.COLUMNS -> R.string.sk_files_look_columns
                    SkFiles.Look.LIST -> R.string.sk_files_look_list
                    SkFiles.Look.COMPACT -> R.string.sk_files_look_compact
                    SkFiles.Look.TILES -> R.string.sk_files_look_tiles
                    SkFiles.Look.LARGE -> R.string.sk_files_look_large
                }
                add(menuRow(lookIcon(l), tool, getString(label), l == look) {
                    closeMenu()
                    look = l
                    prefs.edit().putString(lookKey, l.name).apply()
                    arrange()
                })
            }
            Menu.PLACES -> {
                word(R.string.sk_files_storages)
                volumes.forEach { v -> add(menuRow(SkIcons.Icon.STORAGE, directory, v.label, v === volume) { enter(v.root) }) }
                if (lately.isNotEmpty()) word(R.string.sk_files_used_last)
                lately.forEach { dir -> add(menuRow(SkIcons.Icon.HISTORY, directory, volumes.firstOrNull { it.root == dir }?.label ?: dir.name, below = dir.path) { enter(dir) }) }
                add(menuRow(SkIcons.Icon.KEYBOARD, tool, getString(R.string.sk_files_type_path)) {
                    closeMenu()
                    typePath()
                })
            }
        }
        val scroll = ScrollView(this).apply {
            background = SkPills.panel(context, 1.5f, 18f, ink(SkRole.MENU_FRAME), ink(SkRole.MENU_GROUND))
            rounded(18f)
            isVerticalScrollBarEnabled = false
            isClickable = true
            addView(rows)
        }
        val side = panel.dp(14f)
        val inner = panel.width - panel.paddingLeft - panel.paddingRight
        val under = if (places) pathBox.bottom else tools.bottom
        layer.addView(scroll, FrameLayout.LayoutParams(minOf(inner - 2 * side, panel.dp(if (places) 360f else 250f)), WRAP, if (places) Gravity.START or Gravity.TOP else Gravity.END or Gravity.TOP).apply {
            marginStart = side
            marginEnd = side
            topMargin = under
            bottomMargin = side
        })
        panel.addView(layer, FrameLayout.LayoutParams(FILL, FILL))
        menuLayer = layer
    }

    /** A row of a menu: a pill as wide as the menu; the one in use has the thick frame, bold words and a tick. */
    private fun menuRow(icon: SkIcons.Icon, tint: Int, label: String, chosen: Boolean = false, below: String = "", tap: () -> Unit): View = row(this).apply {
        background = SkPills.frame(context, chosen, ink(SkRole.MENU_ROW_FRAME))
        minimumHeight = dp(42f)
        setPadding(dp(14f), dp(6f), dp(14f), dp(6f))
        isSelected = chosen
        setOnClickListener { tap() }
        addView(picture(context, icon, tint, 22f))
        val text = column(context)
        text.addView(words(context, 16f, SkRole.MENU_LABEL, label, chosen, 1, TextUtils.TruncateAt.MIDDLE, 20f))
        if (below.isNotEmpty()) text.addView(words(context, 12f, SkRole.NOTE, below, most = 1, cut = TextUtils.TruncateAt.START, line = 15f))
        addView(text, lp(0, WRAP, 1f, start = dp(12f)))
        if (chosen) addView(picture(context, SkIcons.Icon.CHECK, ink(SkRole.MENU_LABEL), 20f), lp(WRAP, WRAP, start = dp(8f)))
    }

    private fun orderIcon(o: SkFiles.Order) = when (o) {
        SkFiles.Order.NAME -> SkIcons.Icon.BY_NAME
        SkFiles.Order.DATE -> SkIcons.Icon.CLOCK
        SkFiles.Order.SIZE -> SkIcons.Icon.SCALE
        SkFiles.Order.KIND -> SkIcons.Icon.KINDS
    }

    private fun lookIcon(l: SkFiles.Look) = when (l) {
        SkFiles.Look.COLUMNS -> SkIcons.Icon.COLUMNS
        SkFiles.Look.LIST -> SkIcons.Icon.ROWS
        SkFiles.Look.COMPACT -> SkIcons.Icon.COMPACT
        SkFiles.Look.TILES -> SkIcons.Icon.TILES
        SkFiles.Look.LARGE -> SkIcons.Icon.GRID
    }

    // ------------------------------------------------------------------ the small dialogs

    /** A dialog with one field; [take] says what is wrong with what was written, or null where it was taken. */
    @SuppressLint("InflateParams")
    private fun askFor(title: Int, hint: Int, text: String, yes: Int, take: (String) -> Int?) {
        closeMenu()
        val box = column(this).apply { setPadding(dp(20f), dp(12f), dp(20f), 0) }
        val field = field(this, hint, text)
        val wrong = words(this, 14f, SkRole.FILE_WARNING).apply { shown(false) }
        box.addView(field, lp(FILL, WRAP))
        box.addView(wrong, lp(FILL, WRAP, top = box.dp(8f)))
        val dialog = AlertDialog.Builder(this).setTitle(title).setView(box).setPositiveButton(yes, null).setNegativeButton(R.string.cancel, null).showDressed()
        fun go() {
            val why = take(field.text.toString().trim())
            if (why == null) return dialog.dismiss()
            wrong.setText(why)
            wrong.shown(true)
        }
        // a name that cannot be used leaves the dialog open
        dialog.getButton(AlertDialog.BUTTON_POSITIVE)?.setOnClickListener { go() }
        field.setOnEditorActionListener { _, _, _ ->
            go()
            true
        }
        field.requestFocus()
        field.post { keyboard()?.showSoftInput(field, 0) }
    }

    private fun newDirectory() = askFor(R.string.sk_files_new_directory, R.string.sk_files_directory_name, "", R.string.sk_files_make) { name ->
        val dir = File(at, name)
        if (name.isEmpty() || name == "." || name == ".." || '/' in name || !runCatching { dir.mkdir() }.getOrDefault(false)) R.string.sk_files_make_failed
        else {
            enter(dir)
            null
        }
    }

    private fun typePath(): Boolean {
        askFor(R.string.sk_files_go_path, R.string.sk_files_path, at.path, R.string.sk_files_go) { text ->
            val to = SkFiles.typed(text)
            val dir = if (to == null) null else if (to.isDirectory) to else if (to.isFile) to.parentFile else null
            if (dir == null) R.string.sk_files_no_path
            else {
                enter(dir)
                null
            }
        }
        return true
    }

    // ------------------------------------------------------------------ the answer

    private fun taken() {
        when (mode) {
            SkFileMode.DIRECTORY -> finishWith(listOf(at))
            SkFileMode.OPEN -> takenPaths().takeIf { it.isNotEmpty() }?.let { paths -> finishWith(paths.map { File(at, it) }) }
            SkFileMode.SAVE -> {
                val name = written()
                val file = File(at, name)
                if (name.isEmpty() || file.isDirectory) return
                if (!file.exists()) return finishWith(listOf(file))
                // a file that is there is replaced only on a second word
                AlertDialog.Builder(this)
                    .setTitle(R.string.sk_files_replace_title)
                    .setMessage(getString(R.string.sk_files_replace_one, name))
                    .setPositiveButton(R.string.sk_files_replace) { _, _ -> finishWith(listOf(file)) }
                    .setNegativeButton(R.string.cancel, null)
                    .showDressed(destructive = true)
            }
        }
    }

    private fun finishWith(files: List<File>) {
        val answer = Intent().putExtra(SkFileChoice.PATHS, files.map { it.path }.toTypedArray())
        // one file that was found further down stands for its own directory
        val dir = if (mode == SkFileMode.DIRECTORY) at else if (files.size == 1) files[0].parentFile ?: at else at
        prefs.edit().putString(USED, SkFiles.used(used, dir.path).joinToString("\n")).apply()
        setResult(Activity.RESULT_OK, answer)
        leave()
    }

    companion object {
        /** Stored: never rename. They travel in the UI export, [USED] excepted: it is the device's own. */
        private const val ORDER = "sk_files_order"
        private const val HIDDEN = "sk_files_hidden"
        private const val LOOK = "sk_files_look_"
        internal const val USED = "sk_files_used"

        private const val AT = "at"
        private const val WRITTEN = "written"
        private const val OUTSIDE = "outside"
        private val NOTHING = SkCounted()
    }
}
