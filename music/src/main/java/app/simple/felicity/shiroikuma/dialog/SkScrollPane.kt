package app.simple.felicity.shiroikuma.dialog

import app.simple.felicity.preferences.AppearancePreferences
import android.annotation.SuppressLint
import android.content.Context
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.os.Build
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.core.graphics.ColorUtils
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Fork (白い熊 音楽): a list that runs down to the frame of its dialog, with no button bar under it - ported from 白い熊 書類管理
 * (skui/SkScrollPane.kt), measures included; keep the two alike. Over the list lie the fade (where more of the list follows),
 * the scroll grip in the gap between the pills and the frame, the corner button (Cancel), and the bare count beside it.
 *
 * [list] has a [GridLayoutManager] and rows of one height. [countText] gives the count for the
 * last visible position; it is shown only while there is something to scroll.
 */
@SuppressLint("ViewConstructor")
class SkScrollPane(
    context: Context,
    private val list: RecyclerView,
    private val corner: View,
    private val countText: (lastVisible: Int) -> String
) : FrameLayout(context) {
    private val density = resources.displayMetrics.density
    private val overlay = Overlay(context)

    /** Told when the screen is folded, unfolded or turned while the dialog stands. */
    var onScreenChanged: (() -> Unit)? = null
    private val clip = Path()

    private fun px(value: Float): Float = value * density
    private fun dp(value: Float): Int = Math.round(value * density)

    init {
        // The frame of the dialog is drawn behind its content.
        val frame = dp(FRAME_DP)
        setPadding(frame, 0, frame, frame)
        list.setPadding(dp(13f) - frame, dp(4f), dp(13f) - frame, dp(LIST_END_DP))
        list.clipToPadding = false
        val match = ViewGroup.LayoutParams.MATCH_PARENT
        val wrap = ViewGroup.LayoutParams.WRAP_CONTENT
        addView(list, LayoutParams(match, wrap))
        addView(overlay, LayoutParams(match, match))
        addView(
            corner, LayoutParams(wrap, dp(CORNER_HEIGHT_DP), Gravity.BOTTOM or Gravity.RIGHT).apply {
                rightMargin = dp(16f) - frame
                bottomMargin = dp(8f) - frame
            }
        )
        list.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                overlay.invalidate()
            }
        })
        list.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> overlay.invalidate() }
    }

    override fun onConfigurationChanged(newConfig: Configuration?) {
        super.onConfigurationChanged(newConfig)
        post { onScreenChanged?.invoke() }
    }

    // As tall as the list; what lies over it takes its size from it.
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        var height = MeasureSpec.getSize(heightMeasureSpec)
        if (MeasureSpec.getMode(heightMeasureSpec) != MeasureSpec.EXACTLY) {
            measureChildWithMargins(list, widthMeasureSpec, 0, heightMeasureSpec, 0)
            height = list.measuredHeight + paddingTop + paddingBottom
        }
        super.onMeasure(
            widthMeasureSpec, MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY)
        )
    }

    // The round bottom corners of the dialog's frame stay free of the list and its fade.
    override fun dispatchDraw(canvas: Canvas) {
        val radius = max(0f, AppearancePreferences.getCornerRadius() - px(FRAME_DP))
        clip.reset()
        clip.addRoundRect(
            paddingLeft.toFloat(), 0f, (width - paddingRight).toFloat(),
            (height - paddingBottom).toFloat(),
            floatArrayOf(0f, 0f, 0f, 0f, radius, radius, radius, radius), Path.Direction.CW
        )
        canvas.save()
        canvas.clipPath(clip)
        super.dispatchDraw(canvas)
        canvas.restore()
    }

    // Pixels of the list above what is shown of it, and below.
    private fun hiddenPixels(): Pair<Float, Float> {
        val manager = list.layoutManager as GridLayoutManager
        val position = manager.findFirstVisibleItemPosition()
        val first = manager.findViewByPosition(position) ?: return 0f to 0f
        val margins = first.layoutParams as ViewGroup.MarginLayoutParams
        val line = first.height + margins.topMargin + margins.bottomMargin
        val columns = manager.spanCount
        val gone = position / columns * line -
            (first.top - margins.topMargin - list.paddingTop)
        val lines = ((list.adapter?.itemCount ?: 0) + columns - 1) / columns
        val all = lines * line + list.paddingTop + list.paddingBottom
        return Pair(
            if (list.canScrollVertically(-1)) max(0, gone).toFloat() else 0f,
            if (list.canScrollVertically(1)) max(0, all - list.height - gone).toFloat() else 0f
        )
    }

    private inner class Overlay(context: Context) : View(context) {
        private val ground = SkRoles.get(context, SkRole.DIALOG_GROUND)
        private val halo = SkRoles.get(context, SkRole.SHARE_COUNT_GROUND)
        private val fadePaint = Paint()
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = SkRoles.get(context, SkRole.SHARE_COUNT)
            textSize = TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_SP, COUNT_SP, resources.displayMetrics
            )
            typeface = letters(context, true)
            textAlign = Paint.Align.RIGHT
        }
        private val box = RectF()

        private var hasGrip = false
        private var trackHeight = 0f
        private var gripHeight = 0f
        private var gripTop = 0f

        private var isDown = false
        private var isHeld = false
        private var downY = 0f
        private var heldAt = 0f
        private var heldPart = 0f

        private fun measureGrip(above: Float, below: Float) {
            trackHeight = height - px(4f)
            gripHeight = min(px(GRIP_DP), trackHeight / 3)
            val room = above + below
            hasGrip = isHeld || room > 0
            val part = if (isHeld) heldPart else if (room > 0) above / room else 0f
            gripTop = part * (trackHeight - gripHeight)
        }

        override fun onDraw(canvas: Canvas) {
            val (above, below) = hiddenPixels()
            val top = px(FADE_TOP_DP)
            val bottom = px(FADE_BOTTOM_DP)
            if (above > 0) {
                drawFade(canvas, 0f, top, min(1f, above / top), 0f)
            }
            if (below > 0) {
                drawFade(canvas, height - bottom, height.toFloat(), 0f, min(1f, below / bottom))
            }
            measureGrip(above, below)
            if (hasGrip) {
                drawBar(canvas)
                drawCount(canvas)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                systemGestureExclusionRects = if (hasGrip) {
                    listOf(
                        Rect(
                            width - dp(TOUCH_DP), (gripTop - px(TOUCH_MORE_DP)).toInt(), width,
                            (gripTop + gripHeight + px(TOUCH_MORE_DP)).toInt()
                        )
                    )
                } else {
                    emptyList()
                }
            }
        }

        private fun groundAt(alpha: Float, of: Int = ground) =
            ColorUtils.setAlphaComponent(of, Math.round(alpha.coerceIn(0f, 1f) * 255))

        private fun drawFade(canvas: Canvas, from: Float, to: Float, first: Float, last: Float) {
            fadePaint.shader = LinearGradient(
                0f, from, 0f, to, groundAt(first), groundAt(last), Shader.TileMode.CLAMP
            )
            canvas.drawRect(0f, from, width.toFloat(), to, fadePaint)
        }

        private fun drawBar(canvas: Canvas) {
            val right = width - px(3f)
            val middle = right - px(GRIP_WIDTH_DP) / 2
            val wide = px(if (isHeld) GRIP_WIDTH_HELD_DP else GRIP_WIDTH_DP)
            val rim = px(1f)
            paint.color = SkRoles.get(context, SkRole.SHARE_TRACK)
            canvas.drawRect(
                middle - px(LINE_DP) / 2, 0f, middle + px(LINE_DP) / 2, trackHeight, paint
            )
            paint.color = ground
            box.set(right - wide - rim, gripTop - rim, right + rim, gripTop + gripHeight + rim)
            canvas.drawRoundRect(box, wide / 2 + rim, wide / 2 + rim, paint)
            paint.color = SkRoles.get(context, SkRole.SHARE_GRIP)
            box.set(right - wide, gripTop, right, gripTop + gripHeight)
            canvas.drawRoundRect(box, wide / 2, wide / 2, paint)
        }

        private fun drawCount(canvas: Canvas) {
            val last = (list.layoutManager as GridLayoutManager).findLastVisibleItemPosition()
            if (last < 0) {
                return
            }
            val text = countText(last)
            val right = corner.left - left - px(12f)
            val middle = (corner.top - top).toFloat()
            drawHalo(canvas, right - textPaint.measureText(text), right, middle)
            canvas.drawText(
                text, right, middle - (textPaint.ascent() + textPaint.descent()) / 2, textPaint
            )
        }

        // The ground behind the digits, whole beneath them and gone 14 dp further out. Laid down
        // in layers from the outside in, because a blur is not drawn by every Android version.
        private fun drawHalo(canvas: Canvas, left: Float, right: Float, middle: Float) {
            val half = px(10f)
            var covered = 0f
            for (i in 1..HALO_STEPS) {
                val t = i / HALO_STEPS.toFloat()
                val cover = t * t * (3 - 2 * t) * 0.97f
                val out = px(3f) + px(11f) * (1 - t)
                paint.color = groundAt((cover - covered) / (1 - covered), halo)
                covered = cover
                box.set(left - out, middle - half - out, right + out, middle + half + out)
                canvas.drawRoundRect(box, half + out, half + out, paint)
            }
        }

        @SuppressLint("ClickableViewAccessibility")
        override fun onTouchEvent(event: MotionEvent): Boolean {
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    val (above, below) = hiddenPixels()
                    measureGrip(above, below)
                    val more = px(TOUCH_MORE_DP)
                    if (!hasGrip || event.x < width - px(TOUCH_DP) ||
                        event.y < gripTop - more || event.y > gripTop + gripHeight + more) {
                        return false
                    }
                    isDown = true
                    downY = event.y
                    parent?.requestDisallowInterceptTouchEvent(true)
                    performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                }
                MotionEvent.ACTION_MOVE -> {
                    if (!isDown) {
                        return false
                    }
                    if (!isHeld) {
                        if (abs(event.y - downY) < px(4f)) {
                            return true
                        }
                        val (above, below) = hiddenPixels()
                        measureGrip(above, below)
                        // From here on, so that the grip does not jump.
                        heldAt = event.y - gripTop
                        isHeld = true
                    }
                    heldPart = ((event.y - heldAt) / max(1f, trackHeight - gripHeight))
                        .coerceIn(0f, 1f)
                    scrollToPart(heldPart)
                    invalidate()
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    isDown = false
                    isHeld = false
                    invalidate()
                }
            }
            return true
        }

        private fun scrollToPart(part: Float) {
            val (above, below) = hiddenPixels()
            list.stopScroll()
            list.scrollBy(0, Math.round(part * (above + below) - above))
        }
    }

    private companion object {
        // The frame of the dialog's panel: SkDialogChrome.style().
        const val FRAME_DP = 2f
        // Below the last line there is room for the corner button.
        const val LIST_END_DP = 46f
        const val CORNER_HEIGHT_DP = 36f
        const val FADE_TOP_DP = 48f
        const val FADE_BOTTOM_DP = 80f
        const val GRIP_DP = 72f
        const val GRIP_WIDTH_DP = 6f
        const val GRIP_WIDTH_HELD_DP = 8f
        const val LINE_DP = 1.25f
        const val TOUCH_DP = 20f
        const val TOUCH_MORE_DP = 10f
        const val COUNT_SP = 17f
        const val HALO_STEPS = 12
    }
}
