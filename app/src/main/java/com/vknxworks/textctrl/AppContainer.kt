package com.vknxworks.textctrl

import android.app.role.RoleManager
import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.vknxworks.textctrl.data.backup.Backup
import com.vknxworks.textctrl.data.backup.XmlTransfer
import com.vknxworks.textctrl.data.files.CacheFiles
import com.vknxworks.textctrl.data.filters.Filters
import com.vknxworks.textctrl.data.filters.RuleFiles
import com.vknxworks.textctrl.data.lock.LockReset
import com.vknxworks.textctrl.data.lock.LockStillOnException
import com.vknxworks.textctrl.data.lock.LockVault
import com.vknxworks.textctrl.data.schedule.Cleaner
import com.vknxworks.textctrl.data.schedule.Scheduler
import com.vknxworks.textctrl.data.settings.AutoDelete
import com.vknxworks.textctrl.data.settings.ChatPrefs
import com.vknxworks.textctrl.data.settings.SettingsRepository
import com.vknxworks.textctrl.data.settings.SnippetStore
import com.vknxworks.textctrl.notify.Notifier
import com.vknxworks.textctrl.sms.Blocklist
import com.vknxworks.textctrl.sms.Contacts
import com.vknxworks.textctrl.sms.MessageStore
import com.vknxworks.textctrl.sms.Messenger
import com.vknxworks.textctrl.sms.Sims
import com.vknxworks.textctrl.ui.lock.AppLock
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Something another app, a notification or a shortcut asked the app to open. */
sealed interface PendingAction {
    data class OpenChat(val threadId: Long) : PendingAction
    data object NewChat : PendingAction
    /** The Spam folder, from the summary notification of filtered messages. */
    data object OpenSpam : PendingAction
    /** The scheduled messages, from the notification that they can't be opened. */
    data object OpenScheduled : PendingAction
    /** Write to [recipients] (or pick them first, when empty), with some text and files ready. [threadId]: for that chat. */
    data class Compose(val recipients: List<String>, val text: String, val attachments: List<Uri>, val threadId: Long? = null) : PendingAction
}

/** Manual dependency container; one per process. */
class AppContainer(val context: Context) {
    /**
     * Work that outlives a screen. A failure in one job never takes the app down (that would also stop
     * an incoming text from being stored); each job handles its own expected errors.
     */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default + CoroutineExceptionHandler { _, _ -> })

    val settings = SettingsRepository(context, appScope)

    /** The app lock's PIN, fingerprint key and the key that encrypts drafts while locked. */
    val vault = LockVault(context, "textctrl")
    val chats = ChatPrefs(context, vault)
    /** Your signature and quick-reply templates. */
    val snippets = SnippetStore(context)
    val store = MessageStore(context)
    val contacts = Contacts(context)
    val sims = Sims(context)
    val blocklist = Blocklist(context)
    val filters = Filters(context, store, contacts, chats, blocklist)
    val ruleFiles by lazy { RuleFiles(context, filters, blocklist) }
    val notifier = Notifier(context, store, contacts, settings, chats, vault, filters)
    val messenger = Messenger(context, store, sims, settings, chats, notifier, filters)
    val scheduler = Scheduler(context, appScope, messenger, notifier)
    val cleaner = Cleaner(context, store, settings, chats)
    // Only needed on their own settings screens, so they are made the first time one opens.
    val backup by lazy { Backup(context, store, sims) }
    val xmlTransfer by lazy { XmlTransfer(context, store, sims, contacts) }

    /** The hidden chats' own PIN, separate from the app lock. */
    val hiddenVault = LockVault(context, "textctrl_hidden", "hidden_chats_vault")

    /** The hidden chats are showing (their PIN was entered). Closes when you leave the app. */
    var hiddenOpen by mutableStateOf(false)

    /** A chat to hide once the hidden chats' PIN is set up (chosen before there was one). */
    var pendingHide: Long? = null

    fun closeHidden() {
        hiddenOpen = false
        hiddenVault.close()
    }

    /** Set by MainActivity for notifications, shares and "text this number"; the main screen consumes it. */
    val pendingAction = MutableStateFlow<PendingAction?>(null)

    /** Text and files to put in the next chat that opens (a share, "text this number", Forward). */
    val composeDraft = MutableStateFlow<PendingAction.Compose?>(null)

    private val appPrefs = context.getSharedPreferences("app", Context.MODE_PRIVATE)

    /** The first-start screens (SMS app, then permissions) are done. */
    var setupDone by mutableStateOf(appPrefs.getBoolean("setup_done", false))
        private set

    fun finishSetup() {
        appPrefs.edit().putBoolean("setup_done", true).apply()
        setupDone = true
    }

    /** "Don't show this in Chats": the notice stays on the screens it is about. Forgotten once everything opens again. */
    var unreadableNoticeHidden by mutableStateOf(appPrefs.getBoolean("unreadable_notice_off", false))
        private set

    fun hideUnreadableNotice(on: Boolean = true) {
        if (on == unreadableNoticeHidden) return
        appPrefs.edit().putBoolean("unreadable_notice_off", on).apply()
        unreadableNoticeHidden = on
    }

    /** TextCtrl is the phone's SMS app. Checked again whenever the app comes back on screen. */
    var isDefaultSmsApp by mutableStateOf(checkDefault())
        private set

    fun refreshDefault() {
        isDefaultSmsApp = checkDefault()
    }

    private fun checkDefault(): Boolean = runCatching {
        context.getSystemService(RoleManager::class.java)?.isRoleHeld(RoleManager.ROLE_SMS) == true
    }.getOrDefault(false)

    /** Turns the app lock on: the PIN encrypts drafts from now on, and conversation shortcuts go. */
    suspend fun enableLock(pin: String) {
        // Unlocked first, so the lock screen doesn't flash up while the PIN is being saved.
        AppLock.markUnlocked()
        withContext(Dispatchers.Default) { vault.setUp(pin) }
        chats.sealDrafts()
        notifier.removeAllShortcuts()
    }

    /**
     * Turns the app lock off (after the PIN was confirmed): drafts are encrypted with the app's own key from then on. Throws,
     * still on, when that isn't possible now: they would be lost with the lock.
     */
    suspend fun disableLock() = withContext(Dispatchers.IO) {
        try {
            if (!chats.unsealDrafts(vault::disable)) throw LockStillOnException()
        } catch (e: Exception) {
            // Still on: what was opened is sealed again at once, or at the next unlock.
            runCatching { chats.sealDrafts() }
            throw e
        }
    }

    /**
     * "Forgot PIN?", after the screen lock linked to the app lock was entered (without it the lock screen only
     * offers to erase everything): turns the app lock off.
     * Drafts encrypted with the forgotten PIN can't be read any more and are removed.
     * With [LockReset.ERASE], Android clears all of it. Runs to the end, also when the screen goes ([LockReset]).
     */
    fun resetLock(what: String) {
        appScope.launch {
            val ok = LockReset.run(vault, what, { LockReset.eraseApp(context) }) {
                withContext(Dispatchers.IO) { chats.dropSealedDrafts() }
            }
            if (!ok) LockReset.tellFailed(context) else if (what != LockReset.ERASE) AppLock.markUnlocked()
        }
    }

    /** At the start: a reset that was cut off goes on where it was, before anything is shown. */
    fun finishReset() {
        vault.unfinishedReset?.let(::resetLock)
        hiddenVault.unfinishedReset?.let(::resetHidden)
    }

    /**
     * Filters, hidden chats, templates: what the phone's secure storage couldn't open at the start is tried again a few
     * times, further and further apart. The scheduled messages do this themselves ([Scheduler.restore]).
     */
    fun retryUnreadable() {
        appScope.launch(Dispatchers.IO) {
            for (pause in listOf(1_000L, 4_000L, 15_000L, 60_000L, 300_000L, 1_800_000L)) {
                delay(pause)
                if (reloadUnreadable()) break
            }
        }
    }

    /** One more try for everything that can't be opened ("Try again"). True when nothing is left that can't. */
    fun reloadUnreadable(): Boolean = listOf(scheduler.reload(), filters.reload(), chats.reloadHidden(), snippets.reload()).all { it }
        .also { if (it) hideUnreadableNotice(false) }

    /**
     * Your own choice when nothing kept about chats can be read: begins again without it. Automatic deletion goes off first:
     * which messages are starred, and which chats you never wanted cleaned up, isn't known any more.
     */
    suspend fun startChatsNew(): Boolean =
        settings.update { it.copy(autoDelete = AutoDelete.NEVER, deleteCodes = false) } && withContext(Dispatchers.IO) { chats.startNew() }

    /** The same for the hidden chats' own PIN: they go back to Chats, or everything TextCtrl keeps is erased. */
    fun resetHidden(what: String) {
        appScope.launch {
            val ok = LockReset.run(hiddenVault, what, { LockReset.eraseApp(context) }) {
                withContext(Dispatchers.Main) { check(chats.unhideAll()) { "the hidden chats are still saved" } }
            }
            if (!ok) LockReset.tellFailed(context) else if (what != LockReset.ERASE) withContext(Dispatchers.Main) { closeHidden() }
        }
    }

    /** Locked: wipe the key from memory. */
    fun onLocked() {
        vault.close()
        // Attachments opened in other apps (and other short-lived copies) don't wait for the next start.
        appScope.launch(Dispatchers.IO) { CacheFiles.clearLeftovers(context) }
    }

    fun onUnlocked() {
        AppLock.markUnlocked()
    }
}

val Context.container: AppContainer
    get() = (applicationContext as TextCtrlApp).container
