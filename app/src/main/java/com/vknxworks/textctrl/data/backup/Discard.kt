package com.vknxworks.textctrl.data.backup

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract
import java.io.IOException

/**
 * Removes [target] after an export that failed. Once writing had [begun] it holds half a file. Before that it can be an
 * earlier backup that was picked, still whole: then only an empty one goes, which Android's file page just made.
 */
internal fun discard(resolver: ContentResolver, target: Uri, begun: Boolean) {
    runCatching {
        if (begun || resolver.openInputStream(target)?.use { it.read() } == -1) DocumentsContract.deleteDocument(resolver, target)
    }
}

/** Writes [text] into the picked file [target]. When that fails nothing half or empty stays behind ([discard]). Off the main thread. */
internal fun writeChosen(resolver: ContentResolver, target: Uri, text: String) {
    var begun = false
    try {
        val out = resolver.openOutputStream(target, "wt") ?: throw IOException("no stream")
        begun = true
        out.use { it.write(text.toByteArray(Charsets.UTF_8)) }
    } catch (e: Exception) {
        discard(resolver, target, begun)
        throw e
    }
}

/** How long a picked file waits for what belongs in it to be read, when Android had ended the app behind its file page. */
internal const val CHOSEN_READ_MS = 15_000L
