package app.simple.felicity.shiroikuma.dialog

import app.simple.felicity.utils.SkFlash
import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import android.app.Activity
import android.content.ClipData
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.text.TextUtils
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.appcompat.app.AlertDialog
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.RecyclerView
import java.io.IOException
import app.simple.felicity.R

/**
 * Fork (白い熊 音楽): our own share dialog in place of the system's sheet, ported from 白い熊 書類管理 (skui/SkShareDialog.kt) by
 * the section "Share dialog" of the black-yellow-theme skill.
 *
 * Every app that takes what is shared is a pill; held and moved it is put in order, held and let go it opens its menu ("Edit…"
 * first, see [SkShareEditor]). "Add…", always last, adds a direct target - one destination inside another app
 * ([SkShareDestination]) - and brings hidden apps back. The list runs down to the frame, Cancel floats over it ([SkScrollPane]).
 */
class SkShareDialog private constructor(private val activity: ComponentActivity, private val send: Intent, found: Found) {
    /** What is there to be shown, looked up away from the main thread: with dozens of apps it takes a while. */
    private class Found(val pills: List<Entry>, val offering: List<Pair<String, String>>)

    /** A pill of the dialog: an app, by its activity, or a direct target. */
    private class Entry(val pill: SkSharePill, val component: ComponentName?)

    private val entries = ArrayList<Entry>()
    private var offering: List<Pair<String, String>> = emptyList()
    private var edits: Map<String, SkShare.Edit> = emptyMap()
    private val adapter = Rows()
    private val grid = GridLayoutManager(activity, 1)
    private val list = RecyclerView(activity)
    private val dialog: AlertDialog
    private var isGone = false

    private fun dp(value: Float): Int = SkPills.dp(activity, value)
    private fun ink(role: SkRole): Int = SkRoles.get(activity, role)

    init {
        take(found)
        list.layoutManager = grid
        list.adapter = adapter
        list.overScrollMode = View.OVER_SCROLL_NEVER
        ItemTouchHelper(Drag()).attachToRecyclerView(list)
        val cancel = pillButton(activity, R.string.cancel, false).apply {
            // the ground behind it: the list runs on below
            background = SkPills.frame(context, SkPills.REGULAR_DP, ink(SkRole.DIALOG_BUTTON_FRAME), SkSharePill.pillGround(context))
            setPadding(paddingLeft, 0, paddingRight, 0)
            setOnClickListener { dialog().dismiss() }
        }
        // "Add…" is not counted
        val pane = SkScrollPane(activity, list, cancel) { last -> "${minOf(last + 1, entries.size)}/${entries.size}" }
        pane.onScreenChanged = { fit() }
        columns()
        dialog = AlertDialog.Builder(activity)
            .setCustomTitle(dialogTitle(activity, R.string.sk_share_title, SkIcons.Icon.SHARE, SkRole.ICON_SHARE))
            .setView(pane)
            .create()
        dialog.setOnDismissListener {
            isGone = true
            activity.finish()
        }
        dialog.show()
        // its width is its own: [fit] leaves the room at the sides
        dialog.dress(inset = 0)
        fit()
    }

    // the dialog is not there yet where the listeners are written
    private fun dialog(): AlertDialog = dialog

    private fun columns(): Int {
        val columns = if (activity.resources.configuration.screenWidthDp >= 600) 2 else 1
        if (grid.spanCount != columns) grid.spanCount = columns
        return columns
    }

    /** As tall as its content, but clear of the bars of the system: the rest scrolls. */
    private fun fit() {
        if (isGone) return
        val window = dialog.window ?: return
        val screen = activity.window.decorView
        if (screen.height == 0) return
        val bars = ViewCompat.getRootWindowInsets(screen)?.getInsetsIgnoringVisibility(WindowInsetsCompat.Type.systemBars())
        val bar = maxOf(bars?.top ?: 0, bars?.bottom ?: 0)
        val width = minOf(screen.width - dp(32f), dp(if (columns() == 2) 620f else 420f))
        val panel = window.decorView
        panel.measure(
            View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(screen.height - 2 * (bar + dp(8f)), View.MeasureSpec.AT_MOST)
        )
        window.setLayout(width, panel.measuredHeight)
        // measured here with another room than it is laid out with
        panel.requestLayout()
    }

    private fun take(found: Found) {
        entries.clear()
        entries += SkShare.sortByOrder(found.pills) { it.pill.key }
        offering = found.offering
        edits = SkShare.edits
    }

    /** The pills once more, after something was changed that is kept. */
    @SuppressLint("NotifyDataSetChanged")
    private fun reload(toTop: Boolean = false) = load(activity, send) { found ->
        if (isGone) return@load
        take(found)
        adapter.notifyDataSetChanged()
        if (toTop) list.scrollToPosition(0)
        list.post { fit() }
    }

    // ---- sending

    private fun send(entry: Entry) {
        val link = entry.pill.link
        val intent = if (link == null) {
            // a task of its own for the other app, as the system's sheet gives it
            Intent(send).setComponent(entry.component).addFlags(Intent.FLAG_ACTIVITY_NEW_DOCUMENT or Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
        } else {
            if (entry.pill.appIcon() == null) return toast(R.string.sk_share_app_missing)
            val to = try {
                SkShareDestination.sending(activity, link, send)
            } catch (e: IOException) {
                null
            }
            to ?: return toast(R.string.sk_share_link_not_taken)
        }
        val files = SkShareDestination.files(intent)
        if (files.isNotEmpty()) intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        for (file in files) {
            try {
                activity.grantUriPermission(intent.component!!.packageName, file, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (e: RuntimeException) {
                // the grant of the intent itself still stands
            }
        }
        try {
            activity.startActivity(intent)
        } catch (e: RuntimeException) { // no longer there, not allowed, or too long a text
            toast(R.string.sk_share_cannot_open)
        }
        dialog.dismiss()
    }

    private fun toast(text: Int) = SkFlash.show(activity, text, true)

    // ---- the menus

    private fun move(from: Int, to: Int) {
        entries.add(to, entries.removeAt(from))
        adapter.notifyItemMoved(from, to)
    }

    private fun keepOrder() = SkShare.saveOrder(entries.map { it.pill.key })

    /** Held and let go: what can be done with the pill. */
    private fun menu(entry: Entry) {
        val at = entries.indexOf(entry)
        if (at < 0) return
        val pill = entry.pill
        val rows = ArrayList<SkAction>()
        rows += SkAction(activity.getString(R.string.sk_share_edit), SkIcons.Icon.EDIT, SkIcons.Does.MESSAGE, true) {
            SkShareEditor(activity, pill, false, false) { reload() }
        }
        fun moveTo(to: Int) {
            val now = entries.indexOf(entry)
            if (now < 0 || to !in entries.indices) return
            move(now, to)
            list.scrollToPosition(to)
            keepOrder()
        }
        if (at > 0) rows += SkAction(activity.getString(R.string.sk_share_to_top), SkIcons.Icon.UP, SkIcons.Does.VIEW) { moveTo(0) }
        if (at < entries.size - 1) rows += SkAction(activity.getString(R.string.sk_share_to_bottom), SkIcons.Icon.DOWN, SkIcons.Does.VIEW) { moveTo(entries.size - 1) }
        if (SkShare.order.isNotEmpty()) rows += SkAction(activity.getString(R.string.sk_share_reset_order), SkIcons.Icon.RESET, SkIcons.Does.CONNECT) {
            SkShare.clearOrder()
            reload(true)
        }
        val link = pill.link
        if (link == null) rows += SkAction(activity.getString(R.string.sk_share_hide), SkIcons.Icon.EYE_OFF, SkIcons.Does.BLOCK) {
            SkShare.setHidden(pill.key, true)
            reload()
        } else rows += SkAction(activity.getString(R.string.sk_share_remove), SkIcons.Icon.DELETE, SkIcons.Does.DELETE) {
            SkShare.removeLink(link)
            reload()
        }
        actions(activity, pill.shownName(edits[pill.key]), rows)
    }

    /** "Add…": the apps that offer destinations of their own, and the hidden ones. */
    private fun addMenu() {
        val rows = ArrayList<SkAction>()
        for ((app, name) in offering) rows += SkAction(activity.getString(R.string.sk_share_link_in, name), SkIcons.Icon.ADD, SkIcons.Does.SHARE, true) { pick(app) }
        val hidden = SkShare.hidden
        if (hidden.isNotEmpty()) rows += SkAction(activity.getString(R.string.sk_share_hidden, hidden.size), SkIcons.Icon.EYE, SkIcons.Does.VIEW, true) { hiddenMenu() }
        if (rows.isEmpty()) return toast(R.string.sk_share_nothing_to_add)
        actions(activity, activity.getString(R.string.sk_share_add_title), rows)
    }

    private fun hiddenMenu() = actions(activity, activity.getString(R.string.sk_share_hidden_title), SkShare.hidden.map { key ->
        SkAction(edits[key]?.name ?: nameOf(key), SkIcons.Icon.EYE, SkIcons.Does.VIEW) {
            SkShare.setHidden(key, false)
            reload()
        }
    })

    // an app that is no longer installed goes by its address
    private fun nameOf(key: String): String = try {
        activity.packageManager.getActivityInfo(ComponentName.unflattenFromString(key)!!, 0).loadLabel(activity.packageManager).toString()
    } catch (e: Exception) {
        key
    }

    private fun pick(app: String) = pickDestination(activity, SkShareDestination.Request(app, null)) { picked ->
        val link = SkShare.Link.of(activity, app, picked)
        if (SkShare.links.any { it.key == link.key }) toast(R.string.sk_share_link_exists)
        // nothing of a protected contact is kept before it was looked at
        else if (picked.isProtected) SkShareEditor(activity, linkPill(activity, link), true, true) { reload(true) }
        else {
            SkShare.saveLink(null, link, null)
            reload(true)
        }
    }

    // ---- the list

    private inner class Holder(row: View, val icon: ImageView, val name: TextView, val more: ImageView) : RecyclerView.ViewHolder(row)

    // thick while it is carried
    private fun frame(entry: Entry?, thick: Boolean): Drawable = SkPills.frame(
        activity, if (thick) SkPills.MAIN_DP else SkPills.REGULAR_DP,
        entry?.pill?.frameColor(activity, edits[entry.pill.key]) ?: ink(SkRole.SHARE_FRAME), SkSharePill.pillGround(activity)
    )

    private inner class Rows : RecyclerView.Adapter<Holder>() {
        // the last one is "Add…"
        override fun getItemCount(): Int = entries.size + 1

        override fun onCreateViewHolder(parent: ViewGroup, type: Int): Holder {
            val icon = ImageView(activity)
            val name = words(activity, 16f, SkRole.SHARE_LABEL, most = 1)
            val more = picture(activity, SkIcons.Icon.CHEVRON, ink(SkRole.SHARE_LABEL), 24f)
            val row = row(activity).apply {
                layoutParams = RecyclerView.LayoutParams(FILL, WRAP).apply { setMargins(dp(3f), dp(3f), dp(3f), dp(3f)) }
                setPaddingRelative(dp(12f), dp(7f), dp(14f), dp(7f))
                addView(icon, lp(dp(28f), dp(28f), end = dp(10f)))
                addView(name, lp(0, WRAP, 1f))
                addView(more)
            }
            return Holder(row, icon, name, more)
        }

        override fun onBindViewHolder(holder: Holder, position: Int) {
            val entry = entries.getOrNull(position)
            val edit = entry?.let { edits[it.pill.key] }
            holder.icon.setImageDrawable(
                entry?.pill?.icon(activity, edit) ?: activity.getDrawable(R.drawable.sk_ic_share_add)!!.mutate().apply { setTint(ink(SkRole.SHARE_ADD)) }
            )
            holder.name.text = entry?.pill?.shownName(edit) ?: activity.getString(R.string.sk_share_add_more)
            holder.name.setTextColor(entry?.pill?.textColor(activity, edit) ?: ink(SkRole.SHARE_LABEL))
            holder.more.shown(entry == null)
            holder.itemView.background = frame(entry, false)
            holder.itemView.setOnClickListener { if (entry != null) send(entry) else addMenu() }
        }
    }

    private inner class Drag : ItemTouchHelper.Callback() {
        private var hasMoved = false
        private var carried: Entry? = null

        override fun getMovementFlags(list: RecyclerView, holder: RecyclerView.ViewHolder): Int =
            if (holder.bindingAdapterPosition !in entries.indices) 0
            else makeMovementFlags(ItemTouchHelper.UP or ItemTouchHelper.DOWN or if (grid.spanCount > 1) ItemTouchHelper.START or ItemTouchHelper.END else 0, 0)

        override fun onMove(list: RecyclerView, holder: RecyclerView.ViewHolder, target: RecyclerView.ViewHolder): Boolean {
            val from = holder.bindingAdapterPosition
            val to = target.bindingAdapterPosition
            if (from !in entries.indices || to !in entries.indices) return false
            move(from, to)
            hasMoved = true
            return true
        }

        override fun onSwiped(holder: RecyclerView.ViewHolder, direction: Int) = Unit

        override fun onSelectedChanged(holder: RecyclerView.ViewHolder?, state: Int) {
            super.onSelectedChanged(holder, state)
            if (state != ItemTouchHelper.ACTION_STATE_DRAG || holder == null) return
            hasMoved = false
            carried = entries.getOrNull(holder.bindingAdapterPosition)
            holder.itemView.background = frame(carried, true)
            holder.itemView.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        }

        override fun clearView(list: RecyclerView, holder: RecyclerView.ViewHolder) {
            super.clearView(list, holder)
            val entry = carried ?: return
            carried = null
            holder.itemView.background = frame(entry, false)
            if (hasMoved) keepOrder() else if (!isGone) menu(entry)
        }
    }

    companion object {
        /** Shares [send] - a SEND or SEND_MULTIPLE intent - by our dialog, in an activity of its own ([SkShareActivity]). */
        @JvmStatic
        fun open(context: Context, send: Intent) {
            val files = SkShareDestination.files(send)
            // the right to read goes by the clip data
            if (files.isNotEmpty() && send.clipData == null) {
                send.clipData = ClipData.newRawUri("", files[0]).apply { files.drop(1).forEach { addItem(ClipData.Item(it)) } }
            }
            val intent = Intent(context, SkShareActivity::class.java).putExtra(SkShareActivity.SEND, send)
            if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }

        internal fun show(activity: ComponentActivity, send: Intent) = load(activity, send) { SkShareDialog(activity, send, it) }

        private fun load(activity: ComponentActivity, send: Intent, then: (Found) -> Unit) {
            val app = activity.applicationContext
            Thread({
                val found = look(app, send)
                activity.runOnUiThread { if (!activity.isFinishing && !activity.isDestroyed) then(found) }
            }, "sk-share").start()
        }

        private fun look(context: Context, send: Intent): Found {
            val manager = context.packageManager
            val takesTargets = SkShareDestination.takesTargets(send)
            val hidden = SkShare.hidden.toSet()
            val pills = ArrayList<Entry>()
            if (takesTargets) SkShare.links.mapTo(pills) { Entry(linkPill(context, it), null) }
            val infos = try {
                manager.queryIntentActivities(Intent(send).setComponent(null), PackageManager.MATCH_DEFAULT_ONLY)
            } catch (e: RuntimeException) {
                emptyList()
            }
            // by the name the app has itself: an edited one moves nothing
            infos.filter { it.activityInfo.exported || it.activityInfo.packageName == context.packageName }.mapNotNull { info ->
                val component = ComponentName(info.activityInfo.packageName, info.activityInfo.name)
                if (component.flattenToString() in hidden) return@mapNotNull null
                val icon = runCatching { info.loadIcon(manager) }.getOrNull()
                Entry(SkSharePill(component.flattenToString(), info.loadLabel(manager).toString(), { icon }), component)
            }.sortedBy { it.pill.name.lowercase() }.toCollection(pills)
            return Found(pills, if (takesTargets) SkShareDestination.offeringApps(context) else emptyList())
        }

        /** A direct target whose app is gone stays, so that it can be removed. */
        private fun linkPill(context: Context, link: SkShare.Link): SkSharePill {
            val icon = runCatching { context.packageManager.getApplicationIcon(link.packageName) }.getOrNull()
            return SkSharePill(link.key, link.name, { icon }, link)
        }
    }
}

/** Asks an app for one of its destinations; [then] is told only of one that was chosen. */
internal fun pickDestination(activity: ComponentActivity, request: SkShareDestination.Request, then: (SkShareDestination.Picked) -> Unit) {
    var launcher: ActivityResultLauncher<SkShareDestination.Request>? = null
    launcher = activity.activityResultRegistry.register("sk_share_destination", SkShareDestination.PickContract()) { picked ->
        launcher?.unregister()
        if (picked != null) then(picked)
    }
    try {
        launcher.launch(request)
    } catch (e: RuntimeException) { // the app went away, or does not let us in
        launcher.unregister()
        SkFlash.show(activity, R.string.sk_share_app_missing, true)
    }
}

/** A row of a menu; one that deletes lends its red to the whole pill. */
internal class SkAction(val label: String, val icon: SkIcons.Icon, val does: SkIcons.Does, val opens: Boolean = false, val run: () -> Unit)

/** A menu as a dialog: every row a pill as wide as the menu, its icon in the colour of what it does. */
internal fun actions(context: Context, title: String, rows: List<SkAction>) {
    val box = column(context).apply { setPadding(dp(16f), dp(8f), dp(16f), dp(4f)) }
    val dialog = AlertDialog.Builder(context).setTitle(title)
        .setView(ScrollView(context).apply { addView(box) })
        .setNegativeButton(R.string.cancel, null).create()
    for (each in rows) {
        val deletes = each.does == SkIcons.Does.DELETE
        val label = if (deletes) SkRole.DELETE else SkRole.MENU_LABEL
        box.addView(row(context).apply {
            setPaddingRelative(dp(14f), dp(10f), dp(14f), dp(10f))
            background = SkPills.frame(context, false, ink(if (deletes) SkRole.DELETE else SkRole.MENU_ROW_FRAME))
            addView(picture(context, each.icon, SkIcons.color(context, each.does), 24f), lp(dp(24f), dp(24f), end = dp(12f)))
            addView(words(context, 16f, label, each.label), lp(0, WRAP, 1f))
            if (each.opens) addView(picture(context, SkIcons.Icon.CHEVRON, ink(label), 24f))
            setOnClickListener {
                dialog.dismiss()
                each.run()
            }
        }, lp(FILL, WRAP, top = SkPills.dp(context, 3f), bottom = SkPills.dp(context, 3f)))
    }
    dialog.show()
    dialog.dress()
}

/** The title of a dialog, with its icon as tall as the words. */
internal fun dialogTitle(context: Context, text: Int, icon: SkIcons.Icon, color: SkRole): TextView =
    dialogTitle(context, context.getString(text), icon, color)

internal fun dialogTitle(context: Context, text: CharSequence, icon: SkIcons.Icon, color: SkRole): TextView =
    words(context, 20f, SkRole.DIALOG_TITLE, text).apply {
        gravity = Gravity.CENTER_VERTICAL
        setPaddingRelative(dp(22f), dp(20f), dp(22f), dp(6f))
        SkIcons.onLabel(this, icon, ink(color), false, 0)
    }

/** A pill of a dialog's foot. */
internal fun pillButton(context: Context, text: Int, main: Boolean): TextView =
    words(context, 14f, SkRole.DIALOG_BUTTON_TEXT, context.getString(text), bold = main, most = 1, cut = TextUtils.TruncateAt.END).apply {
        gravity = Gravity.CENTER
        background = SkPills.frame(context, main, ink(SkRole.DIALOG_BUTTON_FRAME))
        setPaddingRelative(dp(18f), dp(9f), dp(18f), dp(9f))
    }
