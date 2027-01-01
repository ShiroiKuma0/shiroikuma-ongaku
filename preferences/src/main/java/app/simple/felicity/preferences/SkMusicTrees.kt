package app.simple.felicity.preferences

import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import java.io.File

/**
 * Fork (白い熊 音楽): the music directories the library is read from, whichever way each was chosen.
 *
 * A directory chosen in Android's picker is a tree of Android's own storage provider, which the app may read because the
 * system keeps a grant for it. A directory chosen in the app's own file dialog is a tree of the app's own provider
 * (`SkMusicProvider`), which needs no grant but the access to all files. Both name a file by the same document id
 * ("primary:Music/a.mp3"); only the authority differs. So a song keeps its row, its favourite mark and its place when its
 * directory changes from one to the other.
 */
object SkMusicTrees {
    /** Android's own provider for the phone's storage and its cards. */
    const val STORAGE = "com.android.externalstorage.documents"

    /** The app's own provider; the manifest declares the same. */
    const val OWN = "shiroikuma.ongaku.documents"

    fun isOwn(uri: Uri?): Boolean = uri?.authority == OWN

    /** The two providers name files alike: for a comparison the own one counts as Android's. */
    fun normal(authority: String): String = if (authority == OWN) STORAGE else authority

    private val allowed: Boolean
        get() = Build.VERSION.SDK_INT >= 30 && Environment.isExternalStorageManager()

    // ------------------------------------------------------------------ paths and document ids

    private val CARD = Regex("[0-9A-Fa-f]{4}-[0-9A-Fa-f]{4}")
    private val ON_CARD = Regex("^/storage/([0-9A-Fa-f]{4}-[0-9A-Fa-f]{4})(?:/(.*))?$")

    private fun primary(): String = Environment.getExternalStorageDirectory().path

    /** The path behind a document's id - "primary:tmp", "1A2B-3C4D:Books" -; null where the id is of another kind. */
    fun pathOf(id: String, primary: String = primary()): String? {
        val volume = id.substringBefore(':', "")
        val rest = id.substringAfter(':', "").trim('/')
        if (rest.split('/').any { it == ".." }) return null
        val root = when {
            volume == "primary" -> primary
            CARD.matches(volume) -> "/storage/$volume"
            else -> return null
        }
        return if (rest.isEmpty()) root else "$root/$rest"
    }

    /** The document's id of a path, the way back of [pathOf]. */
    fun idOf(path: String, primary: String = primary()): String? {
        if (path == primary || path.startsWith("$primary/")) return "primary:" + path.removePrefix(primary).trim('/')
        val m = ON_CARD.find(path) ?: return null
        return m.groupValues[1] + ":" + m.groupValues[2].trim('/')
    }

    /** Whether the document [id] is [tree] itself or lies in it, by whole names. */
    fun covers(tree: String, id: String): Boolean =
        id == tree || id.startsWith(if (tree.endsWith(":")) tree else "$tree/")

    /** The own tree of a directory; null where it lies on no storage that has an id. */
    fun treeOf(directory: File): Uri? = idOf(directory.path)?.let { DocumentsContract.buildTreeDocumentUri(OWN, it) }

    fun treeIdOf(uri: Uri): String? = runCatching { DocumentsContract.getTreeDocumentId(uri) }.getOrNull()

    /** The id of a song's or playlist's address on the phone's storage, the same for both providers; null otherwise. */
    fun fileIdOf(address: String?): String? {
        val uri = runCatching { Uri.parse(address ?: return null) }.getOrNull() ?: return null
        if (normal(uri.authority ?: return null) != STORAGE) return null
        return runCatching { DocumentsContract.getDocumentId(uri) }.getOrNull()
    }

    // ------------------------------------------------------------------ what can be read now

    /** The own trees the library is built on, readable or not. */
    fun recordedOwn(): List<Uri> = SAFPreferences.getTreeUris().map { Uri.parse(it) }.filter { isOwn(it) }

    /** Whether the directory of an own tree can be read now: the access is there, and its card is in. */
    fun readable(tree: Uri): Boolean = allowed && treeIdOf(tree)?.let { pathOf(it) }?.let { File(it).isDirectory } == true

    /** Every tree the app can read now: the ones the system keeps a grant for, then the own ones. */
    fun held(context: Context): List<Uri> {
        val granted = runCatching {
            context.contentResolver.persistedUriPermissions
                .filter { it.isReadPermission }
                .map { it.uri }
                .filter { treeIdOf(it) != null }
        }.getOrDefault(emptyList())
        return granted + recordedOwn().filter { readable(it) }
    }

    /**
     * Whether [address] lies in an own tree that belongs to the library but cannot be read at the moment: the card is out,
     * or the access to all files is switched off. Nothing of it may be deleted from the library then.
     */
    fun isAway(address: String): Boolean {
        val uri = Uri.parse(address)
        if (!isOwn(uri)) return false
        val tree = treeIdOf(uri) ?: return false
        return recordedOwn().any { treeIdOf(it) == tree && !readable(it) }
    }

    /** The files of several trees, each once: one that a granted tree has already is left out of the own ones. */
    fun <F> once(files: List<F>, address: (F) -> Uri): List<F> {
        val (own, granted) = files.partition { isOwn(address(it)) }
        if (own.isEmpty()) return files
        val seen = granted.mapNotNullTo(HashSet()) { fileIdOf(address(it).toString()) }
        return granted + own.filter { file -> fileIdOf(address(file).toString())?.let { seen.add(it) } ?: true }
    }

    /**
     * The entries whose file was not found under their own address, but under another one of the same file: entry to new
     * address. An address that an entry has already is never given to a second one.
     */
    fun <E> moved(entries: List<E>, address: (E) -> String?, found: Collection<String>): List<Pair<E, String>> {
        val there = found.toHashSet()
        val lost = entries.filter { e -> address(e).let { it != null && it !in there } }
        if (lost.isEmpty()) return emptyList()
        val byId = HashMap<String, String>()
        found.forEach { a -> fileIdOf(a)?.let { byId.putIfAbsent(it, a) } }
        val taken = entries.mapNotNullTo(HashSet()) { address(it) }
        return lost.mapNotNull { e ->
            val to = fileIdOf(address(e))?.let { byId[it] } ?: return@mapNotNull null
            if (taken.add(to)) e to to else null
        }
    }
}
