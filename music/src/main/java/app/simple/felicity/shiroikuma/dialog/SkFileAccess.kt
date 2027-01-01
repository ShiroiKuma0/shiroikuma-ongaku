package app.simple.felicity.shiroikuma.dialog

import app.simple.felicity.activities.MainActivity
import app.simple.felicity.ui.launcher.Setup
import android.app.Activity
import android.app.Application
import android.content.Intent
import android.os.Bundle
import android.view.ViewTreeObserver
import androidx.appcompat.app.AlertDialog
import app.simple.felicity.R

/**
 * Fork (白い熊 音楽): the access to all files is asked for at every start by hand, over the main screen, as long as it is not
 * given (section "All files access is requested at the start" of the black-yellow-theme skill). "Not now" holds until the
 * next start; until then Android's picker stands in for the file dialog. There is no "do not ask again".
 *
 * It waits for whatever comes first - the first-run page, a permission request, another dialog -: it is asked only while the
 * window of the main screen itself has the focus. What was opened by another app, a notification or a link never leads to it.
 */
object SkFileAccess : Application.ActivityLifecycleCallbacks {
    /** How long the main screen must stand undisturbed: what it opens by itself comes first. */
    private const val CALM_MS = 600L

    /** Refused since the last start. */
    @JvmStatic
    var declined = false

    private var due = false
    private var isFresh = true
    private var dialog: AlertDialog? = null
    private var watched: Activity? = null
    private var focus: ViewTreeObserver.OnWindowFocusChangeListener? = null
    private val look = Runnable { ask() }

    /** Called once from the application. */
    @JvmStatic
    fun install(app: Application) {
        app.registerActivityLifecycleCallbacks(this)
    }

    override fun onActivityCreated(a: Activity, state: Bundle?) {
        if (a !is MainActivity) return
        // opened from the recent apps after its process has ended, it counts as a start too
        val starts = state == null || isFresh
        isFresh = false
        val intent = a.intent ?: return
        if (starts && intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_LAUNCHER)) {
            due = true
            declined = false
        }
    }

    override fun onActivityResumed(a: Activity) {
        if (!due || a !is MainActivity) return
        val view = a.window.decorView
        watched = a
        focus = ViewTreeObserver.OnWindowFocusChangeListener { has ->
            view.removeCallbacks(look)
            if (has) view.postDelayed(look, CALM_MS)
        }.also { view.viewTreeObserver.addOnWindowFocusChangeListener(it) }
        view.postDelayed(look, CALM_MS)
    }

    override fun onActivityPaused(a: Activity) {
        if (watched !== a) return
        val view = a.window.decorView
        view.removeCallbacks(look)
        focus?.let { view.viewTreeObserver.removeOnWindowFocusChangeListener(it) }
        focus = null
        watched = null
    }

    override fun onActivityDestroyed(a: Activity) {
        // made anew, the main screen asks again: nothing was answered yet
        if (dialog?.ownerActivity === a) {
            dialog?.setOnCancelListener(null)
            dialog?.dismiss()
            dialog = null
        }
    }

    private fun ask() {
        val a = watched ?: return
        if (!due || dialog != null || a.isFinishing || !a.hasWindowFocus()) return
        if (!SkFiles.askable || SkFiles.allowed) {
            due = false
            return
        }
        // the first-run page comes first: looked at again until it has made room
        if ((a as MainActivity).supportFragmentManager.findFragmentById(R.id.fragment_container).let { it == null || it is Setup }) {
            a.window.decorView.postDelayed(look, CALM_MS)
            return
        }
        fun answered(no: Boolean) {
            due = false
            declined = no
            dialog = null
        }
        dialog = AlertDialog.Builder(a)
            .setTitle(R.string.sk_files_access)
            .setMessage(R.string.sk_files_access_start)
            .setPositiveButton(R.string.sk_files_access_yes) { _, _ -> answered(!SkFiles.openSettings(a)) }
            .setNegativeButton(R.string.sk_files_access_later) { _, _ -> answered(true) }
            .setOnCancelListener { answered(true) }
            .create()
            .apply {
                setOwnerActivity(a)
                show()
                dress()
            }
    }

    override fun onActivityStarted(a: Activity) = Unit
    override fun onActivityStopped(a: Activity) = Unit
    override fun onActivitySaveInstanceState(a: Activity, out: Bundle) = Unit
}
