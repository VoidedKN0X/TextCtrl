package com.vknxworks.textctrl.sms

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** The text of a failed message is there at every moment, and a second tap doesn't send it twice. */
class SendAgainTest {
    private val phone = mutableListOf("old")
    private val seen = mutableListOf<List<String>>()

    private fun save(): String = "new".also { phone += it; seen += phone.toList() }
    private fun take(): Boolean = phone.remove("old").also { seen += phone.toList() }
    private fun there(): Boolean? = "old" in phone
    private fun undo(n: String) { phone.remove(n); seen += phone.toList() }

    @Test fun savedBeforeTheOldOneGoes() {
        assertEquals("new", sendAgain(::save, ::take, ::there, ::undo))
        assertEquals(listOf(listOf("old", "new"), listOf("new")), seen)
    }

    @Test fun notSavedLeavesTheOldOne() {
        assertThrows(SendException::class.java) { sendAgain<String>({ throw SendException("full") }, ::take, ::there, ::undo) }
        assertEquals(listOf("old"), phone)
    }

    @Test fun notTakenAwayLeavesOnlyTheOldOne() {
        assertThrows(IllegalStateException::class.java) { sendAgain(::save, { error("no") }, ::there, ::undo) }
        assertEquals(listOf("old"), phone)
    }

    @Test fun aSecondTapSendsNothing() {
        assertEquals("new", sendAgain(::save, ::take, ::there, ::undo))
        assertNull(sendAgain({ "second".also { phone += it } }, ::take, ::there, ::undo))
        assertEquals(listOf("new"), phone)
    }

    @Test fun anErrorAfterTheDeleteKeepsTheNewOne() {
        assertThrows(IllegalStateException::class.java) { sendAgain(::save, { take(); error("later") }, ::there, ::undo) }
        assertEquals(listOf("new"), phone)
    }

    @Test fun whenItCantBeToldBothStay() {
        assertThrows(IllegalStateException::class.java) { sendAgain(::save, { error("no") }, { null }, ::undo) }
        assertEquals(listOf("old", "new"), phone)
        phone.remove("new")
        assertThrows(IllegalStateException::class.java) { sendAgain(::save, { error("no") }, { throw SecurityException() }, ::undo) }
        assertEquals(listOf("old", "new"), phone)
    }

    @Test fun cancelledRightAfterTheDeleteItStillGoesToTheEnd() = runBlocking {
        val sent = mutableListOf<String>()
        val chat = launch(Dispatchers.Default) {
            val me = coroutineContext[Job]!!
            toTheEnd {
                val new = sendAgain(::save, { take().also { me.cancel() } }, ::there, ::undo)
                yield()   // a place where a cancelled one would stop
                sent += new!!
            }
        }
        chat.join()
        assertTrue(chat.isCancelled)
        assertEquals(listOf("new"), phone)
        assertEquals(listOf("new"), sent)
    }
}
