package com.vknxworks.textctrl.data.schedule

import com.vknxworks.textctrl.data.crypto.Kept

/**
 * The list of messages waiting to go out, and what happens to it when it can't be opened. Messages waiting for a time
 * you chose ([waiting]) and those in the undo-send window ([undo]) are kept apart, so sending an ordinary message never
 * touches the first.
 *
 * - What can't be opened is kept ([Kept]) and tried again; what opens later joins the list.
 * - Once you were told that messages couldn't be opened ([told]), one whose time has passed is never sent by itself any
 *   more: you may have sent it yourself. It comes back as [Scheduled.missed].
 * - A message leaves the saved list before it is sent, so none goes out twice. If the list can't be written (or is
 *   partly unreadable) just then, its number is kept apart ([saveGone]) until the list is right again.
 */
class ScheduleBook(
    private val waiting: Kept<List<Scheduled>>,
    private val undo: Kept<List<Scheduled>>,
    told: Boolean,
    private val saveTold: (Boolean) -> Unit,
    gone: Set<Long> = emptySet(),
    private val saveGone: (Set<Long>) -> Unit = {},
) {
    var items: List<Scheduled> = emptyList()
        private set

    var told: Boolean = told
        private set

    /** Taken off the list, in this run or while the file couldn't be written: never comes back. */
    private val gone = HashSet(gone)

    /** [gone] is also on the phone. */
    private var goneSaved = gone.isNotEmpty()

    /** Some messages can't be opened. */
    val unreadable: Boolean get() = waiting.anyUnreadable || undo.anyUnreadable

    /** Reads the list, or tries again what couldn't be opened. */
    @Synchronized
    fun load(now: Long) {
        val a = waiting.load()
        val b = undo.load()
        val have = items.map { it.id }.toSet() + gone
        fun List<Scheduled>.fresh() = distinctBy { it.id }.filter { it.id !in have }
            .map { if (told && it.at <= now) it.copy(missed = true) else it }

        val main = (a.now.orEmpty() + b.now.orEmpty()).fresh()
        items = (items + main).sortedBy { it.at }
        // Up to 0.18.5 messages in the undo window were in the first list.
        if (main.any { it.missed } || a.now.orEmpty().any { it.undo }) saveAll(items)

        val older = (a.older.values + b.older.values).flatten().fresh().filter { o -> main.none { it.id == o.id } }
        if (a.older.isNotEmpty() || b.older.isNotEmpty()) {
            val all = (items + older).sortedBy { it.at }
            // Only once they're saved with the rest: a message that is on the list is also in the file.
            if (saveAll(all)) {
                items = all
                a.older.keys.forEach { waiting.forgetAside(it) }
                b.older.keys.forEach { undo.forgetAside(it) }
            }
        }
        if (told && !unreadable) tell(false)
        if (goneSaved && !unreadable && saveAll(items)) {
            goneSaved = false
            saveGone(emptySet())
        }
    }

    /** False when it couldn't be saved; then it isn't on the list. */
    @Synchronized
    fun add(item: Scheduled): Boolean {
        val next = (items + item).sortedBy { it.at }
        if (!save(next, item.undo)) return false
        items = next
        return true
    }

    @Synchronized
    fun take(id: Long): Scheduled? {
        val item = items.firstOrNull { it.id == id } ?: return null
        items = items - item
        gone += id
        if (!save(items, item.undo) || unreadable) {
            goneSaved = true
            saveGone(gone.toSet())
        }
        return item
    }

    /** The user knows that messages can't be opened and weren't sent. True when that is new. */
    @Synchronized
    fun tell(): Boolean = (!told).also { if (it) tell(true) }

    private fun tell(on: Boolean) {
        told = on
        saveTold(on)
    }

    private fun saveAll(list: List<Scheduled>): Boolean = save(list, true) && save(list, false)

    private fun save(list: List<Scheduled>, undoOnes: Boolean): Boolean =
        (if (undoOnes) undo else waiting).save(list.filter { it.undo == undoOnes }.ifEmpty { null })
}
