package com.vknxworks.textctrl.data.settings

import android.content.Context
import com.vknxworks.textctrl.data.crypto.Kept
import com.vknxworks.textctrl.data.crypto.KeptPref
import com.vknxworks.textctrl.data.crypto.KeystoreCrypto
import com.vknxworks.textctrl.data.lock.TwicePrefs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Your signature and your quick-reply templates. */
@Serializable
data class Snippets(
    /** Added on a new line under every text you send from a chat; blank for none. */
    val signature: String = "",
    /** Ready-made texts to put in the text field with one tap. */
    val templates: List<String> = emptyList(),
) {
    /** The same, cut down to what TextCtrl accepts (also for a file that was edited by hand). */
    fun cleaned(): Snippets = Snippets(
        signature = signature.trim().take(MAX_SIGNATURE),
        templates = templates.map { it.trim().take(MAX_TEMPLATE) }.filter { it.isNotEmpty() }.distinct().take(MAX_TEMPLATES),
    )

    companion object {
        const val MAX_SIGNATURE = 160
        const val MAX_TEMPLATE = 1000
        const val MAX_TEMPLATES = 50

        private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

        fun encode(value: Snippets): String = json.encodeToString(serializer(), value)

        fun decode(text: String): Snippets? = runCatching { json.decodeFromString(serializer(), text).cleaned() }.getOrNull()

        /** [now] with what [older] has more; null when it doesn't all fit, so nothing is dropped unseen. */
        fun merged(now: Snippets, older: Snippets): Snippets? {
            val all = Snippets(now.signature.ifBlank { older.signature }, (now.templates + older.templates).distinct())
            return all.takeIf { it.templates.size <= MAX_TEMPLATES && (now.signature.isBlank() || older.signature.isBlank() || now.signature == older.signature) }
        }

        /** [text] with [signature] under it, the way it is sent. Nothing is added to an empty text or twice. */
        fun sign(text: String, signature: String): String {
            val sig = signature.trim()
            if (sig.isEmpty() || text.isBlank() || text.trimEnd().endsWith("\n" + sig)) return text
            return text.trimEnd() + "\n" + sig
        }

        /** The opposite of [sign], for a message that goes back into the text field to be changed. */
        fun unsign(text: String, signature: String): String {
            val sig = signature.trim()
            if (sig.isEmpty() || !text.endsWith("\n" + sig)) return text
            return text.removeSuffix("\n" + sig)
        }
    }
}

/**
 * Keeps [Snippets] on the phone, encrypted with the same key in the phone's secure hardware as scheduled
 * messages ([KeystoreCrypto]). Reading asks the secure hardware, which is slow, so it happens on a thread of
 * its own from the moment the app starts; until then [state] is null.
 *
 * If what is stored can't be opened, it is left exactly as it is: [unreadable] is true and nothing can be saved over
 * it. It is tried again, also after you started again without it ([Kept]).
 */
class SnippetStore(context: Context) {
    private val prefs = TwicePrefs.of(context.applicationContext, "snippets")
    private val kept = Kept(
        KeptPref(prefs, KEY),
        KeystoreCrypto,
        Snippets::encode,
        { checkNotNull(Snippets.decode(it)) },
    )

    private val _state = MutableStateFlow<Snippets?>(null)
    val state: StateFlow<Snippets?> = _state.asStateFlow()

    private val _unreadable = MutableStateFlow(false)
    val unreadable: StateFlow<Boolean> = _unreadable.asStateFlow()

    init {
        Thread({ load() }, "snippets").start()
    }

    @Synchronized
    private fun load() {
        val before = _state.value
        val stuck = _unreadable.value
        prefs.reload()
        val found = kept.load()
        var value = (if (before != null && !stuck) before else found.now) ?: Snippets()
        for ((name, older) in found.older) {
            val all = Snippets.merged(value, older)?.cleaned() ?: continue
            if (!kept.save(all)) break
            value = all
            kept.forgetAside(name)
        }
        _unreadable.value = kept.unreadable || prefs.unreadable
        _state.value = value
    }

    /** Tries again to open what couldn't be opened. Slow: off the main thread. */
    fun reload(): Boolean {
        if (_state.value != null && (kept.anyUnreadable || prefs.unreadable)) load()
        return !kept.anyUnreadable && !prefs.unreadable
    }

    /** The signature, or "" while it isn't read yet. */
    val signature: String get() = _state.value?.signature.orEmpty()

    /**
     * Saves [next]. Slow (the secure hardware): never on the main thread. False when it couldn't be saved:
     * not read yet, stored data that can't be opened, or the secure hardware refused.
     */
    @Synchronized
    fun save(next: Snippets): Boolean {
        if (_state.value == null || _unreadable.value) return false
        val clean = next.cleaned()
        if (!kept.save(clean)) return false
        _state.value = clean
        return true
    }

    /**
     * Sets stored data aside that can't be opened (it isn't deleted), so a new signature and new templates can be
     * made. Only ever called after you said so on the screen that explains it. Does nothing when the data can be read.
     */
    @Synchronized
    fun startOver() {
        if (!_unreadable.value) return
        if (!prefs.startNew() || !kept.startOver()) return
        _state.value = Snippets()
        _unreadable.value = false
    }

    private companion object {
        const val KEY = "data"
    }
}
