package app.simple.felicity.decorations.utils

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import app.simple.felicity.preferences.SAFPreferences
import app.simple.felicity.preferences.SkMusicTrees
import java.io.File

/**
 * Storage Access Framework grants for the music directories the library is built on — held,
 * missing, and how to ask for one back.
 *
 * ## Why this exists (白い熊, 2026-09-10)
 *
 * The library is scanned from tree URIs the user picked once; [SAFPreferences] remembers *which*
 * directories, and the system remembers *that this installation may read them*. Only the first half
 * is data. A backup restores the directory list, the favourites and the playlists perfectly, and
 * not one byte of the permission — a persisted grant belongs to an installation, so a restored
 * copy on a wiped phone knows exactly which directory its music lives in and is not allowed to look.
 *
 * The repair is the grant, and it is exact: document ids are path-based, so picking the same
 * directory again yields a **byte-identical** tree URI and every row that pointed at it works again
 * with nothing rewritten. This object answers "which recorded directories does this install not hold",
 * hands the picker a place to open, and persists what comes back. Same model as the sister app
 * 書籍閲覧 (`WhiteBearFolderGrants`).
 */
object SkDirectoryGrants {

    /** The trees this installation can read now: granted ones, and those chosen in the app's own file dialog. */
    fun heldTrees(context: Context): List<Uri> = SkMusicTrees.held(context)

    /** The directories the library is built on — what the user picked, restored or not. */
    fun recordedTrees(): List<Uri> = SAFPreferences.getTreeUris()
        .mapNotNull { runCatching { Uri.parse(it) }.getOrNull() }
        .filter { it.authority != null }
        .distinct()

    /**
     * The held tree that contains [target], or null when nothing we hold does.
     *
     * Compared as document ids rather than as URI strings: `volume:relative/path`, matched on
     * whole path segments so that `〇/音楽` never counts as a parent of `〇/音楽別`.
     */
    fun treeCovering(context: Context, target: Uri): Uri? {
        val wanted = runCatching { DocumentsContract.getTreeDocumentId(target) }.getOrNull() ?: return null
        return heldTrees(context).firstOrNull { tree ->
            val held = runCatching { DocumentsContract.getTreeDocumentId(tree) }.getOrNull()
            held != null && SkMusicTrees.normal(tree.authority.orEmpty()) == SkMusicTrees.normal(target.authority.orEmpty()) && isAncestorId(held, wanted)
        }
    }

    fun isCovered(context: Context, target: Uri): Boolean = treeCovering(context, target) != null

    /** At least one recorded music directory is actually readable by this installation. */
    fun anyRecordedHeld(context: Context): Boolean = recordedTrees().any { isCovered(context, it) }

    /** Of the recorded directories, the ones this install no longer holds — in order, each once. */
    fun missing(context: Context): List<Uri> = recordedTrees().filterNot { isCovered(context, it) }

    /**
     * Where the picker should open — the directory we are missing, as a document URI.
     *
     * A hint, not a command: AOSP's picker honours `EXTRA_INITIAL_URI`, and one that ignores it
     * simply opens where it likes, which costs some navigating and nothing else. The grant that
     * comes back is exact either way.
     */
    fun initialUriFor(tree: Uri): Uri? {
        val id = runCatching { DocumentsContract.getTreeDocumentId(tree) }.getOrNull() ?: return null
        // The picker wants a *document* URI to land on, not the tree URI itself.
        return runCatching { DocumentsContract.buildDocumentUri(tree.authority ?: SkMusicTrees.STORAGE, id) }.getOrNull()
    }

    /** The directory of the library that [picked] already belongs to, itself or as a part; null when it is new. */
    fun alreadyIn(context: Context, picked: Uri): Uri? {
        val id = SkMusicTrees.treeIdOf(addressOf(picked) ?: return null) ?: return null
        val held = heldTrees(context).toSet()
        return recordedTrees().firstOrNull { tree ->
            tree in held && SkMusicTrees.normal(tree.authority.orEmpty()) == SkMusicTrees.STORAGE &&
                    SkMusicTrees.treeIdOf(tree)?.let { isAncestorId(it, id) } == true
        }
    }

    /** A directory of the file dialog is a path and becomes a tree of the app's own provider; a granted tree stays one. */
    private fun addressOf(picked: Uri): Uri? =
        if (picked.scheme == "file") picked.path?.let { SkMusicTrees.treeOf(File(it)) } else picked

    /**
     * Record what was just chosen as a music directory, and keep the grant that came with it, if it came from Android's
     * picker. One that lies in a readable directory of the library already is not recorded twice. Recorded directories
     * that the new one stands in for - not readable any more, or chosen in the file dialog and lying inside it - go.
     */
    fun persist(context: Context, picked: Uri): Boolean {
        val tree = addressOf(picked) ?: return false
        if (!SkMusicTrees.isOwn(tree)) {
            val taken = runCatching {
                context.contentResolver.takePersistableUriPermission(
                        tree,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                true
            }.getOrDefault(false)
            if (!taken) return false
        } else {
            if (alreadyIn(context, picked) != null) return true
            if (!SkMusicTrees.readable(tree)) return false
        }
        val id = SkMusicTrees.treeIdOf(tree) ?: return false
        val held = heldTrees(context).toSet()
        recordedTrees().filter { old ->
            old != tree && SkMusicTrees.normal(old.authority.orEmpty()) == SkMusicTrees.normal(tree.authority.orEmpty()) &&
                    (SkMusicTrees.isOwn(old) || old !in held) && SkMusicTrees.treeIdOf(old)?.let { isAncestorId(id, it) } == true
        }.forEach { SAFPreferences.removeTreeUri(it.toString()) }
        SAFPreferences.addTreeUri(tree.toString())
        return true
    }

    /** Drop the recorded directories this install does not hold — the user has said they are gone. */
    fun forgetMissing(context: Context) {
        missing(context).forEach { SAFPreferences.removeTreeUri(it.toString()) }
    }

    /** `〇/音楽` — the readable half of a tree URI, for telling the user which directory. */
    fun displayPathOf(tree: Uri): String {
        val id = runCatching { DocumentsContract.getTreeDocumentId(tree) }.getOrNull() ?: return tree.toString()
        val relative = id.substringAfter(':', missingDelimiterValue = id)
        return relative.ifEmpty { id }
    }

    /** True when [candidate] is [ancestor] itself or something beneath it, by whole segments. */
    private fun isAncestorId(ancestor: String, candidate: String): Boolean {
        if (ancestor == candidate) return true
        val volumeA = ancestor.substringBefore(':', missingDelimiterValue = "")
        val volumeB = candidate.substringBefore(':', missingDelimiterValue = "")
        if (volumeA != volumeB) return false
        val pathA = ancestor.substringAfter(':', missingDelimiterValue = "").trimEnd('/')
        val pathB = candidate.substringAfter(':', missingDelimiterValue = "")
        // An empty ancestor path is the volume root and covers everything on it.
        if (pathA.isEmpty()) return true
        return pathB == pathA || pathB.startsWith("$pathA/")
    }
}
