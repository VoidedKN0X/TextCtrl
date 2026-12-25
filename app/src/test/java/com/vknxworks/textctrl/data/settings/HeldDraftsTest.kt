package com.vknxworks.textctrl.data.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HeldDraftsTest {
    private val phone = hashMapOf(1L to "from before")
    private val held = HeldDrafts()
    private fun release() = held.release({ phone[it].orEmpty() }, { id, t -> phone[id] = t })

    @Test fun bothDraftsOfAChatStay() {
        held.hold(1, "new"); held.hold(2, "other"); held.hold(3, "gone"); held.hold(3, " ")
        assertEquals("new", held.read(1))
        release()
        assertEquals(mapOf(1L to "from before\nnew", 2L to "other"), phone.toMap())
        // The chat is still open with only the new text: what it saves next doesn't drop the older one either.
        assertEquals("from before\nnew, longer", held.withOlder(1, "new, longer"))
        assertEquals("from before", held.withOlder(1, ""))
        // Opened again, the text field shows both, so from then on its text counts.
        assertNull(held.read(1))
        assertEquals("", held.withOlder(1, ""))
    }

    @Test fun aDeletedChatHasNoDraft() {
        held.hold(1, "new")
        held.discard(1)
        release()
        assertEquals("from before", phone[1L])
    }
}
