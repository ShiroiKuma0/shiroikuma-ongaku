package app.simple.felicity.shiroikuma.dialog

import android.content.Intent
import android.os.Bundle
import androidx.core.content.IntentCompat

/** Fork (白い熊 音楽): what the share dialog and everything opened from it stand on; it ends with the dialog. Opened by [SkShareDialog.open] only. */
class SkShareActivity : SkDialogActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val send = IntentCompat.getParcelableExtra(intent, SEND, Intent::class.java) ?: return finish()
        SkShareDialog.show(this, send)
    }

    companion object {
        internal const val SEND = "sk_send"
    }
}
