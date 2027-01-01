package app.simple.felicity.shiroikuma.dialog

import android.app.Activity
import android.content.ClipData
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.text.TextUtils
import android.util.Base64
import androidx.activity.result.contract.ActivityResultContract
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import app.simple.felicity.R

/**
 * Fork (白い熊 音楽): the other apps' side of a direct target - the contract of the black-yellow-theme skill ("Direct targets in
 * another app"), ported from 白い熊 書類管理 (skui/SkShareDestination.kt) and, for text, 白い熊 読書 (share/ShareTargets.java).
 *
 * An app that lets one of its destinations be chosen answers [ACTION_PICK] with [EXTRA_DESTINATION], a string that is kept and
 * handed back and never read here, its name for people, and where it has them a small picture and whether the destination is
 * protected. [ACTION_SEND_TO] sends there, in a small dialog of that app over our screen; an app without it gets the ordinary
 * share, with the destination in it. Both actions stand in the manifest's queries.
 */
object SkShareDestination {
    const val ACTION_PICK = "shiroikuma.action.PICK_SHARE_DESTINATION"
    const val ACTION_SEND_TO = "shiroikuma.action.SEND_TO_DESTINATION"
    private const val EXTRA_DESTINATION = "shiroikuma.extra.SHARE_DESTINATION"
    private const val EXTRA_LABEL = "shiroikuma.extra.SHARE_DESTINATION_LABEL"
    private const val EXTRA_ICON = "shiroikuma.extra.SHARE_DESTINATION_ICON"
    private const val EXTRA_PROTECTED = "shiroikuma.extra.SHARE_DESTINATION_PROTECTED"

    /** On the activity for [ACTION_SEND_TO]: it takes EXTRA_TEXT without a file. */
    private const val META_TEXT = "shiroikuma.share.TEXT"

    private const val PICTURE_MOST_PX = 96
    private const val PICTURE_MOST_BYTES = 128 * 1024
    private const val MAIL = "message/rfc822"
    private const val DAY = 24 * 3600 * 1000L

    class Request(val packageName: String, val current: String?)

    /** [picture] is a PNG in Base64, encoded by us. */
    class Picked(val value: String, val label: String?, val picture: String?, val isProtected: Boolean)

    private fun activities(context: Context, intent: Intent, flags: Int = 0): List<ResolveInfo> =
        try {
            context.packageManager.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY or flags).filter { it.activityInfo.exported }
        } catch (e: RuntimeException) {
            emptyList()
        }

    /** The apps that let one of their destinations be chosen: package and name. */
    fun offeringApps(context: Context): List<Pair<String, String>> =
        activities(context, Intent(ACTION_PICK))
            .filter { it.activityInfo.packageName != context.packageName }
            .distinctBy { it.activityInfo.packageName }
            .map { it.activityInfo.packageName to it.activityInfo.applicationInfo.loadLabel(context.packageManager).toString() }
            .sortedBy { it.second.lowercase() }

    /** The files an intent shares. */
    @Suppress("DEPRECATION")
    fun files(send: Intent): List<Uri> = when (val stream = send.extras?.get(Intent.EXTRA_STREAM)) {
        is Uri -> listOf(stream)
        is List<*> -> stream.filterIsInstance<Uri>()
        else -> emptyList()
    }

    /** A mail that goes to someone already; an empty address is none. */
    fun isAddressed(send: Intent): Boolean =
        send.action == Intent.ACTION_SENDTO || !send.getStringExtra(Intent.EXTRA_EMAIL).isNullOrEmpty() ||
            send.getStringArrayExtra(Intent.EXTRA_EMAIL).orEmpty().any { !it.isNullOrEmpty() }

    /** Whether a direct target has something to take: not from a mail to someone that carries neither a file nor a text. */
    fun takesTargets(send: Intent): Boolean =
        !isAddressed(send) || files(send).isNotEmpty() || !send.getStringExtra(Intent.EXTRA_TEXT).isNullOrEmpty()

    /** The intent that takes [send] to the target, never with the address of a mail; null when its app does not take it. */
    fun sending(context: Context, link: SkShare.Link, send: Intent): Intent? {
        val text = send.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
        val subject = send.getStringExtra(Intent.EXTRA_SUBJECT).orEmpty()
        val files = files(send)
        if (files.isNotEmpty()) {
            val type = send.type?.takeIf { !isAddressed(send) && it != MAIL } ?: typeOf(context, files)
            return sendingFiles(context, link, files, type)?.apply {
                // what a file is shared with goes along, as with every other app; of a mail to someone only the files
                if (isAddressed(send)) return@apply
                if (text.isNotEmpty()) putExtra(Intent.EXTRA_TEXT, text)
                if (subject.isNotEmpty()) putExtra(Intent.EXTRA_SUBJECT, subject)
            }
        }
        if (text.isEmpty()) return null
        sendingText(context, link, subject, text)?.let { return it }
        val file = textFile(context, subject, text)
        val type = if (file.name.endsWith(".html")) "text/html" else "text/plain"
        return sendingFiles(context, link, listOf(SkFiles.content(context, file)), type)
    }

    /** What the files are themselves - of a mail the type says only that it is one -: one type, one kind, or anything. */
    private fun typeOf(context: Context, files: List<Uri>): String {
        val types = files.map { file ->
            try {
                context.contentResolver.getType(file)
            } catch (e: RuntimeException) {
                null
            } ?: return "*/*"
        }.distinct()
        if (types.size == 1) return types[0]
        val kinds = types.map { it.substringBefore('/') }.distinct()
        return if (kinds.size == 1) "${kinds[0]}/*" else "*/*"
    }

    /**
     * The text as it is; null when the app does not say that it takes one. The type in its intent filter tells nothing: some
     * that name every type take files only.
     */
    private fun sendingText(context: Context, link: SkShare.Link, subject: String, text: String): Intent? {
        val intent = Intent(ACTION_SEND_TO).setPackage(link.packageName).setType("text/plain")
        val to = activities(context, intent, PackageManager.GET_META_DATA)
            .firstOrNull { it.activityInfo.metaData?.getBoolean(META_TEXT) == true } ?: return null
        intent.component = ComponentName(to.activityInfo.packageName, to.activityInfo.name)
        intent.putExtra(EXTRA_DESTINATION, link.destination).putExtra(Intent.EXTRA_TEXT, text)
        if (subject.isNotEmpty()) intent.putExtra(Intent.EXTRA_SUBJECT, subject)
        return intent
    }

    /** First the app's own small dialog over our screen, else its ordinary share. */
    private fun sendingFiles(context: Context, link: SkShare.Link, files: List<Uri>, type: String): Intent? {
        val share = if (files.size > 1) Intent.ACTION_SEND_MULTIPLE else Intent.ACTION_SEND
        for (action in listOf(ACTION_SEND_TO, share)) {
            val intent = Intent(action).setPackage(link.packageName).setType(type)
            val to = activities(context, intent).firstOrNull() ?: continue
            intent.component = ComponentName(to.activityInfo.packageName, to.activityInfo.name)
            intent.putExtra(EXTRA_DESTINATION, link.destination)
            if (files.size > 1) intent.putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(files))
            else intent.putExtra(Intent.EXTRA_STREAM, files[0])
            // The system fills the clip data for its own send actions only, and the right to read goes by the clip data.
            intent.clipData = ClipData.newRawUri("", files[0]).apply { files.drop(1).forEach { addItem(ClipData.Item(it)) } }
            return intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return null
    }

    // ---- a text as a file

    /** An address becomes a small page that leads to it, so that a tap opens it; other text stays text. */
    @Throws(IOException::class)
    private fun textFile(context: Context, title: String, text: String): File {
        val t = text.trim()
        val isAddress = Regex("(?i)https?://\\S+").matches(t)
        var content = text
        if (isAddress) {
            val url = TextUtils.htmlEncode(t)
            val head = if (title.isEmpty()) url else TextUtils.htmlEncode(title)
            content = "<!DOCTYPE html>\n<html><head><meta charset=\"utf-8\"><title>$head</title>" +
                "<meta http-equiv=\"refresh\" content=\"0;url=$url\"></head>\n<body><p>$head</p><p><a href=\"$url\">$url</a></p></body></html>\n"
        }
        val name = when {
            title.isNotEmpty() -> title
            isAddress -> Uri.parse(t).host.orEmpty()
            else -> t.substringBefore('\n')
        }
        val file = File(outgoing(context), fileName(context, name) + if (isAddress) ".html" else ".txt")
        file.writeText(content)
        return file
    }

    /** What is left of a text as a file name: one line, at most 60 characters and 180 bytes. */
    private fun fileName(context: Context, text: String): String {
        val clean = text.replace(Regex("[\\p{Cntrl}/\\\\:*?\"<>|]+"), " ").replace(Regex("\\s+"), " ").trim()
        val name = StringBuilder()
        var bytes = 0
        var at = 0
        var count = 0
        while (at < clean.length && count < 60) {
            val c = clean.codePointAt(at)
            bytes += if (c < 0x80) 1 else if (c < 0x800) 2 else if (c < 0x10000) 3 else 4
            if (bytes > 180) break
            name.appendCodePoint(c)
            at += Character.charCount(c)
            count++
        }
        return name.toString().trim('.', ' ').ifEmpty { context.getString(R.string.app_name) }
    }

    /** A new directory in the cache for a file on its way; those of earlier days are cleared away. */
    @Throws(IOException::class)
    private fun outgoing(context: Context): File {
        val root = File(context.cacheDir, "share")
        val now = System.currentTimeMillis()
        root.listFiles()?.filter { now - it.lastModified() > DAY }?.forEach { it.deleteRecursively() }
        val dir = File(root, now.toString())
        if (!dir.isDirectory && !dir.mkdirs()) throw IOException(dir.path)
        return dir
    }

    // ---- choosing

    // The picture comes from another app: its size is looked at before it is decoded, and what is kept is encoded anew. One that
    // is not as agreed is left out.
    private fun readPicture(bytes: ByteArray?): String? {
        if (bytes == null || bytes.isEmpty() || bytes.size > PICTURE_MOST_BYTES) return null
        return try {
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
            if (options.outMimeType != "image/png" || options.outWidth !in 1..PICTURE_MOST_PX || options.outHeight !in 1..PICTURE_MOST_PX) return null
            val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
            val out = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        } catch (e: RuntimeException) {
            null
        }
    }

    /** Null: nothing was chosen, and what was there stays. */
    class PickContract : ActivityResultContract<Request, Picked?>() {
        override fun createIntent(context: Context, input: Request): Intent =
            Intent(ACTION_PICK).setPackage(input.packageName).apply { input.current?.let { putExtra(EXTRA_DESTINATION, it) } }

        override fun parseResult(resultCode: Int, intent: Intent?): Picked? {
            if (resultCode != Activity.RESULT_OK || intent == null) return null
            return try {
                val value = intent.getStringExtra(EXTRA_DESTINATION)
                if (value.isNullOrEmpty()) return null
                Picked(
                    value, intent.getStringExtra(EXTRA_LABEL)?.takeIf { it.isNotBlank() },
                    readPicture(intent.getByteArrayExtra(EXTRA_ICON)), intent.getBooleanExtra(EXTRA_PROTECTED, false)
                )
            } catch (e: RuntimeException) {
                null // extras that cannot be read
            }
        }
    }
}
