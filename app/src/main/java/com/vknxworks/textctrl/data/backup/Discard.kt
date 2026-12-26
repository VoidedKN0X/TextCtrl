package com.vknxworks.textctrl.data.backup

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract

/**
 * Removes [target] after an export that failed. Once writing had [begun] it holds half a file. Before that it can be an
 * earlier backup that was picked, still whole: then only an empty one goes, which Android's file page just made.
 */
internal fun discard(resolver: ContentResolver, target: Uri, begun: Boolean) {
    runCatching {
        if (begun || resolver.openInputStream(target)?.use { it.read() } == -1) DocumentsContract.deleteDocument(resolver, target)
    }
}
