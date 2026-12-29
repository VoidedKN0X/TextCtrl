package com.vknxworks.textctrl.sms

/**
 * A failed message that is sent again, as a new one: [save] keeps the new one, marked as not sent, then [take] takes the
 * old one away. Only what this returns may go out. Ended in between, both stay, marked as not sent, and none of them
 * goes out by itself: a double entry is better than lost text.
 *
 * [take]: false when the old one wasn't there any more (a second tap on "Retry"). Then, and when it couldn't be taken
 * away, the new one goes again ([undo]) and nothing may be sent: null, or the exception.
 */
internal inline fun <T : Any> sendAgain(save: () -> T, take: () -> Boolean, undo: (T) -> Unit): T? {
    val new = save()
    val taken = try {
        take()
    } catch (e: Throwable) {
        undo(new)
        throw e
    }
    if (!taken) undo(new)
    return new.takeIf { taken }
}
