package app.simple.felicity.shiroikuma.dialog

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import app.simple.felicity.manager.SharedPreferences
import app.simple.felicity.preferences.ShiroikumaPreferences

/**
 * Fork (白い熊 音楽): what the file dialog and the share dialog stand on, an activity of their own, transparent over the screen
 * that opened them. It handles folding, unfolding and turning itself (`configChanges` in the manifest), so that a dialog
 * stays open with everything entered in it, while the screen behind is laid out anew. The app's language and its text size hold here too.
 */
abstract class SkDialogActivity : AppCompatActivity() {
    override fun attachBaseContext(newBase: Context) {
        SharedPreferences.init(newBase)
        super.attachBaseContext(newBase)
        // only what differs: everything else has to follow the screen
        applyOverrideConfiguration(Configuration().apply {
            setLocales((newBase.applicationContext ?: newBase).resources.configuration.locales)
            fontScale = newBase.resources.configuration.fontScale * ShiroikumaPreferences.getTextScale()
        })
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        WindowCompat.setDecorFitsSystemWindows(window, false)
    }

    override fun finish() {
        super.finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(0, 0)
    }
}
