package app.simple.felicity.shiroikuma.dialog

import android.graphics.Rect
import android.widget.HorizontalScrollView

/**
 * Fork (白い熊 音楽): a line that scrolls sideways ends at its own edge. Rows whose chips glow or carry a badge do not clip
 * their children, so what is scrolled out would otherwise be drawn over the pill beside the line. The clip is set anew
 * whenever the line has another size.
 */
internal fun HorizontalScrollView.keepInside(): HorizontalScrollView = apply {
    addOnLayoutChangeListener { v, left, top, right, bottom, _, _, _, _ ->
        val own = Rect(0, 0, right - left, bottom - top)
        if (v.clipBounds != own) v.clipBounds = own
    }
}
