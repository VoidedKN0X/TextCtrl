package com.vknxworks.textctrl.data.settings

/**
 * Drafts written while the drafts on the phone can't be read: they wait in memory, because what is on the phone may hold
 * another draft of the same chat. Once it can be read, neither takes the place of the other.
 */
class HeldDrafts {
    private val held = LinkedHashMap<Long, String>()

    /** Drafts from the phone that the chat's open text field hasn't shown. */
    private val older = HashMap<Long, String>()

    @Synchronized
    fun hold(id: Long, text: String) {
        if (text.isBlank()) held.remove(id) else held[id] = text
    }

    /** What the chat [id] opens with, or null to look on the phone. */
    @Synchronized
    fun read(id: Long): String? {
        // From now on the text field shows all of it.
        older.remove(id)
        return held[id]
    }

    /** [text], as it is saved for [id]: with the draft in front that its text field never showed. */
    @Synchronized
    fun withOlder(id: Long, text: String): String {
        val before = older[id] ?: return text
        return if (text.isBlank()) before else if (before in text) text else before + "\n" + text
    }

    @Synchronized
    fun discard(id: Long) {
        held.remove(id)
        older.remove(id)
    }

    /** The drafts on the phone can be read again. */
    @Synchronized
    fun release(read: (Long) -> String, save: (Long, String) -> Unit) {
        for ((id, text) in held) {
            read(id).takeIf { it.isNotBlank() }?.let { older[id] = it }
            save(id, withOlder(id, text))
        }
        held.clear()
    }
}
