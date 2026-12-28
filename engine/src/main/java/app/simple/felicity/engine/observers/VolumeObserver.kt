package app.simple.felicity.engine.observers

import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner

class VolumeObserver(
        private val context: Context,
        private val ownerTag: String,
        private val onVolumeChanged: () -> Unit
) : ContentObserver(Handler(Looper.getMainLooper())), DefaultLifecycleObserver {

    private val TAG = "VolumeObserver"

    private var registered = false

    /**
     * Fork (白い熊 音楽): [onVolumeChanged] runs for a change of a volume only.
     *
     * The observer watches the whole of the system settings, because the volume keys differ by
     * output device and cannot be named beforehand. Upstream ran the callback for every one of
     * them — the brightness alone changes some seventy times a second while the screen fades
     * (seen in the Incoming diagnostics on 2026-12-28).
     */
    override fun onChange(selfChange: Boolean, uri: Uri?) {
        super.onChange(selfChange, uri)
        val key = uri?.lastPathSegment
        if (key != null && !key.startsWith("volume_")) return
        app.simple.felicity.shared.shiroikuma.SkDiagIncoming.event("VolumeObserver", "change of $uri")
        onVolumeChanged()
    }

    /**
     * Fork (白い熊 音楽): watches while [enabled], and not at all otherwise. Without a reason to
     * follow the volume the app is not woken for any change of a system setting.
     */
    fun setEnabled(enabled: Boolean) {
        if (enabled == registered) return
        registered = enabled
        if (enabled) {
            Log.d(TAG, "Registering volume observer for $ownerTag")
            context.contentResolver.registerContentObserver(Settings.System.CONTENT_URI, true, this)
        } else {
            Log.d(TAG, "Unregistering volume observer for $ownerTag")
            context.contentResolver.unregisterContentObserver(this)
        }
    }

    override fun onDestroy(owner: LifecycleOwner) {
        super.onDestroy(owner)
        setEnabled(false)
    }
}
