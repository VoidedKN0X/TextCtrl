package com.vknxworks.textctrl.data.schedule

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.vknxworks.textctrl.R
import com.vknxworks.textctrl.container
import com.vknxworks.textctrl.data.crypto.Kept
import com.vknxworks.textctrl.data.crypto.KeptFile
import com.vknxworks.textctrl.data.crypto.KeystoreCrypto
import com.vknxworks.textctrl.data.lock.TwicePrefs
import com.vknxworks.textctrl.notify.Notifier
import com.vknxworks.textctrl.sms.Attachment
import com.vknxworks.textctrl.sms.Messenger
import com.vknxworks.textctrl.sms.SendException
import com.vknxworks.textctrl.str
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.security.SecureRandom

/** A file waiting in TextCtrl's own storage to go out with a scheduled message. */
@Serializable
data class StoredFile(val path: String, val mime: String, val name: String)

/** A message that goes out later: at a time you chose, or after the undo-send window. */
@Serializable
data class Scheduled(
    val id: Long,
    val threadId: Long,
    val addresses: List<String>,
    val text: String,
    val files: List<StoredFile> = emptyList(),
    /** Milliseconds since 1970. */
    val at: Long,
    val subId: Int,
    /** Just sent, waiting out the undo window (rather than scheduled for later). */
    val undo: Boolean = false,
    /** Its time passed while the list couldn't be opened: only sent when you say so. */
    val missed: Boolean = false,
)

/**
 * Messages that go out later. They're kept encrypted with a key in the phone's secure hardware (not the
 * app lock's PIN: they must go out while the app is locked), with their attachments copied into TextCtrl's
 * private storage, and an exact alarm wakes TextCtrl to send each one, also after a restart.
 *
 * When the list can't be opened, nothing of it is deleted or taken for "none" ([ScheduleBook]): it is tried again, and
 * if that doesn't help, a notification and the app say that those messages aren't sent.
 */
class Scheduler(
    private val context: Context,
    private val scope: CoroutineScope,
    private val messenger: Messenger,
    private val notifier: Notifier,
) {
    private val filesDir = File(context.filesDir, "scheduled")
    private val json = Json { ignoreUnknownKeys = true }
    private val random = SecureRandom()
    private val prefs = TwicePrefs.of(context, "schedule")
    private val book = ScheduleBook(
        kept("scheduled.enc"),
        kept("undo.enc"),
        told = prefs.getBoolean(K_TOLD, false),
        saveTold = { prefs.edit().putBoolean(K_TOLD, it).commit() },
        gone = prefs.getStringSet(K_GONE, null).orEmpty().mapNotNull { it.toLongOrNull() }.toSet(),
        saveGone = { ids -> prefs.edit().putStringSet(K_GONE, ids.map { it.toString() }.toSet()).commit() },
    ).apply { load(System.currentTimeMillis()) }

    private fun kept(name: String): Kept<List<Scheduled>> {
        val list = ListSerializer(Scheduled.serializer())
        return Kept(KeptFile(File(context.filesDir, name)), KeystoreCrypto, { json.encodeToString(list, it) }, { json.decodeFromString(list, it) })
    }

    private val _unreadable = MutableStateFlow(book.unreadable)
    /** Some scheduled messages can't be opened, so they aren't sent. */
    val unreadable: StateFlow<Boolean> = _unreadable.asStateFlow()

    private val _items = MutableStateFlow(book.items)
    /** Everything waiting to go out, soonest first. */
    val items: StateFlow<List<Scheduled>> = _items.asStateFlow()

    /** Saves a message to send at [at] (copying its attachments) and sets an alarm for it. */
    suspend fun add(
        threadId: Long,
        addresses: List<String>,
        text: String,
        attachments: List<Attachment>,
        at: Long,
        subId: Int,
        undo: Boolean,
    ): Scheduled = withContext(Dispatchers.IO) {
        val id = (random.nextLong() and Long.MAX_VALUE).coerceAtLeast(1)
        val dir = File(filesDir, id.toString()).apply { mkdirs() }
        // A file that can't fit in a picture message is refused before anything is copied.
        attachments.firstOrNull { messenger.tooBig(it, subId) }?.let {
            dir.deleteRecursively()
            throw SendException(str(R.string.send_attachment_too_big, it.name))
        }
        val files = try {
            attachments.mapIndexed { i, a ->
                val safe = a.name.substringAfterLast('/').replace(UNSAFE_NAME, "_").take(60).ifBlank { "file" }
                val target = File(dir, "${i}_$safe")
                // Files that aren't shrunk are copied up to the carrier's limit only (their size may be unknown).
                val limit = messenger.attachmentLimit(a, subId)
                val copied = context.contentResolver.openInputStream(a.uri)?.use { input ->
                    target.outputStream().use { out -> copyAtMost(input, out, limit?.toLong()?.plus(1) ?: Long.MAX_VALUE) }
                } ?: throw java.io.IOException(a.name)
                if (limit != null && copied > limit) throw SendException(str(R.string.send_attachment_too_big, a.name))
                StoredFile(target.path, a.mime, a.name)
            }
        } catch (e: Throwable) {
            dir.deleteRecursively()
            throw e
        }
        val item = Scheduled(id, threadId, addresses, text, files, at, subId, undo)
        if (_unreadable.value) reload()
        if (!book.add(item)) {
            if (!undo) {
                // Not on the list means it wouldn't go out: say so now, while the text is still there.
                dir.deleteRecursively()
                throw SendException(str(R.string.schedule_not_saved))
            }
            // It can't wait safely, so there is no undo this time.
            try {
                messenger.send(addresses, text, attachmentsOf(item), subId)
            } finally {
                dir.deleteRecursively()
            }
            return@withContext item
        }
        publish()
        setAlarm(item)
        if (undo) {
            // The alarm is the backup; while TextCtrl runs, this sends it right on time.
            scope.launch {
                delay((at - System.currentTimeMillis()).coerceAtLeast(0))
                fire(id)
            }
        }
        item
    }

    /** Takes a message off the schedule. With [keepFiles], its attachments stay (to edit it). */
    fun cancel(id: Long, keepFiles: Boolean = false): Scheduled? {
        val removed = take(id) ?: return null
        cancelAlarm(id)
        if (!keepFiles) File(filesDir, id.toString()).deleteRecursively()
        return removed
    }

    /** The attachments of [item], to put back in the text field when editing it. */
    fun attachmentsOf(item: Scheduled): List<Attachment> =
        item.files.map { Attachment(Uri.fromFile(File(it.path)), it.mime, it.name) }

    /** Sends a scheduled message now (its time came, or you tapped Send now). */
    suspend fun fire(id: Long) {
        var item = take(id)
        if (item == null && _unreadable.value) {
            // It may be on the list that can't be opened: a moment later it often can.
            for (pause in listOf(1_000L, 3_000L)) {
                delay(pause)
                if (reload()) break
            }
            item = take(id)
            if (item == null && _unreadable.value) tell()
        }
        if (item == null) return // already sent or cancelled
        cancelAlarm(id)
        try {
            messenger.send(item.addresses, item.text, attachmentsOf(item), item.subId)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            // Couldn't even be stored as a failed message (for example TextCtrl isn't the SMS app): say so.
            notifier.notifyFailed(item.threadId)
        } finally {
            withContext(Dispatchers.IO) { File(filesDir, id.toString()).deleteRecursively() }
        }
    }

    /** After a restart or update: alarms are gone, so set them again, and send what's overdue. */
    fun restore() {
        start(_items.value)
        if (_unreadable.value) scope.launch(Dispatchers.IO) {
            for (pause in FIRST_TRIES) {
                delay(pause)
                if (reload()) return@launch
            }
            tell()
            for (pause in LATER_TRIES) {
                delay(pause)
                if (reload()) return@launch
            }
        }
        // Leftover attachment folders (from edited messages) older than a day. Not while there are messages that can't
        // be opened: nobody can tell which files are theirs.
        scope.launch(Dispatchers.IO) {
            if (_unreadable.value) return@launch
            val now = System.currentTimeMillis()
            val keep = _items.value.map { it.id.toString() }.toSet()
            filesDir.listFiles()?.filter { it.name !in keep && now - it.lastModified() > 24 * 3_600_000L }?.forEach { it.deleteRecursively() }
        }
    }

    /** Sends what is due and sets an alarm for the rest. One that was missed waits for you. */
    private fun start(list: List<Scheduled>) {
        val now = System.currentTimeMillis()
        for (item in list) {
            if (item.missed) continue
            if (item.at <= now) scope.launch { fire(item.id) } else setAlarm(item)
        }
    }

    private fun take(id: Long): Scheduled? = book.take(id).also { publish() }

    @Synchronized
    private fun publish() {
        _items.value = book.items
        _unreadable.value = book.unreadable
    }

    /** Tries again to open what couldn't be opened. True when nothing is left that can't. Slow: off the main thread. */
    fun reload(): Boolean {
        val fresh = synchronized(this) {
            if (!book.unreadable) return true
            val had = book.items.map { it.id }.toSet()
            book.load(System.currentTimeMillis())
            publish()
            book.items.filter { it.id !in had }
        }
        start(fresh)
        if (!_unreadable.value) notifier.cancelUnreadable()
        return !_unreadable.value
    }

    /** Says, once, that there are messages that can't be opened and aren't sent. */
    private fun tell() {
        if (book.tell()) notifier.notifyUnreadable()
    }

    // ---------------------------------------------------------------- alarms

    private val alarms get() = context.getSystemService(AlarmManager::class.java)

    private fun alarmIntent(id: Long): PendingIntent = PendingIntent.getBroadcast(
        context, 0,
        Intent(context, ScheduleReceiver::class.java)
            .setAction(ACTION_FIRE)
            .setData(Uri.parse("textctrl://scheduled/$id"))
            .putExtra(EXTRA_ID, id),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun setAlarm(item: Scheduled) {
        val am = alarms ?: return
        val pi = alarmIntent(item.id)
        runCatching {
            if (am.canScheduleExactAlarms()) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, item.at, pi)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, item.at, pi)
        }
    }

    private fun cancelAlarm(id: Long) {
        runCatching { alarms?.cancel(alarmIntent(id)) }
    }

    /** A daily wake-up for auto-delete. Inexact, so Android can fit it in with other work. */
    fun setDailyCleanup(enabled: Boolean) {
        val am = alarms ?: return
        val pi = PendingIntent.getBroadcast(
            context, 1,
            Intent(context, ScheduleReceiver::class.java).setAction(ACTION_CLEANUP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        runCatching {
            if (enabled) am.setInexactRepeating(AlarmManager.RTC, System.currentTimeMillis() + AlarmManager.INTERVAL_HOUR, AlarmManager.INTERVAL_DAY, pi)
            else am.cancel(pi)
        }
    }

    companion object {
        const val ACTION_FIRE = "com.vknxworks.textctrl.SCHEDULED_FIRE"
        const val ACTION_CLEANUP = "com.vknxworks.textctrl.AUTO_DELETE"
        const val EXTRA_ID = "id"
        private const val K_TOLD = "unreadable_told"
        /** Numbers of messages already sent or cancelled that may still be in a list that couldn't be written. */
        private const val K_GONE = "gone"
        private val FIRST_TRIES = listOf(1_000L, 4_000L, 15_000L)
        private val LATER_TRIES = listOf(60_000L, 300_000L, 1_800_000L)
        private val UNSAFE_NAME = Regex("[^A-Za-z0-9._-]")

        /** Copies up to [max] bytes from [input] to [out]; returns how many were copied. */
        internal fun copyAtMost(input: InputStream, out: OutputStream, max: Long): Long {
            val buffer = ByteArray(64 * 1024)
            var total = 0L
            while (total < max) {
                val n = input.read(buffer, 0, minOf(buffer.size.toLong(), max - total).toInt())
                if (n < 0) break
                out.write(buffer, 0, n)
                total += n
            }
            return total
        }
    }
}

/** Wakes TextCtrl to send a scheduled message, or to delete old messages. Not reachable by other apps. */
class ScheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val c = context.container
        val pending = goAsync()
        c.appScope.launch {
            try {
                when (intent.action) {
                    Scheduler.ACTION_FIRE -> intent.getLongExtra(Scheduler.EXTRA_ID, 0L).takeIf { it != 0L }?.let { c.scheduler.fire(it) }
                    Scheduler.ACTION_CLEANUP -> c.cleaner.run()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
            } finally {
                pending.finish()
            }
        }
    }
}

/** After the phone restarts or TextCtrl is updated, Android's alarms are gone: set them again. */
class RestartReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        // Starting the app (TextCtrlApp.onCreate) restores the schedule and the daily clean-up.
        context.container
    }
}
