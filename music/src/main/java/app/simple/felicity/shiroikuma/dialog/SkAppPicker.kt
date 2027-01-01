package app.simple.felicity.shiroikuma.dialog

import android.app.Activity
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.text.Editable
import android.text.InputType
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.TextUtils
import android.text.TextWatcher
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.view.Gravity
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.widget.AppCompatEditText
import androidx.core.view.isInvisible
import androidx.core.view.isVisible
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import java.text.Collator
import java.util.concurrent.Executors
import kotlin.concurrent.thread
import app.simple.felicity.R

/**
 * Fork (白い熊 音楽): the list of the installed apps, for choosing the icon of one, ported from 白い熊 書類管理
 * (skui/SkAppPicker.kt) - by name, with the search field (every word in the name or the app ID; found / all; the cross) and 族,
 * which leaves the sister apps only. The names are read in the background, and so is each icon, when its row comes into view.
 */
class SkAppPicker(
    private val activity: Activity,
    private val onPicked: (icon: Drawable) -> Unit
) {
    private class App(val info: ApplicationInfo, val name: String, val isSister: Boolean) {
        val words = SkTags.fold("$name\n${info.packageName}")
        var icon: Drawable? = null
    }

    private val density = activity.resources.displayMetrics.density
    private fun ink(role: SkRole): Int = SkRoles.get(activity, role)
    private fun dp(value: Int) = Math.round(value * density)

    private val packageManager = activity.packageManager
    private val iconExecutor = Executors.newSingleThreadExecutor()

    private var apps: List<App>? = null
    private var shown: List<App> = emptyList()
    private var isSisterOnly = false

    private val field = AppCompatEditText(activity)
    private val count = plainText(activity)
    private val clear = ImageView(activity)
    private val sister = plainText(activity)
    private val adapter = Adapter()
    private val list = RecyclerView(activity)
    private val dialog: AlertDialog

    init {
        // As high as the window lets it be: it does not jump while the list grows shorter.
        val content = object : LinearLayout(activity) {
            override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
                super.onMeasure(
                    widthMeasureSpec,
                    if (MeasureSpec.getMode(heightMeasureSpec) == MeasureSpec.AT_MOST) {
                        MeasureSpec.makeMeasureSpec(
                            MeasureSpec.getSize(heightMeasureSpec), MeasureSpec.EXACTLY
                        )
                    } else {
                        heightMeasureSpec
                    }
                )
            }
        }
        content.apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(4), dp(16), dp(4))
            // The field is not to open the keyboard by itself.
            isFocusableInTouchMode = true
            addView(buildField(), LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
            addView(sister, LinearLayout.LayoutParams(0, 0))
            addView(
                list,
                LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f)
            )
        }
        setUpSister()
        // The same threshold as in the share dialog.
        val columns = if (activity.resources.configuration.screenWidthDp >= 600) 2 else 1
        list.layoutManager = GridLayoutManager(activity, columns)
        list.adapter = adapter
        dialog = AlertDialog.Builder(activity)
            .setCustomTitle(dialogTitle(activity, R.string.sk_app_picker_title, SkIcons.Icon.APP, SkRole.ICON_CONTACT))
            .setView(content)
            .setNegativeButton(R.string.cancel, null)
            .setOnDismissListener { iconExecutor.shutdownNow() }
            .showDressed()
        dialog.window?.setSoftInputMode(
            WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or
                WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN
        )
        refresh()
        load()
    }

    // The look of the UI page's search field, with the count in it.
    private fun buildField(): LinearLayout =
        LinearLayout(activity).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPaddingRelative(dp(14), 0, dp(6), 0)
            background = SkPills.panel(activity, SkPills.REGULAR_DP, 100f, ink(SkRole.FIELD_LINE), Color.TRANSPARENT)
            addView(
                picture(activity, SkIcons.Icon.SEARCH, ink(SkRole.ICON_VIEW), 22f),
                LinearLayout.LayoutParams(dp(22), dp(22))
            )
            field.apply {
                bare(this)
                setHint(R.string.sk_app_picker_hint)
                textSize = 16f
                isSingleLine = true
                inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
                imeOptions = EditorInfo.IME_ACTION_SEARCH or EditorInfo.IME_FLAG_NO_EXTRACT_UI
                setPadding(dp(10), dp(9), dp(6), dp(9))
                addTextChangedListener(object : TextWatcher {
                    override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                    override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                    override fun afterTextChanged(s: Editable?) = refresh()
                })
            }
            addView(field, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
            count.textSize = 14f
            count.maxLines = 1
            addView(count)
            clear.apply {
                setImageDrawable(SkIcons.drawable(activity, SkIcons.Icon.CLOSE, ink(SkRole.ICON_BLOCK), 24f))
                contentDescription = activity.getString(R.string.sk_search_empty)
                scaleType = ImageView.ScaleType.CENTER
                setOnClickListener { field.setText("") }
            }
            addView(clear, LinearLayout.LayoutParams(dp(40), dp(40)))
        }

    private fun setUpSister() {
        val glow = SkFilterPrefs.measure(SkFilterMeasure.GLOW) * density
        val size = Math.round(34 * density + 2 * glow)
        sister.layoutParams = LinearLayout.LayoutParams(size, size)
        sister.text = "族"
        sister.textSize = 15f
        sister.gravity = Gravity.CENTER
        sister.includeFontPadding = false
        sister.setTextColor(ink(SkRole.ACCENT))
        sister.contentDescription = activity.getString(R.string.sk_sister_apps)
        sister.setOnClickListener {
            isSisterOnly = !isSisterOnly
            refresh()
        }
        // Held, it says what it does, as every filter.
        sister.setOnLongClickListener {
            AlertDialog.Builder(activity)
                .setTitle(R.string.sk_sister_apps)
                .setMessage(R.string.sk_sister_apps_help)
                .setPositiveButton(R.string.close, null)
                .showDressed()
            true
        }
    }

    private fun load() {
        thread(name = "sk-app-picker") {
            val collator = Collator.getInstance()
            val loaded = try {
                packageManager.getInstalledApplications(PackageManager.GET_META_DATA)
            } catch (e: Exception) {
                emptyList()
            }.map { info ->
                App(info, info.loadLabel(packageManager).toString(), isSister(info))
            }.sortedWith { a, b -> collator.compare(a.name, b.name) }
            activity.runOnUiThread {
                if (dialog.isShowing) {
                    apps = loaded
                    refresh()
                }
            }
        }
    }

    @Suppress("NotifyDataSetChanged")
    private fun refresh() {
        val words = SkTags.fold(field.text.toString()).split(' ', '\u3000').filter { it.isNotEmpty() }
        val all = apps
        shown = all.orEmpty().filter { app ->
            (!isSisterOnly || app.isSister) && words.all { it in app.words }
        }
        adapter.notifyDataSetChanged()
        list.scrollToPosition(0)
        clear.isInvisible = field.text.isNullOrEmpty()
        count.isVisible = all != null
        count.text = SpannableStringBuilder(shown.size.toString()).apply {
            setSpan(StyleSpan(Typeface.BOLD), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            setSpan(
                ForegroundColorSpan(ink(SkRole.FILTER_COUNT_FOUND)), 0, length,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
            val start = length
            append(" / ").append(all.orEmpty().size.toString())
            setSpan(
                ForegroundColorSpan(ink(SkRole.FILTER_COUNT_TOTAL)), start, length,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
        }
        sister.typeface = letters(activity, isSisterOnly)
        sister.background = skFilterFrame(activity, ink(SkRole.ACCENT), isSisterOnly)
    }

    private fun pick(app: App) {
        val icon = app.icon ?: app.info.loadIcon(packageManager)
        dialog.dismiss()
        onPicked(icon)
    }

    private inner class Holder(
        val row: LinearLayout,
        val icon: ImageView,
        val name: TextView
    ) : RecyclerView.ViewHolder(row) {
        var app: App? = null
    }

    private inner class Adapter : RecyclerView.Adapter<Holder>() {
        override fun getItemCount(): Int = shown.size

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
            val icon = ImageView(activity)
            val name = plainText(activity).apply {
                textSize = 16f
                setSingleLine()
                ellipsize = TextUtils.TruncateAt.END
                setTextColor(ink(SkRole.MENU_LABEL))
            }
            val row = LinearLayout(activity).apply {
                gravity = Gravity.CENTER_VERTICAL
                setPaddingRelative(dp(12), dp(7), dp(14), dp(7))
                background = SkPills.frame(activity, false, ink(SkRole.MENU_ROW_FRAME))
                addView(icon, LinearLayout.LayoutParams(dp(28), dp(28)).apply { marginEnd = dp(10) })
                addView(name, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
                layoutParams = RecyclerView.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
                    .apply { setMargins(dp(3), dp(3), dp(3), dp(3)) }
            }
            return Holder(row, icon, name)
        }

        override fun onBindViewHolder(holder: Holder, position: Int) {
            val app = shown[position]
            holder.app = app
            holder.name.text = app.name
            holder.icon.setImageDrawable(app.icon)
            holder.row.setOnClickListener { pick(app) }
            if (app.icon == null && !iconExecutor.isShutdown) {
                iconExecutor.execute {
                    // Scrolled past in the meantime: not worth reading now.
                    if (holder.app !== app) {
                        return@execute
                    }
                    val icon = app.info.loadIcon(packageManager)
                    activity.runOnUiThread {
                        app.icon = icon
                        if (holder.app === app) {
                            holder.icon.setImageDrawable(icon)
                        }
                    }
                }
            }
        }
    }

    companion object {
        private const val SISTER_PREFIX = "shiroikuma."
        private const val SISTER_META_DATA = "shiroikuma.automation.contract"

        /** Our apps by their app ID, and those that declare the contract for their data. */
        private fun isSister(info: ApplicationInfo): Boolean =
            info.packageName.startsWith(SISTER_PREFIX) ||
                info.metaData?.containsKey(SISTER_META_DATA) == true
    }
}
