package app.simple.felicity.shiroikuma.dialog

import android.app.Activity
import androidx.activity.result.contract.ActivityResultContract
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import java.io.File

/** What the file dialog is open for. */
enum class SkFileMode { SAVE, OPEN, DIRECTORY }

/**
 * Fork (白い熊 音楽): the ways the app asks for a place on the disk - a file to save, files to open, a directory. Each gives
 * the intent of the app's own dialog ([SkFileDialogActivity]), which carries the intent of Android's picker with it for
 * the case that the access to all files is refused. The answer
 * is read with [picked]. Fragments use [SkOpenFile], [SkOpenDirectory] and [SkSaveFile]. Nothing else may open a picker, the
 * music directories excepted, which are still granted through Android's.
 */
object SkFileChoice {
    internal const val MODE = "sk_mode"
    internal const val PURPOSE = "sk_purpose"
    internal const val ENDINGS = "sk_endings"
    internal const val SEVERAL = "sk_several"
    internal const val START = "sk_start"
    internal const val NAME = "sk_name"
    internal const val SYSTEM = "sk_system"
    internal const val PATHS = "sk_paths"

    private fun intent(context: Context, mode: SkFileMode, purpose: Int, start: Uri?, system: Intent): Intent {
        if (Build.VERSION.SDK_INT >= 26 && !system.hasExtra(DocumentsContract.EXTRA_INITIAL_URI)) {
            SkFiles.begin(start)?.let { system.putExtra(DocumentsContract.EXTRA_INITIAL_URI, it) }
        }
        return Intent(context, SkFileDialogActivity::class.java)
            .putExtra(MODE, mode.name)
            .putExtra(PURPOSE, purpose)
            .putExtra(START, SkFiles.directory(start)?.path)
            .putExtra(SYSTEM, system)
    }

    private fun document(type: String, mimes: Array<String>?): Intent =
        Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(type).apply { if (mimes != null) putExtra(Intent.EXTRA_MIME_TYPES, mimes) }

    /** One file of the app's own business; the answer is a path where the app's own dialog gave it. Without [endings] every file may be taken. */
    @JvmStatic
    fun file(context: Context, purpose: Int, start: Uri?, endings: Array<String>?, vararg mimes: String): Intent =
        intent(context, SkFileMode.OPEN, purpose, start, document("*/*", arrayOf(*mimes))).putExtra(ENDINGS, endings)

    @JvmStatic
    fun directory(context: Context, purpose: Int, start: Uri?): Intent =
        intent(context, SkFileMode.DIRECTORY, purpose, start, Intent(Intent.ACTION_OPEN_DOCUMENT_TREE))

    @JvmStatic
    fun save(context: Context, purpose: Int, start: Uri?, name: String, mime: String): Intent =
        intent(
            context, SkFileMode.SAVE, purpose, start,
            Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(mime).putExtra(Intent.EXTRA_TITLE, name),
        ).putExtra(NAME, name)

    /** The place that was chosen: "file://..." from the app's own dialog, "content://..." from Android's picker. */
    @JvmStatic
    fun picked(answer: Intent?): Uri? = answer?.getStringArrayExtra(PATHS)?.firstOrNull()?.let { Uri.fromFile(File(it)) } ?: answer?.data
}

/** A file to open. Launched with the place to begin at, or null. */
class SkOpenFile(private val purpose: Int, private val endings: Array<String>?, private vararg val mimes: String) : ActivityResultContract<Uri?, Uri?>() {
    override fun createIntent(context: Context, input: Uri?): Intent = SkFileChoice.file(context, purpose, input, endings, *mimes)
    override fun parseResult(resultCode: Int, intent: Intent?): Uri? = if (resultCode == Activity.RESULT_OK) SkFileChoice.picked(intent) else null

    companion object {
        fun picture(purpose: Int) = SkOpenFile(purpose, SkFoundKind.PICTURES.endings.toTypedArray(), "image/*")
    }
}

/** A directory to choose. Launched with the place to begin at, or null. */
class SkOpenDirectory(private val purpose: Int) : ActivityResultContract<Uri?, Uri?>() {
    override fun createIntent(context: Context, input: Uri?): Intent = SkFileChoice.directory(context, purpose, input)
    override fun parseResult(resultCode: Int, intent: Intent?): Uri? = if (resultCode == Activity.RESULT_OK) SkFileChoice.picked(intent) else null
}

/** A file to save. Launched with its name. */
class SkSaveFile(private val purpose: Int, private val mime: String) : ActivityResultContract<String, Uri?>() {
    override fun createIntent(context: Context, input: String): Intent = SkFileChoice.save(context, purpose, null, input, mime)
    override fun parseResult(resultCode: Int, intent: Intent?): Uri? = if (resultCode == Activity.RESULT_OK) SkFileChoice.picked(intent) else null
}
