package app.simple.felicity.shiroikuma.dialog

import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import app.simple.felicity.dialogs.shiroikuma.SkDialogChrome

/**
 * The look of the app's dialogs for one that stands already: frame and ground, the pills of its foot, the app's font for its
 * title and its words. [destructive] makes the main pill red; [inset] is the room between the frame and the edge of the window.
 */
internal fun AlertDialog.dress(destructive: Boolean = false, inset: Int = 16): AlertDialog = apply {
    SkDialogChrome.style(this, destructive, inset)
    findViewById<TextView>(androidx.appcompat.R.id.alertTitle)?.let {
        it.typeface = letters(context, true)
        it.setTextColor(SkRoles.get(context, SkRole.DIALOG_TITLE))
        // a question is read whole
        it.isSingleLine = false
        it.maxLines = 3
    }
    findViewById<TextView>(android.R.id.message)?.let {
        it.typeface = letters(context, false)
        it.setTextColor(SkRoles.get(context, SkRole.DIALOG_TEXT))
    }
}

internal fun AlertDialog.Builder.showDressed(destructive: Boolean = false): AlertDialog = show().dress(destructive)
