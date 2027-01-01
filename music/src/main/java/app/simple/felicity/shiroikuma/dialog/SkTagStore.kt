package app.simple.felicity.shiroikuma.dialog

import android.content.SharedPreferences
import java.io.File

/**
 * Fork (白い熊 音楽): the tag list, an Org file that all of 白い熊's apps share ([SkTagList] reads it); its path is a setting
 * of the UI page. This app only reads it. Without it the search works, but other words do not find a tag.
 */
object SkTagStore {
    /** Stored, and part of the UI export: never rename. */
    const val KEY = "sk_tag_list_path"

    private var kept: List<SkTag> = emptyList()
    private var keptOf = ""

    private val prefs: SharedPreferences
        get() = app.simple.felicity.manager.SharedPreferences.getSharedPreferences()

    @JvmStatic
    fun path(): String = prefs.getString(KEY, "").orEmpty()

    @JvmStatic
    fun store(path: String) = prefs.edit().putString(KEY, path).apply()

    /** The tags of the list, read again when the file has changed; empty without one. Not for the main thread. */
    @Synchronized
    fun tags(): List<SkTag> {
        val path = path()
        if (path.isEmpty()) return emptyList()
        val file = File(path)
        val state = "$path|${file.length()}|${file.lastModified()}"
        if (state != keptOf) {
            kept = runCatching { SkTagList.parse(file.readText()) }.getOrDefault(emptyList())
            keptOf = state
        }
        return kept
    }
}
