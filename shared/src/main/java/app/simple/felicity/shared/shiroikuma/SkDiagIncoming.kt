package app.simple.felicity.shared.shiroikuma

import android.content.BroadcastReceiver
import android.content.Intent
import android.os.Build

/**
 * What reaches the app from outside — the "Incoming" switch of the diagnostics.
 *
 * Paused behind the home screen the app does nothing of its own (measured 2026-12-28), yet a
 * few milliseconds of processor time still turn up now and then, some of them on binder
 * threads: somebody calls in. Every door the app has — its receivers, its automation provider,
 * its services, the media session and the volume observer — writes one line here with the
 * caller where Android tells it, so that the file names who it was.
 */
object SkDiagIncoming {

    private val group = SkDiag.Group.INCOMING

    /** A broadcast delivered to [where]. The sender is known from Android 14, and only if it shares it. */
    fun broadcast(where: String, receiver: BroadcastReceiver?, intent: Intent?) {
        SkDiagLog.log(group) { "broadcast $where action=${intent?.action} from=${sender(receiver)}" }
    }

    /** A call from [caller] (a package name, or null when unknown) into [where]. */
    fun call(where: String, what: String?, caller: String?) {
        SkDiagLog.log(group) { "call $where $what from=${caller ?: "?"}" }
    }

    /** A start or bind of the service [where]. */
    fun service(where: String, how: String, intent: Intent?) {
        SkDiagLog.log(group) { "service $where $how action=${intent?.action}" }
    }

    /** Anything else that woke the app from outside. */
    fun event(where: String, what: String) {
        SkDiagLog.log(group) { "event $where $what" }
    }

    private fun sender(receiver: BroadcastReceiver?): String {
        if (receiver == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return "?"
        return try {
            receiver.sentFromPackage ?: "?"
        } catch (_: Throwable) {
            "?"
        }
    }
}
