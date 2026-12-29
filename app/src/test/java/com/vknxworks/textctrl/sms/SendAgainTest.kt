package com.vknxworks.textctrl.sms

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

/** The text of a failed message is there at every moment, and a second tap doesn't send it twice. */
class SendAgainTest {
    private val phone = mutableListOf("old")
    private val seen = mutableListOf<List<String>>()

    private fun save(): String = "new".also { phone += it; seen += phone.toList() }
    private fun take(): Boolean = phone.remove("old").also { seen += phone.toList() }
    private fun undo(n: String) { phone.remove(n); seen += phone.toList() }

    @Test fun savedBeforeTheOldOneGoes() {
        assertEquals("new", sendAgain(::save, ::take, ::undo))
        assertEquals(listOf(listOf("old", "new"), listOf("new")), seen)
    }

    @Test fun notSavedLeavesTheOldOne() {
        assertThrows(SendException::class.java) { sendAgain<String>({ throw SendException("full") }, ::take, ::undo) }
        assertEquals(listOf("old"), phone)
    }

    @Test fun notTakenAwayLeavesOnlyTheOldOne() {
        assertThrows(IllegalStateException::class.java) { sendAgain(::save, { error("no") }, ::undo) }
        assertEquals(listOf("old"), phone)
    }

    @Test fun aSecondTapSendsNothing() {
        assertEquals("new", sendAgain(::save, ::take, ::undo))
        assertNull(sendAgain({ "second".also { phone += it } }, ::take, ::undo))
        assertEquals(listOf("new"), phone)
    }
}
