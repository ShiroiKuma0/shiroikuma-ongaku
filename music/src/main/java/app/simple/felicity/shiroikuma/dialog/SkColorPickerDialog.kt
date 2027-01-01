package app.simple.felicity.shiroikuma.dialog

import android.content.res.ColorStateList
import android.content.Context
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import app.simple.felicity.R

private const val OPAQUE = 0xFF000000.toInt()

private val SWATCH_COLORS =
    intArrayOf(
        0xFF000000.toInt(), 0xFFFFFFFF.toInt(), 0xFFFFFF00.toInt(), 0xFFFFEB3B.toInt(),
        0xFFF44336.toInt(), 0xFFE91E63.toInt(), 0xFF9C27B0.toInt(), 0xFF673AB7.toInt(),
        0xFF3F51B5.toInt(), 0xFF2196F3.toInt(), 0xFF03A9F4.toInt(), 0xFF00BCD4.toInt(),
        0xFF009688.toInt(), 0xFF4CAF50.toInt(), 0xFF8BC34A.toInt(), 0xFFCDDC39.toInt(),
        0xFFFFC107.toInt(), 0xFFFF9800.toInt(), 0xFFFF5722.toInt(), 0xFF795548.toInt(),
        0xFF9E9E9E.toInt(), 0xFF607D8B.toInt()
    )

/**
 * Fork (白い熊 音楽): the colour picker of the whole app, ported from 白い熊 書類管理 (skui/SkColorPickerDialog.kt) - at the top what
 * is being coloured, as it will look (a swatch where there is nothing to show), then a grid of swatches, three sliders for red,
 * green and blue with their values, and a hex field. All of them follow each other. Colours are opaque here. The neutral button
 * goes back to the default.
 */
class SkColorPickerDialog(
    private val activity: Context,
    initialColor: Int,
    title: CharSequence,
    /** What is coloured, drawn in a colour; null shows the colour itself. */
    private val previewOf: ((color: Int) -> View)?,
    private val onResult: OnResult
) {
    /** Null: back to the default. */
    fun interface OnResult {
        fun onResult(color: Int?)
    }

    private val density = activity.resources.displayMetrics.density
    private fun ink(role: SkRole): Int = SkRoles.get(activity, role)
    private fun dp(value: Int) = (value * density).toInt()

    private var color = initialColor or OPAQUE

    // While one control is being followed, the others do not answer.
    private var isFollowing = false

    private val preview = FrameLayout(activity)
    private val hexEdit = field(activity, R.string.sk_color_hex_hint, "").apply {
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
    }
    private val channels = listOf(
        Channel(R.string.sk_color_red, 16), Channel(R.string.sk_color_green, 8),
        Channel(R.string.sk_color_blue, 0)
    )

    init {
        // As many in a line as the width takes: six of them do not fit into a narrow dialog.
        val grid = SkFlowLayout(activity, dp(12)).apply { setPadding(0, dp(6), 0, dp(6)) }
        SWATCH_COLORS.forEachIndexed { index, swatchColor ->
            grid.addView(
                View(activity).apply {
                    background = swatch(swatchColor)
                    contentDescription = activity.getString(R.string.sk_share_colour_n, index + 1)
                    setOnClickListener { follow(swatchColor) }
                },
                ViewGroup.LayoutParams(dp(40), dp(40))
            )
        }
        hexEdit.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(s: Editable?) {
                if (!isFollowing) {
                    // Half a code is no colour yet: the last whole one stays.
                    parseColor(s.toString())?.let { follow(it, isTyped = true) }
                }
            }
        })
        val controls = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), 0, dp(20), 0)
            // The hex field is not to open the keyboard by itself.
            isFocusableInTouchMode = true
            addView(grid, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
            channels.forEach { addView(it.row) }
            addView(hexEdit)
        }
        // The preview stays in sight when the controls scroll.
        val content = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            preview.setPadding(dp(20), dp(10), dp(20), dp(4))
            addView(preview, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
            addView(
                ScrollView(activity).apply { addView(controls) },
                LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f)
            )
        }
        follow(color)

        AlertDialog.Builder(activity)
            .setCustomTitle(dialogTitle(activity, title, SkIcons.Icon.PALETTE, SkRole.ICON_SHARE))
            .setView(content)
            .setPositiveButton(android.R.string.ok) { _, _ -> onResult.onResult(color) }
            .setNegativeButton(R.string.cancel, null)
            .setNeutralButton(R.string.sk_default) { _, _ -> onResult.onResult(null) }
            .showDressed()
    }

    private fun follow(newColor: Int, isTyped: Boolean = false) {
        color = newColor
        isFollowing = true
        // Not under the hand that is typing.
        if (!isTyped) {
            hexEdit.setText(String.format("#%06X", newColor and 0xFFFFFF))
            hexEdit.setSelection(hexEdit.length())
        }
        channels.forEach { it.show(newColor) }
        isFollowing = false
        preview.removeAllViews()
        preview.addView(
            previewOf?.invoke(newColor)
                ?: View(activity).apply {
                    background = swatch(newColor)
                    minimumWidth = dp(40)
                    minimumHeight = dp(40)
                },
            if (previewOf != null) {
                FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT)
            } else {
                FrameLayout.LayoutParams(dp(40), dp(40))
            }
        )
    }

    /** One slider, from 0 to 255: the eight bits of the colour above [shift]. */
    private inner class Channel(labelRes: Int, private val shift: Int) {
        private val value = plainText(activity).apply {
            textSize = 14f
            gravity = Gravity.END
            setTextColor(ink(SkRole.DIALOG_TEXT))
        }
        private val slider = SeekBar(activity).apply {
            max = 255
            progressTintList = ColorStateList.valueOf(ink(SkRole.ACCENT))
            thumbTintList = ColorStateList.valueOf(ink(SkRole.ACCENT))
            progressBackgroundTintList = ColorStateList.valueOf(ink(SkRole.SHARE_TRACK))
            contentDescription = activity.getString(labelRes)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(bar: SeekBar, progress: Int, fromUser: Boolean) {
                    if (!isFollowing) {
                        follow((color and (0xFF shl shift).inv()) or (progress shl shift))
                    }
                }

                override fun onStartTrackingTouch(bar: SeekBar) {}

                override fun onStopTrackingTouch(bar: SeekBar) {}
            })
        }
        val row = LinearLayout(activity).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(4), 0, dp(4))
            addView(
                plainText(activity).apply {
                    setText(labelRes)
                    textSize = 14f
                    maxLines = 1
                    setTextColor(ink(SkRole.DIALOG_TEXT))
                },
                LinearLayout.LayoutParams(dp(48), WRAP_CONTENT)
            )
            addView(slider, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
            addView(value, LinearLayout.LayoutParams(dp(32), WRAP_CONTENT))
        }

        fun show(color: Int) {
            val part = (color ushr shift) and 0xFF
            slider.progress = part
            value.text = part.toString()
        }
    }

    private fun swatch(color: Int): Drawable = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(color)
        setStroke(maxOf(1, dp(1)), ink(SkRole.SHARE_TILE))
    }

    private fun parseColor(text: String): Int? {
        val digits = text.trim().removePrefix("#")
        return if (digits.length == 6) digits.toIntOrNull(16)?.or(OPAQUE) else null
    }
}
