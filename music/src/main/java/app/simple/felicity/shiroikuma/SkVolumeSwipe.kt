package app.simple.felicity.shiroikuma

import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.media.AudioManager
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.widget.FrameLayout
import app.simple.felicity.R
import app.simple.felicity.engine.usb.UsbDacDriver
import app.simple.felicity.preferences.ShiroikumaPreferences
import java.lang.ref.WeakReference
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * Fork (白い熊 音楽): the volume swipe of the player. A finger that goes down in the right fifth
 * of the screen and moves up or down changes the volume, and the value is shown as a large
 * “Volume: 85%” in the middle of the screen, clear of the finger, while the finger is down.
 *
 * One scale runs from 0 to the boost ceiling. The system's media volume has only a few steps,
 * so the engine's own gain ([ShiroikumaPreferences.VOLUME_BOOST]) carries the rest: below 100 %
 * the system volume is set to the step at or above the value and the gain takes it down to the
 * exact per cent; above 100 % the system volume stays at its highest step and the gain is the
 * boost (up to [ShiroikumaPreferences.getVolumeBoostMax]).
 *
 * The swipe is the faster the faster the finger moves: slowly it changes 1 % at a time, and a
 * short quick stroke runs through the whole scale.
 *
 * The gesture is taken in the activity's `dispatchTouchEvent`, so a tap in the strip still
 * reaches the button under it: only a vertical move past the touch slop is claimed, and the
 * views below are then sent a cancel.
 */
object SkVolumeSwipe {

    /** The part of the screen's width, from the right edge, in which the swipe starts. */
    private const val STRIP = 0.20F

    /** Per cent for one dp of travel: the slowest finger, and the fastest. */
    private const val SLOW_RATE = 0.10F
    private const val FAST_RATE = 2.5F

    /** The finger's speed, in dp for one millisecond, at which the two rates are reached. */
    private const val SLOW_SPEED = 0.08F
    private const val FAST_SPEED = 0.8F

    private const val HIDE_AFTER_MS = 700L

    private var host: WeakReference<Any>? = null
    private var isHostActive: () -> Boolean = { false }

    private var downX = 0F
    private var downY = 0F
    private var lastY = 0F
    private var lastTime = 0L
    private var speed = 0F
    private var armed = false
    private var swiping = false
    private var level = 0F
    private var bar: LevelBar? = null

    /** The player registers itself while it is the page in front; [active] is asked per touch. */
    fun attach(owner: Any, active: () -> Boolean) {
        host = WeakReference(owner)
        isHostActive = active
    }

    fun detach(owner: Any) {
        if (host?.get() === owner) {
            host = null
            isHostActive = { false }
        }
    }

    /** The whole volume as one number: the system's step times the engine's own gain. */
    fun currentLevel(context: Context): Float {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        return audio.getStreamVolume(AudioManager.STREAM_MUSIC) / max.toFloat() *
                ShiroikumaPreferences.getVolumeBoost()
    }

    fun setLevel(context: Context, value: Float) {
        val ceiling = ShiroikumaPreferences.getVolumeBoostMax() / 100F
        val target = value.coerceIn(0F, ceiling)
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        // The step at or above the value; the gain below takes it down to the exact per cent.
        val index = if (target <= 0.004F) 0 else ceil(target.coerceAtMost(1F) * max - 0.001F).toInt().coerceIn(1, max)
        if (audio.getStreamVolume(AudioManager.STREAM_MUSIC) != index) {
            try {
                audio.setStreamVolume(AudioManager.STREAM_MUSIC, index, 0)
                UsbDacDriver.getInstance(context.applicationContext).syncSystemVolumeToDac()
            } catch (_: Exception) {
                // Do-not-disturb can refuse a change of the stream; the number then shows the old level.
            }
        }
        val gain = if (index == 0) 1F else target / (index / max.toFloat())
        if (abs(ShiroikumaPreferences.getVolumeBoost() - gain) >= 0.002F) {
            ShiroikumaPreferences.setVolumeBoost(gain)
        }
    }

    /**
     * A volume key was pressed while the engine's own gain is not 1. With the boost on, the key
     * first takes the boost away and is used up, so that the system's own steps never run under
     * a boosted signal. With a fine step in force, the gain goes back to 1 and the key then does
     * its usual step. True when the key was used up.
     */
    fun onVolumeKey(down: Boolean): Boolean {
        val gain = ShiroikumaPreferences.getVolumeBoost()
        if (gain == 1F) return false
        ShiroikumaPreferences.setVolumeBoost(1F)
        return gain > 1F && down
    }

    /** Called from the activity's `dispatchTouchEvent`; true when the event was used up. */
    fun onDispatch(activity: Activity, event: MotionEvent, sendCancel: (MotionEvent) -> Unit): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                swiping = false
                val width = activity.window.decorView.width
                armed = width > 0 && event.x >= width * (1F - STRIP) &&
                        ShiroikumaPreferences.isVolumeSwipeEnabled() && host?.get() != null && isHostActive()
                downX = event.x
                downY = event.y
                lastY = event.y
                return false
            }
            MotionEvent.ACTION_MOVE -> {
                if (!armed) return false
                if (!swiping) {
                    val dx = abs(event.x - downX)
                    val dy = abs(event.y - downY)
                    val slop = ViewConfiguration.get(activity).scaledTouchSlop
                    if (dx > slop && dx > dy) {
                        armed = false
                        return false
                    }
                    if (dy <= slop || dy <= dx) return false
                    swiping = true
                    lastY = event.y
                    lastTime = event.eventTime
                    speed = 0F
                    level = currentLevel(activity)
                    val cancel = MotionEvent.obtain(event)
                    cancel.action = MotionEvent.ACTION_CANCEL
                    sendCancel(cancel)
                    cancel.recycle()
                    showBar(activity)
                }
                val density = activity.resources.displayMetrics.density
                val moved = (lastY - event.y) / density
                val elapsed = (event.eventTime - lastTime).coerceAtLeast(1L)
                // The speed is smoothed, so that one jittery sample does not jump the volume.
                speed = speed * 0.6F + abs(moved) / elapsed * 0.4F
                val t = ((speed - SLOW_SPEED) / (FAST_SPEED - SLOW_SPEED)).coerceIn(0F, 1F)
                val rate = SLOW_RATE + (FAST_RATE - SLOW_RATE) * t * t
                level = (level + moved * rate / 100F)
                    .coerceIn(0F, ShiroikumaPreferences.getVolumeBoostMax() / 100F)
                lastY = event.y
                lastTime = event.eventTime
                setLevel(activity, level)
                bar?.show(level)
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val was = swiping
                armed = false
                swiping = false
                if (was) bar?.hideLater()
                return was
            }
        }
        return swiping
    }

    private fun showBar(activity: Activity) {
        val content = activity.findViewById<ViewGroup>(android.R.id.content) ?: return
        val existing = bar
        if (existing != null && existing.parent === content) return
        (existing?.parent as? ViewGroup)?.removeView(existing)
        val density = activity.resources.displayMetrics.density
        val view = LevelBar(activity)
        val params = FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, (96 * density).toInt(), Gravity.CENTER)
        content.addView(view, params)
        bar = view
    }

    /**
     * The value while the finger is down: a large number in an outlined pill — never filled —
     * in the middle of the screen. Above 100 % the number and the frame take the boost's colour.
     */
    private class LevelBar(context: Context) : View(context) {

        private val density = resources.displayMetrics.density
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val rect = RectF()
        private var level = 0F
        private val hide = Runnable {
            animate().alpha(0F).setDuration(200L).withEndAction { visibility = GONE }.start()
        }

        init {
            alpha = 0F
            isClickable = false
            paint.typeface = Typeface.DEFAULT_BOLD
            paint.textSize = 44F * density
        }

        private fun label(percent: Int): String = context.getString(R.string.sk_volume_value, percent)

        /** As wide as the longest value the swipe can show, so that the pill does not change its width. */
        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            val widest = paint.measureText(label(ShiroikumaPreferences.MAX_VOLUME_BOOST_MAX))
            setMeasuredDimension((widest + 72F * density).toInt(), MeasureSpec.getSize(heightMeasureSpec))
        }

        fun show(value: Float) {
            level = value
            removeCallbacks(hide)
            animate().cancel()
            visibility = VISIBLE
            alpha = 1F
            invalidate()
        }

        fun hideLater() {
            removeCallbacks(hide)
            postDelayed(hide, HIDE_AFTER_MS)
        }

        override fun onDetachedFromWindow() {
            removeCallbacks(hide)
            super.onDetachedFromWindow()
        }

        override fun onDraw(canvas: Canvas) {
            val ground = ShiroikumaPreferences.getEffectiveColor(ShiroikumaPreferences.BACKGROUND)
            val normal = ShiroikumaPreferences.getEffectiveColor(ShiroikumaPreferences.VOLUME_LEVEL)
            val boosted = ShiroikumaPreferences.getEffectiveColor(ShiroikumaPreferences.VOLUME_BOOSTED)
            val ink = if (level > 1.004F) boosted else normal

            val stroke = 3F * density
            val w = width.toFloat()
            val h = height.toFloat()
            val radius = h / 2F

            // The ground, so that the number reads on any cover art.
            rect.set(stroke / 2F, stroke / 2F, w - stroke / 2F, h - stroke / 2F)
            paint.style = Paint.Style.FILL
            paint.color = ground
            canvas.drawRoundRect(rect, radius, radius, paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = stroke
            paint.color = ink
            canvas.drawRoundRect(rect, radius, radius, paint)

            paint.style = Paint.Style.FILL
            paint.color = ink
            paint.typeface = Typeface.DEFAULT_BOLD
            paint.textAlign = Paint.Align.CENTER
            paint.textSize = 44F * density
            val baseline = h / 2F - (paint.descent() + paint.ascent()) / 2F
            canvas.drawText(label((level * 100F).roundToInt()), w / 2F, baseline, paint)
        }
    }
}
