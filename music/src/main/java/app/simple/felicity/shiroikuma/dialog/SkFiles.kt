package app.simple.felicity.shiroikuma.dialog

import androidx.core.content.FileProvider
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.storage.StorageManager
import android.provider.DocumentsContract
import android.provider.Settings
import app.simple.felicity.preferences.SkMusicTrees
import java.io.File
import java.text.Collator
import java.util.Locale
import app.simple.felicity.R

/**
 * Fork (白い熊 音楽): the files outside the app's own room, as the file dialog ([SkFileDialogActivity]) sees them. A place
 * is named by an address in one of two forms, and [directory] and [begin] take both: "file://...", a real path, as the
 * app's own dialog gives it, and "content://...", as Android's picker gives it. Ported from 白い熊 走査 (sk/SkFiles.kt).
 */
object SkFiles {
    private const val PROVIDER = SkMusicTrees.STORAGE

    /** Whether the system knows an access to all files at all: from Android 11 on. */
    @JvmStatic
    val askable: Boolean
        get() = Build.VERSION.SDK_INT >= 30

    /** Whether the app may read and write every file of the shared storage: what its own dialog needs. */
    @JvmStatic
    val allowed: Boolean
        get() = Build.VERSION.SDK_INT >= 30 && Environment.isExternalStorageManager()

    /** Opens the system's page where the access is given; false where there is no such page. */
    @JvmStatic
    fun openSettings(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < 30) return false
        val own = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:" + context.packageName))
        return runCatching { context.startActivity(own) }.isSuccess ||
            runCatching { context.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)) }.isSuccess
    }

    /** The address under which another app may read a file. */
    fun content(context: Context, file: File): Uri = FileProvider.getUriForFile(context, context.packageName + ".provider", file)

    @JvmStatic
    fun isPath(at: Uri?): Boolean = at != null && at.scheme == "file"

    // ------------------------------------------------------------------ addresses and paths

    /** See [SkMusicTrees.pathOf]. */
    fun pathOf(id: String, primary: String): String? = SkMusicTrees.pathOf(id, primary)

    /** See [SkMusicTrees.idOf]. */
    fun idOf(path: String, primary: String): String? = SkMusicTrees.idOf(path, primary)

    private fun primary(): String = Environment.getExternalStorageDirectory().path

    /** The place as a path, whichever form its address has; null where it has none. */
    @JvmStatic
    fun directory(at: Uri?): File? = runCatching {
        when {
            at == null -> null
            isPath(at) -> at.path?.let { File(it) }
            at.authority != PROVIDER && !SkMusicTrees.isOwn(at) -> null
            else -> pathOf(
                // "/tree/<id>", "/document/<id>" or "/tree/<id>/document/<id>": the document says more than the tree
                if (at.pathSegments.filterIndexed { i, _ -> i % 2 == 0 }.contains("document")) DocumentsContract.getDocumentId(at)
                else DocumentsContract.getTreeDocumentId(at),
                primary(),
            )?.let { File(it) }
        }
    }.getOrNull()

    /** The place where Android's picker is to begin, whichever form the address has. */
    fun begin(at: Uri?): Uri? = runCatching {
        if (isPath(at) || SkMusicTrees.isOwn(at)) directory(at)?.path?.let { idOf(it, primary()) }?.let { DocumentsContract.buildDocumentUri(PROVIDER, it) } else at
    }.getOrNull()

    /** The directory as a person reads it: "Backups", "Books/PDF". */
    @JvmStatic
    fun label(at: Uri): String {
        val path = directory(at)?.path ?: return at.lastPathSegment.orEmpty()
        return idOf(path, primary())?.substringAfter(':')?.takeIf { it.isNotEmpty() } ?: path
    }

    // ------------------------------------------------------------------ what the dialog shows

    /** What lies in a directory; [path] leads to it from the open one, where a search found it further down. */
    class Entry(val name: String, val directory: Boolean, val path: String, read: () -> Pair<Long, Long>) {
        constructor(name: String, directory: Boolean, size: Long, changed: Long) : this(name, directory, name, { size to changed })

        // asked of the disk only when it is needed: a search may find a hundred thousand names
        private val facts by lazy(read)
        val size: Long get() = facts.first
        val changed: Long get() = facts.second
    }

    /** Stored by their place in the list: never reorder. */
    enum class Order { NAME, DATE, SIZE, KIND }

    /** How the list looks: rows in as many columns as there is room for, rows in one, one line an entry, tiles, large tiles. */
    enum class Look { COLUMNS, LIST, COMPACT, TILES, LARGE }

    /** What a name ends in, in small letters: "jpg"; empty where it ends in nothing. */
    fun ending(name: String): String = name.substringAfterLast('.', "").lowercase(Locale.ROOT)

    /** A size in the unit that keeps it short: "1.15 MB". */
    fun size(bytes: Long): String {
        if (bytes < 1024) return "${bytes.coerceAtLeast(0)} B"
        var value = bytes / 1024.0
        var unit = 0
        while (value >= 1024 && unit < 3) {
            value /= 1024
            unit++
        }
        return String.format(Locale.ROOT, "%.2f %s", value, arrayOf("KB", "MB", "GB", "TB")[unit])
    }

    /** The directories used last with [dir] put in front: a few more than are shown, since some may be gone by then. */
    fun used(before: List<String>, dir: String): List<String> = (listOf(dir) + before.filter { it != dir }).take(12)

    /** A path as it was typed or pasted, made plain; null where it is none. "/sdcard" is the phone's own storage. */
    fun typed(text: String, primary: String = primary()): File? {
        val path = text.trim().removePrefix("file://")
        if (!path.startsWith("/")) return null
        val plain = File(path).normalize().path
        val own = listOf("/sdcard", "/storage/self/primary").firstOrNull { plain == it || plain.startsWith("$it/") } ?: return File(plain)
        return File(primary + plain.removePrefix(own))
    }

    /** What lies in [dir]; null where it cannot be read. */
    fun list(dir: File): List<Entry>? = dir.listFiles()?.map { f ->
        val d = f.isDirectory
        Entry(f.name, d, if (d) 0 else f.length(), f.lastModified())
    }

    /** The directories first; by name from A on, by date and size from the newest and the largest on. */
    fun sorted(all: List<Entry>, order: Order): List<Entry> {
        val names = Collator.getInstance()
        val keys = all.associateWith { names.getCollationKey(it.name) }
        val byName = Comparator<Entry> { a, b -> keys.getValue(a).compareTo(keys.getValue(b)).let { if (it != 0) it else a.name.compareTo(b.name) } }
        val within = when (order) {
            Order.NAME -> byName
            Order.DATE -> compareByDescending<Entry> { it.changed }.then(byName)
            Order.SIZE -> compareByDescending<Entry> { it.size }.then(byName)
            Order.KIND -> compareBy<Entry> { if (it.directory) "" else ending(it.name) }.then(byName)
        }
        return all.sortedWith(compareByDescending<Entry> { it.directory }.then(within))
    }

    /** One storage of the phone: its own, a card. */
    class Volume(val root: File, val label: String)

    fun volumes(context: Context): List<Volume> {
        val own = Environment.getExternalStorageDirectory()
        val name = context.getString(R.string.sk_files_internal)
        if (Build.VERSION.SDK_INT < 30) return listOf(Volume(own, name))
        val found = context.getSystemService(StorageManager::class.java)?.storageVolumes.orEmpty()
            .filter { it.state == Environment.MEDIA_MOUNTED || it.state == Environment.MEDIA_MOUNTED_READ_ONLY }
            .mapNotNull { v -> v.directory?.let { Volume(it, if (v.isPrimary) name else v.getDescription(context) ?: it.name) } }
        return found.ifEmpty { listOf(Volume(own, name)) }
    }

    /** The nearest directory from [at] upwards that is there, within the [volumes]; the phone's own storage otherwise. */
    fun nearest(at: File?, volumes: List<Volume>): File {
        var d = at
        while (d != null) {
            val here: File = d
            if (volumes.none { here == it.root || here.path.startsWith(it.root.path + "/") }) break
            if (here.isDirectory) return here
            d = here.parentFile
        }
        return volumes.first().root
    }
}
