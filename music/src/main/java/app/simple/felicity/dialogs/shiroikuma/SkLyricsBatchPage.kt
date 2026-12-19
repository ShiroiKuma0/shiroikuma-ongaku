package app.simple.felicity.dialogs.shiroikuma

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.format.DateUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import app.simple.felicity.R
import app.simple.felicity.decorations.typeface.TypeFaceTextView
import app.simple.felicity.preferences.ShiroikumaPreferences
import app.simple.felicity.shiroikuma.SkLyricsBatch
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Fork (白い熊 音楽): the page of the library's lyrics run — where it is started and stopped,
 * and where it shows how far it is: a ring with the share done, tiles with the counts, the
 * song that is being asked, the time left, and the latest results. The run itself belongs to
 * [SkLyricsBatch] and goes on when the page is closed.
 */
object SkLyricsBatchPage {

    fun show(context: Context) {
        val dp = { v: Int -> SkDialogChrome.dp(context, v) }
        val accent = SkDialogChrome.accentColor()
        val dim = SkDialogChrome.secondaryTextColor()
        val green = SkScreen.role(ShiroikumaPreferences.MENU_ICON_CONNECT)
        val blue = SkScreen.role(ShiroikumaPreferences.MENU_ICON_PERSON)
        val orange = SkScreen.role(ShiroikumaPreferences.MENU_ICON_SHARE)
        val red = SkScreen.role(ShiroikumaPreferences.MENU_ICON_DELETE)
        val rose = SkScreen.role(ShiroikumaPreferences.MENU_ICON_BLOCK)

        var dialogRef: android.app.Dialog? = null
        val column = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(12))
        }
        val root = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        root.addView(ScrollView(context).apply { addView(column) },
                     LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1F))

        // Title.
        column.addView(LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(SkScreen.icon(context, R.drawable.ic_arrow_back, accent, 26).apply {
                contentDescription = context.getString(R.string.close)
                setOnClickListener { dialogRef?.dismiss() }
                (layoutParams as LinearLayout.LayoutParams).marginEnd = dp(14)
            })
            addView(SkScreen.icon(context, R.drawable.ic_lyrics, accent, 26))
            addView(SkDialogChrome.text(context, context.getString(R.string.sk_lyrics_batch_title), 22F, TypeFaceTextView.BOLD, accent))
        })

        // The ring.
        val ring = Ring(context)
        column.addView(ring, LinearLayout.LayoutParams(dp(210), dp(210)).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            topMargin = dp(14)
            bottomMargin = dp(10)
        })

        // The tiles.
        val tiles = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        fun tile(icon: Int, color: Int, label: Int): TypeFaceTextView {
            val number = SkDialogChrome.text(context, "0", 20F, TypeFaceTextView.BOLD, color).apply { gravity = Gravity.CENTER }
            val box = SkScreen.card(context, color).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                setPadding(dp(4), dp(8), dp(4), dp(8))
                addView(SkScreen.icon(context, icon, color, 20).apply {
                    (layoutParams as LinearLayout.LayoutParams).marginEnd = 0
                })
                addView(number)
                addView(SkDialogChrome.text(context, context.getString(label), 10F, TypeFaceTextView.REGULAR, dim).apply {
                    gravity = Gravity.CENTER
                })
            }
            tiles.addView(box, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1F).apply {
                marginStart = dp(3)
                marginEnd = dp(3)
            })
            return number
        }
        val missing = tile(R.drawable.ic_song, blue, R.string.sk_lyrics_batch_missing)
        val found = tile(R.drawable.ic_check, green, R.string.sk_lyrics_batch_found)
        val notFound = tile(R.drawable.ic_cloud_off, orange, R.string.sk_lyrics_batch_not_found)
        val failed = tile(R.drawable.ic_cross, red, R.string.sk_lyrics_batch_failed)
        val toGo = tile(R.drawable.ic_hourglass, accent, R.string.sk_lyrics_batch_to_go)
        column.addView(tiles)

        // What is left out, and the way to ask for it again.
        val leftOut = SkDialogChrome.text(context, "", 12F, TypeFaceTextView.REGULAR, dim).apply {
            setPadding(dp(4), dp(10), dp(4), 0)
        }
        column.addView(leftOut)
        val askAgain = SkDialogChrome.pill(context, context.getString(R.string.sk_lyrics_batch_ask_again)) {
            SkLyricsBatch.start(context, askAgain = true)
        }
        column.addView(askAgain, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(6)
            marginStart = dp(2)
        })

        // The song in hand.
        val now = SkScreen.card(context, accent)
        val dot = View(context).apply {
            background = android.graphics.drawable.GradientDrawable().apply {
                shape = android.graphics.drawable.GradientDrawable.OVAL
                setColor(accent)
            }
        }
        val pulse = ObjectAnimator.ofFloat(dot, View.ALPHA, 1F, 0.15F).apply {
            duration = 700L
            repeatMode = ValueAnimator.REVERSE
            repeatCount = ValueAnimator.INFINITE
        }
        val phase = SkDialogChrome.text(context, "", 12F, TypeFaceTextView.BOLD, accent)
        now.addView(LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(dot, LinearLayout.LayoutParams(dp(10), dp(10)).apply { marginEnd = dp(8) })
            addView(phase)
        })
        val song = SkDialogChrome.text(context, "", 17F, TypeFaceTextView.BOLD).apply {
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
            setPadding(0, dp(4), 0, 0)
        }
        val artist = SkDialogChrome.text(context, "", 13F, TypeFaceTextView.REGULAR, dim).apply {
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        }
        now.addView(song)
        now.addView(artist)
        val (etaRow, eta) = SkScreen.line(context, R.drawable.ic_time, orange, context.getString(R.string.sk_lyrics_batch_time_left))
        now.addView(etaRow)
        column.addView(now, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = dp(12)
        })

        // The latest results.
        val latestTitle = SkDialogChrome.text(context, context.getString(R.string.sk_lyrics_batch_recent_hint), 13F, TypeFaceTextView.BOLD, accent).apply {
            setPadding(dp(2), dp(14), 0, dp(4))
        }
        val latest = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        column.addView(latestTitle)
        column.addView(latest)

        // The buttons.
        val dialog = SkScreen.dialog(context, root)
        dialogRef = dialog
        // The buttons stand together at the bottom right, as in a dialog. The last one is what
        // the run is told: "Start" in the accent, which becomes "Stop" in red once it runs.
        // "Hide" is beside it only while there is a run to leave behind; the way out of the page
        // otherwise is the arrow beside the title, or Back.
        fun withIcon(button: android.widget.Button, icon: Int, color: Int) = button.apply {
            setCompoundDrawablesRelativeWithIntrinsicBounds(icon, 0, 0, 0)
            compoundDrawablePadding = dp(6)
            compoundDrawableTintList = android.content.res.ColorStateList.valueOf(color)
            setPadding(dp(16), dp(8), dp(20), dp(8))
        }
        val start = withIcon(SkDialogChrome.pill(context, context.getString(R.string.sk_lyrics_batch_start), main = true) {
            SkLyricsBatch.start(context)
        }, R.drawable.ic_play, accent)
        val stop = withIcon(SkDialogChrome.pill(context, context.getString(R.string.sk_lyrics_batch_stop), main = true,
                                                color = SkDialogChrome.deleteColor()) {
            SkLyricsBatch.stop()
        }, R.drawable.ic_cross, SkDialogChrome.deleteColor())
        val hide = withIcon(SkDialogChrome.pill(context, context.getString(R.string.sk_lyrics_batch_hide)) {
            dialog.dismiss()
        }, R.drawable.ic_arrow_back, accent)
        root.addView(LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END or Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(6), dp(16), dp(12))
            addView(hide, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                marginEnd = dp(10)
            })
            addView(start)
            addView(stop)
        })

        lateinit var rerender: (SkLyricsBatch.State) -> Unit
        fun render(state: SkLyricsBatch.State) {
            val scanning = state.phase == SkLyricsBatch.Phase.SCANNING
            if (scanning) ring.set(if (state.library > 0) state.scanned / state.library.toFloat() else 0F, blue,
                                   "${state.scanned}", "/ ${state.library}")
            else ring.set(if (state.total > 0) state.done / state.total.toFloat() else 0F, accent,
                          if (state.total > 0) "${state.done * 100 / state.total}%" else "–", "${state.done} / ${state.total}")
            missing.text = state.total.toString()
            found.text = state.found.toString()
            notFound.text = state.notFound.toString()
            failed.text = state.failed.toString()
            toGo.text = (state.total - state.done).coerceAtLeast(0).toString()

            phase.text = context.getString(when (state.phase) {
                SkLyricsBatch.Phase.IDLE -> R.string.sk_lyrics_batch_idle
                SkLyricsBatch.Phase.SCANNING -> R.string.sk_lyrics_batch_scanning
                SkLyricsBatch.Phase.ASKING -> R.string.sk_lyrics_batch_asking
                SkLyricsBatch.Phase.SAVING -> R.string.sk_lyrics_batch_saving
                SkLyricsBatch.Phase.DONE -> R.string.sk_lyrics_batch_finished
            })
            song.text = state.title
            artist.text = state.artist
            song.visibility = if (state.title.isEmpty()) View.GONE else View.VISIBLE
            artist.visibility = if (state.artist.isEmpty()) View.GONE else View.VISIBLE
            if (state.running && state.done > 0 && state.total > state.done) {
                val each = state.askedMs / state.done.toFloat()
                val left = (each * (state.total - state.done) / 1000F).toLong()
                eta.text = context.getString(R.string.sk_lyrics_batch_eta, DateUtils.formatElapsedTime(left),
                                             String.format(Locale.ROOT, "%.1f s", each / 1000F))
                etaRow.visibility = View.VISIBLE
            } else {
                etaRow.visibility = View.GONE
            }
            if (state.running) {
                if (!pulse.isStarted) pulse.start()
            } else {
                pulse.cancel()
                dot.alpha = if (state.finished) 1F else 0.3F
            }

            val never = if (state.running || state.finished) state.marked else ShiroikumaPreferences.lyricsNever().size
            val lately = if (state.running) state.remembered else ShiroikumaPreferences.lyricsNotFoundRecently().size
            leftOut.text = context.getString(R.string.sk_lyrics_batch_left_out, never, lately)
            leftOut.visibility = if (never > 0 || lately > 0) View.VISIBLE else View.GONE
            askAgain.visibility = if (!state.running && lately > 0) View.VISIBLE else View.GONE

            latest.removeAllViews()
            latestTitle.visibility = if (state.recent.isEmpty()) View.GONE else View.VISIBLE
            val marks = ShiroikumaPreferences.lyricsNever()
            state.recent.forEach { item ->
                val isMarked = item.key in marks
                val (icon, color) = when {
                    isMarked -> R.drawable.ic_close to rose
                    item.outcome == SkLyricsBatch.Outcome.FOUND -> R.drawable.ic_check to green
                    item.outcome == SkLyricsBatch.Outcome.NOT_FOUND -> R.drawable.ic_cloud_off to orange
                    else -> R.drawable.ic_cross to red
                }
                latest.addView(LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(2), dp(3), 0, dp(3))
                    addView(SkScreen.icon(context, icon, color, 16))
                    addView(SkDialogChrome.text(context, item.title, 13F, TypeFaceTextView.REGULAR).apply {
                        maxLines = 1
                        ellipsize = android.text.TextUtils.TruncateAt.END
                    }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1F))
                    val note = when {
                        isMarked -> context.getString(R.string.sk_lyrics_never_short)
                        item.source != null && item.plain -> item.source + " · " + context.getString(R.string.sk_lyrics_plain)
                        else -> item.source
                    }
                    if (note != null) addView(SkDialogChrome.text(context, note, 11F, TypeFaceTextView.BOLD, color))
                    // A song nothing was found for can be marked here as having no lyrics, and unmarked.
                    if (item.outcome == SkLyricsBatch.Outcome.NOT_FOUND) setOnClickListener {
                        ShiroikumaPreferences.setLyricsNever(item.key, !isMarked)
                        rerender(SkLyricsBatch.state.value)
                    }
                })
            }
            start.visibility = if (state.running) View.GONE else View.VISIBLE
            stop.visibility = if (state.running) View.VISIBLE else View.GONE
            hide.visibility = stop.visibility
        }

        rerender = ::render
        val scope = MainScope()
        scope.launch { SkLyricsBatch.state.collect { render(it) } }
        dialog.setOnDismissListener {
            pulse.cancel()
            scope.cancel()
        }
        dialog.show()
    }

    /** The share done as a ring: a dim track, the arc in the run's colour, and two lines of text inside. */
    private class Ring(context: Context) : View(context) {

        private val density = resources.displayMetrics.density
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val rect = RectF()
        private var share = 0F
        private var shown = 0F
        private var color = 0
        private var big = ""
        private var small = ""
        private var animator: ValueAnimator? = null

        fun set(share: Float, color: Int, big: String, small: String) {
            this.color = color
            this.big = big
            this.small = small
            val target = share.coerceIn(0F, 1F)
            if (target != this.share) {
                this.share = target
                animator?.cancel()
                animator = ValueAnimator.ofFloat(shown, target).apply {
                    duration = 350L
                    addUpdateListener {
                        shown = it.animatedValue as Float
                        invalidate()
                    }
                    start()
                }
            }
            invalidate()
        }

        override fun onDetachedFromWindow() {
            animator?.cancel()
            super.onDetachedFromWindow()
        }

        override fun onDraw(canvas: Canvas) {
            val stroke = 10F * density
            val inset = stroke / 2F + 2F * density
            rect.set(inset, inset, width - inset, height - inset)
            paint.style = Paint.Style.STROKE
            paint.strokeCap = Paint.Cap.ROUND
            paint.strokeWidth = 1.25F * density
            paint.color = SkDialogChrome.secondaryTextColor()
            canvas.drawOval(rect, paint)
            paint.strokeWidth = stroke
            paint.color = color
            if (shown > 0F) canvas.drawArc(rect, -90F, 360F * shown, false, paint)

            paint.style = Paint.Style.FILL
            paint.textAlign = Paint.Align.CENTER
            paint.typeface = Typeface.DEFAULT_BOLD
            paint.textSize = 46F * density
            canvas.drawText(big, width / 2F, height / 2F + 8F * density, paint)
            paint.typeface = Typeface.DEFAULT
            paint.textSize = 15F * density
            paint.color = SkDialogChrome.textColor()
            canvas.drawText(small, width / 2F, height / 2F + 34F * density, paint)
        }
    }
}
