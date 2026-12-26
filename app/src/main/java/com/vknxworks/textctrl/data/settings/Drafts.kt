package com.vknxworks.textctrl.data.settings

import com.vknxworks.textctrl.data.crypto.SealedText

/** Where [Drafts] keeps its values: the `chats` preferences in the app, a map in tests. */
interface DraftSlots {
    fun read(name: String): String?

    /** The chats that have a draft. */
    fun ids(): Set<Long>

    /** Stores [puts], removes [removes] and sets the chats with a draft to [ids], all in one write. With [now], false: not saved. */
    fun write(puts: Map<String, String>, removes: Set<String>, ids: Set<Long>, now: Boolean): Boolean
}

/** The app lock's own encryption of drafts (the vault key, only in memory while unlocked). */
interface PinLayer {
    val enabled: Boolean
    val isOpen: Boolean
    fun isSealed(value: String): Boolean
    fun seal(plain: String): String?
    fun open(sealed: String): String?
}

/**
 * Unsent drafts, one per chat, and how they are stored:
 *
 * - app lock on: encrypted with the lock's vault key (`vault1:…`), exactly as before;
 * - app lock off: encrypted with the app's data key (`TEXTCTRL-REST1:…`, [SealedText]);
 * - no key yet, or none to be had now: only in memory ([waiting]) until it is there ([sealOrdinary]). Never written as
 *   ordinary text; earlier versions did that, and such a draft is still read, and sealed as soon as there is a key;
 * - reading accepts all of these, whatever the lock's state is now. [olderKeys] are the data keys from before a new
 *   one had to be made: drafts sealed with those still open if the phone gives such a key again.
 *
 * [dataKey] must only hand over a key that is already in memory: [read] and [save] run on the main thread
 * while a chat opens and closes, so nothing here may wait for the phone's secure hardware.
 *
 * A draft sealed with the data key that can't be opened (the key isn't loaded yet, or is lost) is never
 * thrown away by saving: an empty save leaves it where it is, and a new draft first moves it aside under
 * [asideName]. [recover] hands such drafts back once they can be opened. Only deleting the chat
 * ([discard]) removes them.
 */
class Drafts(
    private val slots: DraftSlots,
    private val pin: PinLayer,
    private val olderKeys: () -> List<ByteArray> = { emptyList() },
    private val dataKey: () -> ByteArray?,
) {
    /** Newest drafts that couldn't be encrypted yet, so not on the disk. */
    private val waiting = HashMap<Long, String>()

    /** Chats whose stored draft couldn't be opened when their composer asked for it. */
    private val unseen = HashSet<Long>()

    /** Set-aside drafts that [recover] handed to a composer; they go at that chat's next save. */
    private val handed = HashMap<Long, Set<String>>()

    /** The draft for [id], or "" (also while locked, or when it can't be opened right now). */
    @Synchronized
    fun read(id: Long): String {
        // A new composer: whatever was handed to an earlier one that never saved it is offered again.
        handed.remove(id)
        waiting[id]?.let { return it }
        val raw = slots.read(name(id)) ?: return ""
        if (pin.isSealed(raw)) return pin.open(raw).orEmpty()
        if (!SealedText.isSealed(raw)) return raw
        val plain = openRest(raw)
        if (plain == null) {
            unseen += id
            return ""
        }
        unseen -= id
        return plain
    }

    @Synchronized
    fun save(id: Long, text: String) {
        val name = name(id)
        val raw = slots.read(name)
        // A draft the composer never got to see: it must not be lost to this save.
        val stuck = raw != null && !pin.isSealed(raw) && SealedText.isSealed(raw) && (id in unseen || openRest(raw) == null)
        val puts = HashMap<String, String>()
        val removes = HashSet<String>()
        var ids = slots.ids()
        var movedAside = false
        if (text.isBlank()) {
            if (!stuck) {
                removes += name
                ids = ids - id
            }
        } else {
            val stored = if (pin.enabled) pin.seal(text) ?: return else sealRest(text)
            if (stored == null) {
                waiting[id] = text
                return
            }
            puts[name] = stored
            ids = ids + id
            movedAside = stuck
        }
        waiting.remove(id)
        // What stays set aside: everything that wasn't handed back to the composer, plus the stuck draft.
        val asideName = asideName(id)
        val asideRaw = slots.read(asideName)
        val before = entries(asideRaw)
        val after = before.filter { it !in handed[id].orEmpty() } + (if (movedAside && raw != null) listOf(raw) else emptyList())
        if (after != before) {
            if (after.isEmpty()) removes += asideName else puts[asideName] = after.joinToString("\n")
        }
        slots.write(puts, removes, ids, now = false)
        handed.remove(id)
        if (!stuck || movedAside) unseen -= id
    }

    /** The chat is gone: its draft goes too, whatever state it is in. */
    @Synchronized
    fun discard(id: Long) {
        waiting.remove(id)
        slots.write(emptyMap(), setOf(name(id), asideName(id)), slots.ids() - id, now = false)
        unseen -= id
        handed.remove(id)
    }

    /** [id] has a draft its composer hasn't seen: one that couldn't be opened, or one that was set aside. */
    @Synchronized
    fun needsRecovery(id: Long): Boolean =
        id in unseen || entries(slots.read(asideName(id))).any { it !in handed[id].orEmpty() }

    /**
     * The text of [id]'s drafts that couldn't be opened before and can be now (oldest first, one per line
     * block), or "". Each is handed over once; what was set aside leaves storage at the chat's next save.
     */
    @Synchronized
    fun recover(id: Long): String {
        val parts = ArrayList<String>()
        val already = handed[id].orEmpty()
        val nowHanded = HashSet(already)
        for (entry in entries(slots.read(asideName(id)))) {
            if (entry in already) continue
            val plain = openAny(entry) ?: continue
            parts += plain
            nowHanded += entry
        }
        if (nowHanded.isNotEmpty()) handed[id] = nowHanded
        if (id in unseen) {
            val raw = slots.read(name(id))
            if (raw == null || pin.isSealed(raw) || !SealedText.isSealed(raw)) {
                // Replaced or removed since; there is nothing unseen left under this name.
                unseen -= id
            } else {
                val plain = openRest(raw)
                if (plain != null) {
                    parts += plain
                    unseen -= id
                }
            }
        }
        return parts.filter { it.isNotBlank() }.joinToString("\n")
    }

    /** Writes the drafts that waited for a key. */
    private fun writeWaiting() = waiting.toMap().forEach { (id, text) -> save(id, text) }

    /** The data key is in memory now: writes what waited for it, and seals drafts that are still ordinary text (app lock off only). */
    @Synchronized
    fun sealOrdinary() {
        writeWaiting()
        if (pin.enabled) return
        val key = dataKey() ?: return
        val puts = HashMap<String, String>()
        for (id in slots.ids()) {
            val raw = slots.read(name(id)) ?: continue
            if (pin.isSealed(raw) || SealedText.isSealed(raw)) continue
            // seal() opens its own result again and compares; when that fails the ordinary text stays.
            SealedText.seal(key, raw)?.let { puts[name(id)] = it }
        }
        if (puts.isNotEmpty()) slots.write(puts, emptySet(), slots.ids(), now = false)
    }

    /** The app lock went on: encrypt every draft with its key. One that can't be opened stays as it is. */
    @Synchronized
    fun sealForPin() {
        writeWaiting()
        val puts = HashMap<String, String>()
        for (id in slots.ids()) {
            val raw = slots.read(name(id)) ?: continue
            if (pin.isSealed(raw)) continue
            val plain = if (SealedText.isSealed(raw)) openRest(raw) ?: continue else raw
            pin.seal(plain)?.let { puts[name(id)] = it }
        }
        slots.write(puts, emptySet(), slots.ids(), now = true)
    }

    /**
     * The app lock goes off (while unlocked): drafts leave its key, are sealed with the data key instead, and then [lockOff]
     * takes the lock off, before another draft can be sealed with it. False, with the lock still on, when there is no data
     * key now, the app locked meanwhile, or they can't be saved: the lock's key would go and take them along.
     */
    @Synchronized
    fun openFromPin(lockOff: () -> Unit): Boolean {
        if (dataKey() == null && slots.ids().any { id -> slots.read(name(id))?.let(pin::isSealed) == true }) return false
        val puts = HashMap<String, String>()
        val removes = HashSet<String>()
        for (id in slots.ids()) {
            val raw = slots.read(name(id)) ?: continue
            if (pin.isSealed(raw)) {
                val plain = pin.open(raw)
                // One that this lock can't open belongs to an earlier one, and that key is gone. Not when it only locked.
                if (plain != null) puts[name(id)] = sealRest(plain) ?: return false else if (pin.isOpen) removes += name(id) else return false
            }
        }
        if (!pin.isOpen) return false
        if ((puts.isNotEmpty() || removes.isNotEmpty()) && !slots.write(puts, removes, slots.ids(), now = true)) return false
        lockOff()
        return true
    }

    /** The PIN was reset: drafts encrypted with the old key can't be read any more. */
    @Synchronized
    fun dropPinSealed() {
        val removes = HashSet<String>()
        var ids = slots.ids()
        for (id in slots.ids()) {
            val raw = slots.read(name(id))
            if (raw == null || pin.isSealed(raw)) {
                removes += name(id)
                ids = ids - id
            }
        }
        slots.write(emptyMap(), removes, ids, now = true)
    }

    /** Null when it can't be encrypted now. */
    private fun sealRest(plain: String): String? = dataKey()?.let { SealedText.seal(it, plain) }

    private fun openRest(sealed: String): String? =
        (listOfNotNull(dataKey()) + olderKeys()).firstNotNullOfOrNull { key -> runCatching { SealedText.open(key, sealed) }.getOrNull() }

    /** A set-aside value: sealed with the data key, or (never written by this class) ordinary text. */
    private fun openAny(value: String): String? = if (SealedText.isSealed(value)) openRest(value) else value

    private fun entries(aside: String?): List<String> = aside.orEmpty().split('\n').filter { it.isNotEmpty() }

    companion object {
        fun name(id: Long) = "draft_$id"

        /** Sealed drafts of chat [id] that couldn't be opened when a new draft took their place, one per line. */
        fun asideName(id: Long) = "draft_unreadable_$id"
    }
}
