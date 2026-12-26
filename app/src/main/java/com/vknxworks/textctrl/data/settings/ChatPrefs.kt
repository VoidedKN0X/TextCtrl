package com.vknxworks.textctrl.data.settings

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import com.vknxworks.textctrl.R
import com.vknxworks.textctrl.data.crypto.DataKeyStore
import com.vknxworks.textctrl.data.crypto.Kept
import com.vknxworks.textctrl.data.crypto.SaveLater
import com.vknxworks.textctrl.data.crypto.KeptPref
import com.vknxworks.textctrl.data.crypto.KeystoreCrypto
import com.vknxworks.textctrl.data.crypto.KeystoreWrapper
import com.vknxworks.textctrl.data.crypto.keyForNew
import kotlinx.coroutines.delay
import com.vknxworks.textctrl.data.lock.LockVault
import com.vknxworks.textctrl.data.lock.TwicePrefs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first

/**
 * A starred message: its chat, its key in Android's message store ("s12" for a text, "m7" for a picture
 * message) and when it was sent or received. The time is checked when the star is shown, because the
 * message store can give a deleted message's number to a new one.
 */
data class Star(val threadId: Long, val key: String, val date: Long) {
    fun encode(): String = "$threadId/$key/$date"

    companion object {
        fun of(m: com.vknxworks.textctrl.sms.Message) = Star(m.threadId, m.key, m.date)

        fun decode(raw: String): Star? {
            val parts = raw.split('/')
            if (parts.size != 3) return null
            val thread = parts[0].toLongOrNull() ?: return null
            val date = parts[2].toLongOrNull() ?: return null
            val key = parts[1]
            if (key.length < 2 || (key[0] != 's' && key[0] != 'm') || key.drop(1).toLongOrNull() == null) return null
            return Star(thread, key, date)
        }
    }
}

/**
 * What TextCtrl keeps about chats on its own: pinned, archived and muted chats, and unsent drafts.
 * Texts themselves stay in Android's message store, like with any SMS app.
 *
 * Drafts are encrypted with the app lock's key while the lock is on, so a locked TextCtrl can't read them,
 * and with the app's data key while it is off, so a copy of TextCtrl's files doesn't show them ([Drafts]).
 */
class ChatPrefs(context: Context, private val vault: LockVault) {
    private val appContext = context.applicationContext
    private val prefs = TwicePrefs.of(appContext, "chats")

    init {
        // Bubbles were removed in 0.6.3; forget which chats had them.
        if (prefs.contains("bubbled")) prefs.edit().remove("bubbled").apply()
    }

    private val _unreadable = MutableStateFlow(prefs.unreadable)
    /**
     * Nothing that is kept about chats can be read, also not from its copy. That isn't "nothing pinned, muted, starred or
     * hidden": the lists stay closed ([hiddenUnknown]), nothing is deleted by itself and nothing is written, until it can be
     * read ([reloadHidden]) or you choose to begin again ([startNew]).
     */
    val unreadable: StateFlow<Boolean> = _unreadable.asStateFlow()

    private val _pinned = MutableStateFlow(readSet(K_PINNED))
    val pinned: StateFlow<Set<Long>> = _pinned.asStateFlow()

    private val _archived = MutableStateFlow(readSet(K_ARCHIVED))
    val archived: StateFlow<Set<Long>> = _archived.asStateFlow()

    private val _muted = MutableStateFlow(readSet(K_MUTED))
    val muted: StateFlow<Set<Long>> = _muted.asStateFlow()

    private val _drafts = MutableStateFlow(readSet(K_DRAFTS))
    /** Chats with an unsent draft. */
    val drafts: StateFlow<Set<Long>> = _drafts.asStateFlow()

    // Reading the hidden chats asks the phone's secure hardware, which is slow, and TextCtrl also starts for
    // every incoming message. So the list is read on a thread of its own from the moment the app starts.
    // Nothing ever sees it half-read: every way in ([hidden], [isHidden], [setHidden]) goes through
    // [ensureHidden], which waits for the read to finish (or does it itself when it hasn't begun), so a hidden
    // chat can't be listed or shown in a notification before the list is known.
    private val _hidden = MutableStateFlow<Set<Long>>(emptySet())
    private val hiddenFlow = _hidden.asStateFlow()
    private val hiddenLock = Any()
    @Volatile private var hiddenLoaded = false
    private val hiddenKept = Kept<Set<Long>>(
        KeptPref(prefs, K_HIDDEN),
        KeystoreCrypto,
        { it.joinToString(",") },
        { text -> text.split(',').filter { it.isNotEmpty() }.map { it.toLong() }.toSet() },
    )

    /** The list was asked for while nothing could be read. */
    private var hiddenMissed = false

    /** Something in memory isn't saved yet. */
    private var hiddenUnsaved = false
    private val hiddenLater = SaveLater { reloadHidden() }

    private val _hiddenUnreadable = MutableStateFlow(false)
    /**
     * It can't be told which chats you hid (or not all of them), and you didn't choose to see every chat anyway
     * ([showAllChats]). Until then the lists stay closed and notifications show no names.
     */
    val hiddenUnknown: StateFlow<Boolean>
        get() {
            ensureHidden()
            return _hiddenUnreadable.asStateFlow()
        }

    init {
        if (prefs.unreadable || prefs.all.keys.any { it.startsWith(K_HIDDEN) }) {
            Thread({ runCatching { ensureHidden() } }, "hidden-chats").start()
        } else {
            hiddenLoaded = true
        }
    }

    private fun ensureHidden() {
        if (hiddenLoaded) return
        synchronized(hiddenLock) {
            if (!hiddenLoaded) {
                loadHidden()
                hiddenLoaded = true
            }
        }
    }

    private fun loadHidden() {
        // Read in full before: what is in memory is newer than what is saved (a chat you unhid since stays unhidden).
        val known = hiddenLoaded && !hiddenKept.unreadable && !hiddenMissed
        hiddenMissed = prefs.unreadable
        val found = hiddenKept.load()
        val before = _hidden.value
        // Both together: a chat you hid before and one you hid since are both hidden.
        val all = before + (if (known) emptySet() else found.now.orEmpty()) + found.older.values.flatten()
        if ((found.older.isNotEmpty() || hiddenUnsaved) && hiddenKept.save(all)) {
            hiddenUnsaved = false
            found.older.keys.forEach { hiddenKept.forgetAside(it) }
        }
        _hidden.value = all
        tellHidden()
    }

    private fun tellHidden() {
        val stuck = hiddenKept.anyUnreadable || prefs.unreadable
        if (!stuck && prefs.contains(K_SHOW_ALL)) prefs.edit().remove(K_SHOW_ALL).apply()
        _hiddenUnreadable.value = stuck && !prefs.getBoolean(K_SHOW_ALL, false)
    }

    /** Tries again to open what couldn't be opened. True when nothing is left that can't. Slow: off the main thread. */
    fun reloadHidden(): Boolean {
        ensureHidden()
        synchronized(hiddenLock) {
            val back = prefs.reload()
            if (back || hiddenKept.anyUnreadable || hiddenUnsaved) loadHidden()
            if (back) readAgain()
            return !prefs.unreadable && !hiddenKept.anyUnreadable && !hiddenUnsaved
        }
    }

    /** Your own choice: begins again without what can't be read, which is put aside. False: that didn't work, nothing changed. */
    fun startNew(): Boolean {
        ensureHidden()
        synchronized(hiddenLock) {
            if (!prefs.unreadable) return true
            if (!prefs.startNew()) return false
            loadHidden()
            readAgain()
            return true
        }
    }

    /** Everything but the hidden chats, after the file could be read or began again. */
    private fun readAgain() {
        _pinned.value = readSet(K_PINNED)
        _archived.value = readSet(K_ARCHIVED)
        _muted.value = readSet(K_MUTED)
        _drafts.value = readSet(K_DRAFTS)
        _autoDelete.value = readAutoDelete()
        _bubbleColors.value = readBubbleColors()
        _starred.value = readStars()
        _spam.value = readSet(K_SPAM)
        _notSpam.value = readSet(K_NOT_SPAM)
        _unreadable.value = prefs.unreadable
        heldDrafts.release(draftBox::read, draftBox::save)
    }

    /** True, and says so, when a change can't be kept because what is there can't be read. */
    private fun refused(): Boolean {
        if (!prefs.unreadable) return false
        Handler(Looper.getMainLooper()).post { Toast.makeText(appContext, appContext.getString(R.string.chats_not_saved), Toast.LENGTH_LONG).show() }
        return true
    }

    /** You chose to see every chat although it can't be told which ones you hid. What is saved stays as it is. */
    fun showAllChats() {
        prefs.edit().putBoolean(K_SHOW_ALL, true).apply()
        _hiddenUnreadable.value = false
    }

    /** Every hidden chat goes back to Chats ("Stop hiding chats", or their forgotten PIN), also what can't be opened. False: not saved, nothing changed. */
    fun unhideAll(): Boolean {
        ensureHidden()
        return synchronized(hiddenLock) {
            // Still on the phone: they would be hidden again at the next start, without their PIN.
            if (!prefs.goneOrAsBefore(K_HIDDEN) { hiddenKept.wipe() }) {
                loadHidden()
                return@synchronized false
            }
            hiddenUnsaved = false
            _hidden.value = emptySet()
            tellHidden()
            true
        }
    }

    /**
     * Hidden chats. Which chats they are is encrypted with a key in the phone's secure hardware, so a copy
     * of TextCtrl's files doesn't tell; the hidden-chats PIN guards the screen that shows them.
     */
    val hidden: StateFlow<Set<Long>>
        get() {
            ensureHidden()
            return hiddenFlow
        }

    private val _autoDelete = MutableStateFlow(readAutoDelete())
    /** Chats with their own auto-delete choice, instead of the one in Settings. */
    val autoDelete: StateFlow<Map<Long, AutoDelete>> = _autoDelete.asStateFlow()



    private val _bubbleColors = MutableStateFlow(readBubbleColors())
    /** Chats with a bubble colour of their own, instead of the one in Settings. */
    val bubbleColors: StateFlow<Map<Long, BubbleColor>> = _bubbleColors.asStateFlow()

    /** [color] null: follow Settings. */
    fun setBubbleColor(threadId: Long, color: BubbleColor?) {
        val next = if (color == null) _bubbleColors.value - threadId else _bubbleColors.value + (threadId to color)
        if (next == _bubbleColors.value || refused()) return
        _bubbleColors.value = next
        prefs.edit().putString(K_BUBBLE_COLORS, next.entries.joinToString(",") { "${it.key}:${it.value.name}" }).apply()
    }

    private fun readBubbleColors(): Map<Long, BubbleColor> =
        prefs.getString(K_BUBBLE_COLORS, null).orEmpty().split(',').mapNotNull { entry ->
            val id = entry.substringBefore(':').toLongOrNull() ?: return@mapNotNull null
            val color = BubbleColor.entries.firstOrNull { it.name == entry.substringAfter(':') } ?: return@mapNotNull null
            id to color
        }.toMap()

    private val _starred = MutableStateFlow(readStars())
    /** Starred messages. Only which messages they are is kept here; the messages stay in Android's message store. */
    val starred: StateFlow<Set<Star>> = _starred.asStateFlow()

    fun isStarred(message: com.vknxworks.textctrl.sms.Message): Boolean = Star.of(message) in _starred.value

    fun setStarred(messages: Collection<com.vknxworks.textctrl.sms.Message>, on: Boolean) {
        val stars = messages.map { Star.of(it) }.toSet()
        writeStars(if (on) _starred.value + stars else _starred.value - stars)
    }

    /** A message is gone (deleted): so is its star. */
    fun dropStars(stars: Collection<Star>) {
        if (stars.isNotEmpty()) writeStars(_starred.value - stars.toSet())
    }

    private fun writeStars(next: Set<Star>) {
        if (next == _starred.value || refused()) return
        _starred.value = next
        prefs.edit().putStringSet(K_STARRED, next.map { it.encode() }.toSet()).apply()
    }

    private fun readStars(): Set<Star> =
        prefs.getStringSet(K_STARRED, emptySet()).orEmpty().mapNotNull { Star.decode(it) }.toSet()

    private val _spam = MutableStateFlow(readSet(K_SPAM))
    /** Chats in the Spam folder: kept out of Chats, Archived and Search, and never notified. */
    val spam: StateFlow<Set<Long>> = _spam.asStateFlow()

    private val _notSpam = MutableStateFlow(readSet(K_NOT_SPAM))

    fun isSpam(threadId: Long) = threadId in _spam.value

    /** A chat you moved out of Spam (or never want there): filters leave it alone from then on. */
    fun isNotSpam(threadId: Long) = threadId in _notSpam.value

    /** Moves a chat into the Spam folder (or out of it again, which also trusts it from then on). */
    fun setSpam(threadId: Long, on: Boolean) {
        if (refused()) return
        toggle(K_SPAM, _spam, threadId, on)
        toggle(K_NOT_SPAM, _notSpam, threadId, !on)
    }

    /** A filter put a new message's chat into Spam. Chats you rescued from Spam aren't touched. */
    fun markSpamByFilter(threadId: Long) {
        if (!prefs.unreadable && !isNotSpam(threadId)) toggle(K_SPAM, _spam, threadId, true)
    }

    fun setPinned(threadId: Long, on: Boolean) = toggle(K_PINNED, _pinned, threadId, on)
    fun setArchived(threadId: Long, on: Boolean) = toggle(K_ARCHIVED, _archived, threadId, on)
    fun setMuted(threadId: Long, on: Boolean) = toggle(K_MUTED, _muted, threadId, on)

    fun isMuted(threadId: Long) = threadId in _muted.value

    fun setHidden(threadId: Long, on: Boolean) {
        ensureHidden()
        synchronized(hiddenLock) {
            val next = if (on) _hidden.value + threadId else _hidden.value - threadId
            if (next == _hidden.value) return
            _hidden.value = next
            // An empty set is written too: "none", which is something else than nothing there.
            hiddenUnsaved = !hiddenKept.save(next)
            if (hiddenUnsaved) hiddenLater.start()
            tellHidden()
        }
    }

    /** Whether this chat is hidden, or may be ([hiddenUnknown]). */
    fun isHidden(threadId: Long): Boolean {
        ensureHidden()
        return threadId in _hidden.value || _hiddenUnreadable.value
    }

    /** [mode] null: follow Settings. */
    fun setAutoDelete(threadId: Long, mode: AutoDelete?) {
        val next = if (mode == null) _autoDelete.value - threadId else _autoDelete.value + (threadId to mode)
        if (next == _autoDelete.value || refused()) return
        _autoDelete.value = next
        prefs.edit().putString(K_AUTO_DELETE, next.entries.joinToString(",") { "${it.key}:${it.value.name}" }).apply()
    }

    private fun readAutoDelete(): Map<Long, AutoDelete> =
        prefs.getString(K_AUTO_DELETE, null).orEmpty().split(',').mapNotNull { entry ->
            val id = entry.substringBefore(':').toLongOrNull() ?: return@mapNotNull null
            val mode = AutoDelete.entries.firstOrNull { it.name == entry.substringAfter(':') } ?: return@mapNotNull null
            id to mode
        }.toMap()

    /** A new message brings an archived chat back, like in other messaging apps. */
    fun unarchive(threadId: Long) {
        if (threadId in _archived.value) setArchived(threadId, false)
    }

    /** Forgets everything about a deleted chat. */
    fun forget(threadId: Long) {
        setPinned(threadId, false)
        setArchived(threadId, false)
        setMuted(threadId, false)
        setHidden(threadId, false)
        setAutoDelete(threadId, null)
        setBubbleColor(threadId, null)
        writeStars(_starred.value.filterNot { it.threadId == threadId }.toSet())
        toggle(K_SPAM, _spam, threadId, false)
        toggle(K_NOT_SPAM, _notSpam, threadId, false)
        discardDraft(threadId)
    }

    // ---------------------------------------------------------------- drafts

    // The data key that seals drafts while the app lock is off. It is fetched off the main thread
    // ([prepareDrafts]); everything else only uses it once it is in memory.
    private val draftKeys by lazy { DataKeyStore(appContext.filesDir, KeystoreWrapper(DATA_KEY_ALIAS)) }
    @Volatile private var draftKey: ByteArray? = null
    @Volatile private var olderDraftKeys: List<ByteArray> = emptyList()
    private val draftKeyTried = MutableStateFlow(false)

    private val draftBox = Drafts(
        object : DraftSlots {
            override fun read(name: String): String? = prefs.getString(name, null)
            override fun ids(): Set<Long> = _drafts.value
            override fun write(puts: Map<String, String>, removes: Set<String>, ids: Set<Long>, now: Boolean): Boolean {
                val edit = prefs.edit()
                for (name in removes) edit.remove(name)
                for ((name, value) in puts) edit.putString(name, value)
                setIds(K_DRAFTS, _drafts, ids, edit)
                if (now) return edit.commit()
                edit.apply()
                return true
            }
        },
        object : PinLayer {
            override val enabled: Boolean get() = vault.enabled
            override val isOpen: Boolean get() = vault.isOpen
            override fun isSealed(value: String): Boolean = LockVault.isSealed(value)
            override fun seal(plain: String): String? = vault.seal(plain)
            override fun open(sealed: String): String? = vault.open(sealed)
        },
        { olderDraftKeys },
        { draftKey },
    )

    /**
     * Gets the data key ready (made at the first start) and seals the drafts that are still ordinary text. A key the
     * phone really lost makes way for a new one and is kept; drafts sealed with it stay where they are. When the secure
     * storage only doesn't answer, it is asked again, further and further apart; new drafts wait in memory meanwhile.
     * Slow: it asks the phone's secure hardware. Never on the main thread. Never throws.
     */
    suspend fun prepareDrafts() {
        retryDraftKey()
        draftKeyTried.value = true
        for (pause in listOf(300L, 1_000L, 4_000L, 15_000L, 60_000L, 300_000L)) {
            if (draftKey != null) break
            delay(pause)
            retryDraftKey()
        }
    }

    /** Asks the secure hardware for the data key again, after it couldn't be had. Slow; never on the main thread. */
    fun retryDraftKey() {
        try {
            draftKeys.reset()
            draftKey = draftKeys.keyForNew()
            olderDraftKeys = draftKeys.older()
            draftBox.sealOrdinary()
        } catch (e: Throwable) {
        }
    }

    /** Returns once [prepareDrafts] has finished, with or without a key. */
    suspend fun awaitDraftKey() {
        draftKeyTried.first { it }
    }

    private val heldDrafts = HeldDrafts()

    /** The draft for [threadId], or "" (also while locked, or when it can't be opened right now). */
    fun draft(threadId: Long): String = heldDrafts.read(threadId) ?: draftBox.read(threadId)

    /** Keeps [text] as the chat's draft; blank removes it. A draft that couldn't be opened is never removed here. */
    fun saveDraft(threadId: Long, text: String) {
        if (prefs.unreadable) heldDrafts.hold(threadId, text) else draftBox.save(threadId, heldDrafts.withOlder(threadId, text))
    }

    /** The chat is being deleted: its draft goes too, also one that couldn't be opened. */
    fun discardDraft(threadId: Long) {
        heldDrafts.discard(threadId)
        draftBox.discard(threadId)
    }

    /** The chat has a draft its text field hasn't shown: it couldn't be opened, or was set aside for a newer one. */
    fun draftNeedsRecovery(threadId: Long): Boolean = draftBox.needsRecovery(threadId)

    /** The text of such drafts that can be opened now, or "". */
    fun recoverDraft(threadId: Long): String = draftBox.recover(threadId)

    /** The app lock went on: encrypt every draft with its key. */
    fun sealDrafts() = draftBox.sealForPin()

    /** The app lock goes off (while unlocked): drafts leave its key for the data key, then [lockOff]. False: not possible now, the lock is still on. */
    fun unsealDrafts(lockOff: () -> Unit): Boolean {
        if (draftKey == null) retryDraftKey()
        // They can't be read, so nobody knows whether one is sealed.
        return !prefs.unreadable && draftBox.openFromPin(lockOff)
    }

    /** The PIN was reset: drafts encrypted with the old key can't be read any more. */
    fun dropSealedDrafts() = draftBox.dropPinSealed()

    // ---------------------------------------------------------------- helpers

    private fun readSet(key: String): Set<Long> =
        prefs.getStringSet(key, emptySet()).orEmpty().mapNotNull { it.toLongOrNull() }.toSet()

    private fun toggle(key: String, flow: MutableStateFlow<Set<Long>>, id: Long, on: Boolean) {
        val next = if (on) flow.value + id else flow.value - id
        if (next == flow.value || refused()) return
        val edit = prefs.edit()
        setIds(key, flow, next, edit)
        edit.apply()
    }

    private fun setIds(key: String, flow: MutableStateFlow<Set<Long>>, ids: Set<Long>, edit: android.content.SharedPreferences.Editor) {
        edit.putStringSet(key, ids.map { it.toString() }.toSet())
        flow.value = ids
    }

    private companion object {
        const val K_PINNED = "pinned"
        const val K_ARCHIVED = "archived"
        const val K_MUTED = "muted"
        const val K_DRAFTS = "draft_ids"
        const val DATA_KEY_ALIAS = "textctrl_data_at_rest"
        const val K_HIDDEN = "hidden_enc"
        const val K_SHOW_ALL = "show_all_chats"
        const val K_AUTO_DELETE = "auto_delete"
        const val K_BUBBLE_COLORS = "bubble_colors"
        const val K_STARRED = "starred"
        const val K_SPAM = "spam"
        const val K_NOT_SPAM = "not_spam"
    }
}
