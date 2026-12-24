package com.vknxworks.textctrl.data.crypto

import android.content.SharedPreferences
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

/** Seals one text and opens it again. */
interface TextSealer {
    /** Null when it can't be sealed right now. */
    fun seal(plain: String): String?

    /** Null when it can't be opened right now, which may pass. */
    fun open(sealed: String): String?

    /** Sealed with a key of an earlier version: sealed again while it still opens. */
    fun isOld(sealed: String): Boolean = false
}

/** Where a sealed text is kept, with room to set texts aside that can't be opened. */
interface KeptPlace {
    /** The text, or null when there is none. Throws when there is one that can't be read. */
    fun read(): String?

    /** Replaces the text in one step. */
    fun write(sealed: String): Boolean

    fun delete(): Boolean

    /** Renames the text; one set aside before is never replaced. */
    fun setAside(): Boolean

    /** What was set aside: name to text (null when it can't be read). */
    fun aside(): Map<String, String?>

    fun deleteAside(name: String): Boolean
}

/**
 * One value kept sealed in [place], for data that exists nowhere else.
 *
 * "Can't be opened" is never taken for "there is none": the phone's secure storage can be busy, and after a system
 * update a key can stop working. So what can't be opened is never deleted or written over. It stays where it is until
 * something new has to be saved; then it is renamed, and tried again at every [load]. Not safe to use from two
 * threads at once: callers hold a lock of their own.
 */
class Kept<T : Any>(
    private val place: KeptPlace,
    private val sealer: TextSealer,
    private val encode: (T) -> String,
    private val decode: (String) -> T,
) {
    /** [now]: the value, null when there is none (or [unreadable]). [older]: what was set aside and opens again. */
    class Found<T>(val now: T?, val older: Map<String, T>)

    /** The value itself can't be opened, so far. */
    @Volatile var unreadable = false
        private set

    /** Something that was set aside still can't be opened. */
    @Volatile var asideUnreadable = false
        private set

    val anyUnreadable: Boolean get() = unreadable || asideUnreadable

    fun load(): Found<T> {
        var now: T? = null
        unreadable = try {
            val sealed = place.read()
            now = sealed?.let(::open)
            // Still opens with the key of an earlier version: sealed again with a newer one. If that fails, it stays as it is.
            if (sealed != null && now != null && sealer.isOld(sealed)) runCatching { sealer.seal(encode(now!!))?.let(place::write) }
            sealed != null && now == null
        } catch (e: Exception) {
            true
        }
        val older = LinkedHashMap<String, T>()
        asideUnreadable = try {
            val all = place.aside()
            for ((name, sealed) in all) sealed?.let(::open)?.let { older[name] = it }
            older.size < all.size
        } catch (e: Exception) {
            true
        }
        return Found(now, older)
    }

    private fun open(sealed: String): T? = try {
        sealer.open(sealed)?.let(decode)
    } catch (e: Exception) {
        null
    }

    /**
     * Saves [value]; null means there is nothing left to keep. False when it wasn't saved: then everything on the phone
     * is as it was, except that a text that can't be opened may have been renamed.
     */
    fun save(value: T?): Boolean = try {
        if (value == null) {
            // Nothing new to keep is no reason to touch what can't be opened.
            unreadable || place.delete()
        } else {
            val sealed = sealer.seal(encode(value))
            when {
                sealed == null -> false
                unreadable && !place.setAside() -> false
                else -> {
                    if (unreadable) {
                        unreadable = false
                        asideUnreadable = true
                    }
                    place.write(sealed)
                }
            }
        }
    } catch (e: Exception) {
        false
    }

    /** Something set aside was opened, and is saved with the rest now. */
    fun forgetAside(name: String): Boolean = runCatching { place.deleteAside(name) }.getOrDefault(false)

    /** Gives up on a value that can't be opened: it is renamed, not deleted. */
    fun startOver(): Boolean {
        if (!unreadable) return true
        if (!runCatching { place.setAside() }.getOrDefault(false)) return false
        unreadable = false
        asideUnreadable = true
        return true
    }

    /** Deletes everything, also what can't be opened. Only when that is what was asked for. */
    fun wipe(): Boolean = runCatching {
        val gone = place.aside().keys.map(place::deleteAside).all { it }
        unreadable = !place.delete()
        asideUnreadable = !gone
        gone && !unreadable
    }.getOrDefault(false)
}

/** Tries [again] a few times, further and further apart, after something couldn't be saved. One at a time. */
class SaveLater(private val pauses: List<Long> = listOf(1_000, 4_000, 15_000, 60_000, 300_000), private val again: () -> Boolean) {
    private var running = false

    @Synchronized
    fun start() {
        if (running) return
        running = true
        Thread({
            for (pause in pauses) {
                Thread.sleep(pause)
                if (runCatching(again).getOrDefault(false)) break
            }
            synchronized(this) { running = false }
        }, "save-later").apply { isDaemon = true }.start()
    }
}

/** A text in a file of its own; set aside as `<name>.unreadable-<time>`. */
class KeptFile(private val file: File) : KeptPlace {
    private val prefix = file.name + ".unreadable-"

    override fun read(): String? = if (file.exists()) file.readText() else null

    override fun write(sealed: String): Boolean {
        val tmp = File(file.path + ".tmp")
        FileOutputStream(tmp).use {
            it.write(sealed.toByteArray(Charsets.UTF_8))
            it.fd.sync()
        }
        return tmp.renameTo(file)
    }

    override fun delete(): Boolean = !file.exists() || file.delete()

    override fun setAside(): Boolean {
        if (!file.exists()) return true
        var time = System.currentTimeMillis()
        while (File(file.parentFile, prefix + time).exists()) time++
        return file.renameTo(File(file.parentFile, prefix + time))
    }

    override fun aside(): Map<String, String?> = (file.parentFile?.listFiles() ?: throw IOException("can't list the files"))
        .filter { it.name.startsWith(prefix) }.sortedBy { it.name }
        .associate { f -> f.name to runCatching { f.readText() }.getOrNull() }

    override fun deleteAside(name: String): Boolean = name.startsWith(prefix) && File(file.parentFile, name).let { !it.exists() || it.delete() }
}

/** A text under [key] in the settings; set aside as `<key>_unreadable_<time>`. */
class KeptPref(private val prefs: SharedPreferences, private val key: String) : KeptPlace {
    private val prefix = key + "_unreadable_"

    override fun read(): String? = prefs.getString(key, null)

    override fun write(sealed: String): Boolean = prefs.edit().putString(key, sealed).commit()

    override fun delete(): Boolean = !prefs.contains(key) || prefs.edit().remove(key).commit()

    override fun setAside(): Boolean {
        val sealed = prefs.getString(key, null) ?: return true
        var time = System.currentTimeMillis()
        while (prefs.contains(prefix + time)) time++
        return prefs.edit().putString(prefix + time, sealed).remove(key).commit()
    }

    override fun aside(): Map<String, String?> =
        prefs.all.filterKeys { it.startsWith(prefix) }.toSortedMap().mapValues { it.value as? String }

    override fun deleteAside(name: String): Boolean = name.startsWith(prefix) && prefs.edit().remove(name).commit()
}
