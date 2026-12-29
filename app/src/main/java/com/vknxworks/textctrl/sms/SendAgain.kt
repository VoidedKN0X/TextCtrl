package com.vknxworks.textctrl.sms

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/** From saving to handing over: closing the chat right after the tap doesn't cut it off halfway. */
internal suspend fun <T> toTheEnd(block: suspend CoroutineScope.() -> T): T = withContext(NonCancellable + Dispatchers.IO, block)

/**
 * A failed message that is sent again, as a new one: [save] keeps the new one, marked as not sent, then [take] takes the
 * old one away. Only what this returns may go out. Ended in between, both stay, marked as not sent, and none of them
 * goes out by itself: a double entry is better than lost text.
 *
 * [take]: false when the old one wasn't there any more (a second tap on "Retry"); then the new one goes again ([undo])
 * and nothing may be sent: null. When it throws, nothing may be sent either, and the new one only goes when the old
 * one is certainly still there ([there]; null: can't be told).
 */
internal inline fun <T : Any> sendAgain(save: () -> T, take: () -> Boolean, there: () -> Boolean?, undo: (T) -> Unit): T? {
    val new = save()
    val taken = try {
        take()
    } catch (e: Throwable) {
        if (runCatching { there() }.getOrNull() == true) undo(new)
        throw e
    }
    if (!taken) undo(new)
    return new.takeIf { taken }
}
