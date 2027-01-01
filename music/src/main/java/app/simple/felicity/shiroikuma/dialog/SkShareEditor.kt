package app.simple.felicity.shiroikuma.dialog

import app.simple.felicity.shiroikuma.SkSwitch
import app.simple.felicity.utils.SkFlash
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.LayerDrawable
import android.text.Editable
import android.text.InputType
import android.text.TextUtils
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.core.view.isVisible
import kotlin.concurrent.thread
import app.simple.felicity.R

/**
 * Fork (白い熊 音楽): the editor of a pill of the share dialog ("Edit…"), ported from 白い熊 書類管理 (skui/SkShareEditor.kt). The
 * form is the same in every sister app (black-yellow-theme skill, "The editor of a share pill"): everything open, nothing
 * behind a further tap.
 *
 * It opens by itself, on a target that is not saved yet, when the app that was asked for a destination says that it is a
 * protected one: Cancel then keeps nothing of it. Nothing is written before Save.
 */
class SkShareEditor(
    private val activity: ComponentActivity,
    private var pill: SkSharePill,
    /** A direct target that is not in the dialog yet. */
    private val isNew: Boolean,
    isProtected: Boolean,
    private val onSaved: () -> Unit
) {
    private val density = activity.resources.displayMetrics.density
    private fun ink(role: SkRole): Int = SkRoles.get(activity, role)
    private fun dp(value: Int) = Math.round(value * density)

    private val oldKey = pill.key

    private var icon: String?
    private var color: Int?
    private var colorsFrame: Boolean
    private var colorsText: Boolean

    // The icon of some app or a picture of one's own (SkSharePicture), in the place of [icon].
    private var picture: String?
    private var isAppIcon: Boolean

    private val note = plainText(activity)
    private val preview = FrameLayout(activity)
    private val sendTo = FrameLayout(activity)
    private val nameEdit = field(activity, R.string.sk_share_name, "")
    private val icons = SkFlowLayout(activity, dp(6))
    private val otherIcons = SkFlowLayout(activity, dp(8))
    private val colors = LinearLayout(activity)
    private val frameSwitch = SkSwitch(activity)
    private val textSwitch = SkSwitch(activity)
    private val frameRow = switchRow(frameSwitch, R.string.sk_share_color_frame)
    private val textRow = switchRow(textSwitch, R.string.sk_share_color_text)
    private val resetPill = pillButton(activity, R.string.sk_share_reset, false)
    private val dialog: AlertDialog

    init {
        val edit = if (isNew) null else SkShare.edits[pill.key]
        icon = edit?.icon
        color = edit?.color
        colorsFrame = edit?.colorsFrame ?: false
        colorsText = edit?.colorsText ?: false
        picture = edit?.picture
        isAppIcon = edit?.isAppIcon ?: false

        note.setText(R.string.sk_share_protected)
        note.textSize = 14f
        val noteColor = ink(SkRole.SHARE_CAUTION)
        note.setTextColor(noteColor)
        note.setPadding(dp(12), dp(8), dp(12), dp(8))
        note.background = box(noteColor, 1.25f)
        SkIcons.onLabel(note, SkIcons.Icon.LOCK, noteColor, false, 0)
        note.isVisible = isProtected

        nameEdit.apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            textSize = 17f
            setPadding(dp(12), dp(9), dp(12), dp(9))
            fun frame(isFocused: Boolean) {
                background = box(ink(SkRole.FIELD_LINE), if (isFocused) 2f else SkPills.REGULAR_DP)
            }
            frame(false)
            setOnFocusChangeListener { _, hasFocus -> frame(hasFocus) }
            setText(pill.shownName(edit))
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun afterTextChanged(s: Editable?) = refresh()
            })
        }
        frameSwitch.isChecked = colorsFrame
        textSwitch.isChecked = colorsText
        frameSwitch.setOnCheckedChangeListener { _, isOn ->
            colorsFrame = isOn
            refresh()
        }
        textSwitch.setOnCheckedChangeListener { _, isOn ->
            colorsText = isOn
            refresh()
        }

        colors.gravity = Gravity.CENTER_VERTICAL
        val form = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(4), dp(20), dp(8))
            // The first field is not to open the keyboard by itself.
            isFocusableInTouchMode = true
            addView(note, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
            addView(preview)
            if (pill.link != null) {
                addView(caption(R.string.sk_share_send_to))
                addView(sendTo)
            }
            addView(caption(R.string.sk_share_name))
            addView(nameEdit, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
            addView(caption(R.string.sk_share_icon))
            addView(icons, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
            addView(
                otherIcons,
                LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(8) }
            )
            addView(caption(R.string.sk_share_color))
            addView(
                HorizontalScrollView(activity).apply {
                    isHorizontalScrollBarEnabled = false
                    addView(colors)
                }.keepInside()
            )
            addView(frameRow)
            addView(textRow)
        }
        // What does not fit scrolls, the foot stays.
        val content = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            addView(
                ScrollView(activity).apply { addView(form) },
                LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f)
            )
            addView(buildFoot(), LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        }
        rebuildSendTo()
        rebuildIcons()
        rebuildColors()
        refresh()
        dialog = AlertDialog.Builder(activity)
            .setCustomTitle(dialogTitle(activity, R.string.sk_share_editor_title, SkIcons.Icon.EDIT, SkRole.ICON_MESSAGE))
            .setView(content)
            .create()
        @Suppress("DEPRECATION")
        dialog.window?.setSoftInputMode(
            WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN
        )
        dialog.show()
        dialog.dress()
    }

    // --- Parts ---

    private fun box(frame: Int, widthDp: Float): GradientDrawable =
        GradientDrawable().apply {
            cornerRadius = 14 * density
            setColor(Color.TRANSPARENT)
            setStroke(maxOf(1, Math.round(widthDp * density)), frame)
        }

    private fun caption(textRes: Int) = plainText(activity).apply {
        setText(textRes)
        textSize = 13f
        setTextColor(ink(SkRole.NOTE))
        setPadding(0, dp(12), 0, dp(4))
    }

    private fun switchRow(switch: SkSwitch, textRes: Int): View {
        return LinearLayout(activity).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(4), 0, dp(4))
            addView(switch)
            addView(
                plainText(activity).apply {
                    setText(textRes)
                    textSize = 16f
                    setTextColor(ink(SkRole.DIALOG_TEXT))
                    setPaddingRelative(dp(12), 0, 0, 0)
                }
            )
            setOnClickListener { if (switch.isEnabled) switch.toggle() }
        }
    }

    private fun buildFoot(): View {
        val cancelPill = pillButton(activity, R.string.cancel, false)
        val savePill = pillButton(activity, if (isNew) R.string.sk_share_editor_add else R.string.save, true)
        resetPill.setOnClickListener { reset() }
        cancelPill.setOnClickListener { dialog.dismiss() }
        savePill.setOnClickListener { save() }
        return Foot(activity, resetPill, cancelPill, savePill).apply {
            setPadding(dp(20), dp(8), dp(20), dp(16))
        }
    }

    private fun rebuildSendTo() {
        val link = pill.link ?: return
        sendTo.removeAllViews()
        sendTo.addView(
            LinearLayout(activity).apply {
                gravity = Gravity.CENTER_VERTICAL
                setPaddingRelative(dp(12), dp(7), dp(14), dp(7))
                background = SkPills.frame(activity, false, ink(SkRole.BUTTON_FRAME))
                addView(
                    ImageView(activity).apply {
                        setImageDrawable(
                            pill.appIcon() ?: SkSharePill.glyph(activity, R.drawable.sk_ic_share_send, null)
                        )
                    },
                    LinearLayout.LayoutParams(dp(22), dp(22)).apply { marginEnd = dp(8) }
                )
                addView(
                    plainText(activity).apply {
                        text = link.name
                        textSize = 15f
                        setSingleLine()
                        ellipsize = TextUtils.TruncateAt.END
                        setTextColor(ink(SkRole.BUTTON_TEXT))
                    },
                    LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)
                )
                addView(
                    picture(activity, SkIcons.Icon.CHEVRON, ink(SkRole.BUTTON_TEXT), 24f)
                )
                setOnClickListener { chooseDestination(link) }
            }
        )
    }

    private fun rebuildIcons() {
        icons.removeAllViews()
        for ((index, key) in (listOf(null) + SkSharePill.GLYPHS.map { it.first }).withIndex()) {
            val isChosen = picture == null && key == icon
            icons.addView(
                ImageView(activity).apply {
                    setImageDrawable(
                        if (key == null) {
                            pill.ownIcon(activity)
                        } else {
                            SkSharePill.glyph(activity, SkSharePill.glyphRes(key), color)
                        }
                    )
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    setPadding(dp(9), dp(9), dp(9), dp(9))
                    background = GradientDrawable().apply {
                        cornerRadius = 10 * density
                        setColor(Color.TRANSPARENT)
                        setStroke(
                            dp(if (isChosen) 3 else 1),
                            ink(if (isChosen) SkRole.ACCENT else SkRole.SHARE_TILE)
                        )
                    }
                    isSelected = isChosen
                    contentDescription = activity.getString(R.string.sk_share_icon_n, index + 1)
                    setOnClickListener {
                        icon = key
                        picture = null
                        rebuildIcons()
                        rebuildColors()
                        refresh()
                    }
                },
                ViewGroup.LayoutParams(dp(44), dp(44))
            )
        }
        otherIcons.removeAllViews()
        otherIcons.addView(
            otherIconPill(R.string.sk_share_app_icon, SkIcons.Icon.APP, isAppIcon) {
                SkAppPicker(activity) { takePicture(SkSharePicture.ofIcon(it), true) }
            }
        )
        otherIcons.addView(
            otherIconPill(R.string.sk_share_picture, SkIcons.Icon.IMAGE, !isAppIcon) {
                choosePicture()
            }
        )
    }

    // The one in use wears what was chosen.
    private fun otherIconPill(
        textRes: Int,
        icon: SkIcons.Icon,
        isItsKind: Boolean,
        onClick: () -> Unit
    ): View {
        val chosen = picture?.takeIf { isItsKind }?.let { SkSharePicture.decode(activity, it) }
        val textInk = ink(SkRole.BUTTON_TEXT)
        return LinearLayout(activity).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPaddingRelative(dp(12), dp(7), dp(14), dp(7))
            background = SkPills.frame(activity, chosen != null, ink(if (chosen != null) SkRole.ACCENT else SkRole.BUTTON_FRAME))
            addView(
                ImageView(activity).apply {
                    setImageDrawable(chosen ?: SkIcons.drawable(activity, icon, textInk, 22f))
                },
                LinearLayout.LayoutParams(dp(22), dp(22)).apply { marginEnd = dp(8) }
            )
            addView(
                plainText(activity).apply {
                    setText(textRes)
                    textSize = 15f
                    setTextColor(textInk)
                    if (chosen != null) typeface = letters(context, true)
                }
            )
            addView(
                picture(activity, SkIcons.Icon.CHEVRON, textInk, 24f)
            )
            isSelected = chosen != null
            setOnClickListener { onClick() }
        }
    }

    private fun takePicture(newPicture: String, isOfApp: Boolean) {
        picture = newPicture
        isAppIcon = isOfApp
        icon = null
        rebuildIcons()
        rebuildColors()
        refresh()
    }

    private fun choosePicture() {
        var launcher: ActivityResultLauncher<Intent>? = null
        launcher = activity.activityResultRegistry.register(
            "sk_share_picture", ActivityResultContracts.StartActivityForResult()
        ) { result ->
            launcher?.unregister()
            val address = SkFileChoice.picked(result.data)
            if (result.resultCode != Activity.RESULT_OK || address == null) {
                return@register
            }
            thread(name = "sk-share-picture") {
                val newPicture = SkSharePicture.ofFile(activity, address)
                activity.runOnUiThread {
                    if (!dialog.isShowing) {
                        return@runOnUiThread
                    }
                    if (newPicture != null) {
                        takePicture(newPicture, false)
                    } else {
                        toast(R.string.sk_share_picture_unreadable)
                    }
                }
            }
        }
        launcher.launch(
            SkFileChoice.file(
                activity, R.string.sk_files_for_share_icon, null,
                SkFoundKind.PICTURES.endings.toTypedArray(), "image/*"
            )
        )
    }

    private fun disc(color: Int): Drawable = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(color)
        setStroke(maxOf(1, dp(1)), ink(SkRole.SHARE_TILE))
    }

    // The chosen one has a ring around it with the ground between, so that yellow shows it too.
    private fun swatch(fill: Drawable, isChosen: Boolean): Drawable {
        if (!isChosen) {
            return fill
        }
        val ring = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.TRANSPARENT)
            setStroke(dp(3), ink(SkRole.ACCENT))
        }
        return LayerDrawable(arrayOf(ring, InsetDrawable(fill, dp(5))))
    }

    private fun rebuildColors() {
        colors.removeAllViews()
        val own = color
        // First: the colours the icon has by itself.
        val ownFill = if (icon == null) {
            GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(
                    ink(SkRole.ICON_BLOCK), ink(SkRole.ICON_SHARE), ink(SkRole.ICON_CONTACT), ink(SkRole.ICON_MESSAGE)
                )
            ).apply {
                shape = GradientDrawable.OVAL
                setStroke(maxOf(1, dp(1)), ink(SkRole.SHARE_TILE))
            }
        } else {
            disc(SkSharePill.glyphColor(activity))
        }
        colors.addView(
            LinearLayout(activity).apply {
                gravity = Gravity.CENTER_VERTICAL
                setPaddingRelative(dp(4), dp(4), dp(12), dp(4))
                background = SkPills.frame(activity, own == null, ink(if (own == null) SkRole.ACCENT else SkRole.BUTTON_FRAME))
                addView(
                    View(activity).apply { background = ownFill },
                    LinearLayout.LayoutParams(dp(34), dp(34)).apply { marginEnd = dp(6) }
                )
                addView(
                    plainText(activity).apply {
                        setText(R.string.sk_share_own_colors)
                        textSize = 14f
                        setTextColor(ink(SkRole.DIALOG_TEXT))
                        if (own == null) typeface = letters(context, true)
                    }
                )
                setOnClickListener { pickColor(null) }
            },
            LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { marginEnd = dp(8) }
        )
        for ((index, each) in SkSharePill.COLORS.withIndex()) {
            colors.addView(
                View(activity).apply {
                    background = swatch(disc(each), own == each)
                    isSelected = own == each
                    contentDescription = activity.getString(R.string.sk_share_colour_n, index + 1)
                    setOnClickListener { pickColor(each) }
                },
                LinearLayout.LayoutParams(dp(34), dp(34)).apply { marginEnd = dp(6) }
            )
        }
        // Last: any other colour. It shows the one in use when that is none of the swatches.
        val other = own?.takeIf { it !in SkSharePill.COLORS }
        colors.addView(
            plainText(activity).apply {
                text = "…"
                contentDescription = activity.getString(R.string.sk_share_colour_other)
                gravity = Gravity.CENTER
                textSize = 16f
                setTextColor(ink(SkRole.DIALOG_TEXT))
                background = swatch(disc(other ?: Color.TRANSPARENT), other != null)
                setOnClickListener {
                    SkColorPickerDialog(
                        activity, own ?: SkSharePill.glyphColor(activity),
                        activity.getString(R.string.sk_share_color),
                        { pillView(edit(it)) }
                    ) { picked -> pickColor(picked) }
                }
            },
            LinearLayout.LayoutParams(dp(34), dp(34))
        )
    }

    private fun pickColor(value: Int?) {
        color = value
        rebuildColors()
        rebuildIcons()
        refresh()
    }

    // --- State ---

    /** What differs from the pill as it is by itself; null for nothing. */
    private fun edit(color: Int? = this.color): SkShare.Edit? =
        SkShare.Edit(
            nameEdit.text.toString().trim().takeIf { it.isNotEmpty() && it != pill.name },
            icon, color, color != null && colorsFrame, color != null && colorsText,
            picture, isAppIcon
        ).takeIf { it.isChanged }

    private fun refresh() {
        val edit = edit()
        nameEdit.hint = pill.name
        resetPill.isVisible = edit != null
        for ((row, switch) in listOf(frameRow to frameSwitch, textRow to textSwitch)) {
            switch.isEnabled = color != null
            row.alpha = if (color != null) 1f else 0.38f
        }
        preview.removeAllViews()
        preview.addView(
            pillView(edit),
            FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { topMargin = dp(8) }
        )
    }

    /** The pill as it looks with [edit]. */
    private fun pillView(edit: SkShare.Edit?): View =
        LinearLayout(activity).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(7), dp(14), dp(7))
            background = SkPills.frame(activity, SkPills.MAIN_DP, pill.frameColor(activity, edit), SkSharePill.pillGround(activity))
            addView(
                ImageView(activity).apply { setImageDrawable(pill.icon(activity, edit)) },
                LinearLayout.LayoutParams(dp(28), dp(28)).apply { marginEnd = dp(10) }
            )
            addView(
                plainText(activity).apply {
                    text = pill.shownName(edit)
                    textSize = 16f
                    setSingleLine()
                    ellipsize = TextUtils.TruncateAt.END
                    typeface = letters(context, true)
                    setTextColor(pill.textColor(activity, edit))
                }
            )
        }

    private fun reset() {
        icon = null
        picture = null
        color = null
        frameSwitch.isChecked = false
        textSwitch.isChecked = false
        nameEdit.setText(pill.name)
        nameEdit.setSelection(nameEdit.length())
        rebuildIcons()
        rebuildColors()
        refresh()
    }

    private fun chooseDestination(link: SkShare.Link) =
        pickDestination(activity, SkShareDestination.Request(link.packageName, link.destination)) { picked ->
            val newLink = SkShare.Link.of(activity, link.packageName, picked)
            if (newLink.key != oldKey && SkShare.links.any { it.key == newLink.key }) {
                toast(R.string.sk_share_link_exists)
            } else {
                // A name of one's own stays, the name of the old destination does not.
                val hadOwnName = edit()?.name != null
                pill = SkSharePill(newLink.key, newLink.name, pill.appIcon, newLink)
                if (!hadOwnName) nameEdit.setText(newLink.name)
                note.isVisible = picked.isProtected
                rebuildSendTo()
                rebuildIcons()
                refresh()
            }
        }

    private fun toast(text: Int) = SkFlash.show(activity, text, true)

    private fun save() {
        val link = pill.link
        if (link == null) {
            SkShare.setEdit(pill.key, edit())
        } else if (!SkShare.saveLink(if (isNew) null else oldKey, link, edit())) {
            toast(R.string.sk_share_link_exists)
            return
        }
        dialog.dismiss()
        onSaved()
    }

    /** Reset at the left, the others at the right; Reset on a line of its own when too narrow. */
    @SuppressLint("ViewConstructor")
    private inner class Foot(
        context: Context,
        private val reset: View,
        private val cancel: View,
        private val save: View
    ) : ViewGroup(context) {
        private val gap = dp(8)
        private var isStacked = false

        init {
            addView(reset)
            addView(cancel)
            addView(save)
        }

        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            val width = MeasureSpec.getSize(widthMeasureSpec)
            val inner = width - paddingLeft - paddingRight
            val free = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
            val most = MeasureSpec.makeMeasureSpec(inner, MeasureSpec.AT_MOST)
            for (each in listOf(reset, cancel, save)) {
                each.measure(most, free)
            }
            val right = cancel.measuredWidth + gap + save.measuredWidth
            isStacked = reset.isVisible && reset.measuredWidth + gap + right > inner
            val line = maxOf(cancel.measuredHeight, save.measuredHeight)
            val above = if (isStacked) reset.measuredHeight + gap else 0
            setMeasuredDimension(width, paddingTop + above + line + paddingBottom)
        }

        override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
            val isRtl = layoutDirection == LAYOUT_DIRECTION_RTL
            fun place(view: View, x: Int, y: Int) {
                val left = if (isRtl) width - x - view.measuredWidth else x
                view.layout(left, y, left + view.measuredWidth, y + view.measuredHeight)
            }
            val y = paddingTop + if (isStacked) reset.measuredHeight + gap else 0
            if (reset.isVisible) {
                place(reset, paddingLeft, paddingTop)
            }
            val saveX = width - paddingRight - save.measuredWidth
            place(save, saveX, y)
            place(cancel, saveX - gap - cancel.measuredWidth, y)
        }
    }
}
