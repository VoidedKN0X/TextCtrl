package com.vknxworks.textctrl.data.schedule

import com.vknxworks.textctrl.data.crypto.FakeSealer
import com.vknxworks.textctrl.data.crypto.Kept
import com.vknxworks.textctrl.data.crypto.KeptFile
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files

class ScheduleBookTest {
    private lateinit var dir: File
    private val hw = FakeSealer()
    private var told = false
    private var gone = emptySet<Long>()
    private val json = Json { ignoreUnknownKeys = true }
    private val ser = ListSerializer(Scheduled.serializer())
    private val main get() = File(dir, "scheduled.enc")
    private val undo get() = File(dir, "undo.enc")

    @Before fun setUp() { dir = Files.createTempDirectory("book").toFile() }
    @After fun tearDown() { dir.deleteRecursively() }

    private fun kept(f: File) = Kept(KeptFile(f), hw, { json.encodeToString(ser, it) }, { json.decodeFromString(ser, it) })
    private fun book(now: Long = 0) = ScheduleBook(kept(main), kept(undo), told, { told = it }, gone, { gone = it }).apply { load(now) }
    private fun msg(id: Long, at: Long = 100 * id, undo: Boolean = false) = Scheduled(id, 1, listOf("+10000000$id"), "text $id", at = at, subId = 0, undo = undo)
    private fun ids(b: ScheduleBook) = b.items.map { it.id }
    private fun release185(vararg m: Scheduled) = main.writeText(hw.old(json.encodeToString(ser, m.toList())))

    /** What 0.18.5 did: one message through the undo window, and the list was gone. */
    @Test fun anOrdinaryMessageNeverTouchesAListThatCantBeOpened() {
        release185(msg(1), msg(2))
        val before = main.readText()
        for (dead in listOf({ hw.oldDead = true }, { hw.busy = true })) {
            dead()
            val b = book()
            assertTrue(b.unreadable)
            b.add(msg(9, undo = true))
            b.take(9)
            assertEquals(before, main.readText())
            assertFalse(dir.listFiles()!!.any { "unreadable" in it.name })
            hw.oldDead = false; hw.busy = false
        }
        assertEquals(listOf(1L, 2L), ids(book()))
    }

    @Test fun aNewScheduledMessageIsSavedBesideThemAndAllComeBackTogether() {
        release185(msg(1), msg(3))
        hw.oldDead = true
        val b = book()
        assertTrue(b.add(msg(2)))
        assertEquals(listOf(2L), ids(book()))
        assertTrue(book().unreadable)
        hw.oldDead = false
        assertEquals(listOf(1L, 2L, 3L), ids(book()))
        assertEquals("nothing left aside", setOf("scheduled.enc"), dir.list()!!.toSet())
        assertEquals(listOf(1L, 2L, 3L), ids(book()))
    }

    @Test fun whatCantBeSavedIsNotOnTheList() {
        val b = book()
        hw.busy = true
        assertFalse(b.add(msg(1)))
        assertFalse(b.add(msg(2, undo = true)))
        assertEquals(emptyList<Long>(), ids(b))
        hw.busy = false
        assertTrue(b.add(msg(1)))
    }

    @Test fun afterYouWereToldAnOverdueMessageIsNotSentByItself() {
        release185(msg(1, at = 100), msg(2, at = 5000))
        hw.busy = true
        val b = book(now = 50)
        assertTrue(b.tell())
        assertFalse("said once", b.tell())
        assertTrue(told)
        hw.busy = false
        val later = book(now = 1000)
        assertEquals(listOf(true, false), later.items.map { it.missed })
        assertFalse(told)
        assertEquals("also after the next start", listOf(true, false), book(now = 1000).items.map { it.missed })
        assertEquals(1L, later.take(1)!!.id)
    }

    @Test fun withoutBeingToldAnOverdueMessageStillGoesOut() {
        release185(msg(1, at = 100))
        hw.busy = true
        val b = book(now = 50)
        hw.busy = false
        b.load(1000)
        assertEquals(listOf(false), b.items.map { it.missed })
    }

    @Test fun aSentMessageNeverComesBack() {
        val b = book()
        b.add(msg(1)); b.add(msg(2))
        hw.busy = true
        assertEquals(1L, b.take(1)!!.id)
        assertNull(b.take(1))
        hw.busy = false
        // The process ends before the list could be written again: the next start must not send it twice.
        assertEquals(listOf(2L), ids(book()))
        assertEquals(emptySet<Long>(), gone)
        assertEquals("also off the saved list now", listOf(2L), ids(book()))
        b.load(0)
        assertEquals(listOf(2L), ids(b))
    }

    /** The list was read, can't be read a moment later, and is set aside by a save: what was sent since stays sent. */
    @Test fun aMessageSentFromAListThatWasSetAsideLaterNeverComesBack() {
        val b = book()
        b.add(msg(1)); b.add(msg(2))
        hw.busy = true
        b.load(0)
        hw.busy = false
        assertEquals(1L, b.take(1)!!.id)
        assertEquals(listOf(2L), ids(book()))
        assertEquals(listOf(2L), ids(book()))
        assertEquals(emptySet<Long>(), gone)
    }

    @Test fun messagesInTheUndoWindowMoveToTheirOwnFile() {
        release185(msg(1), msg(2, undo = true))
        assertEquals(listOf(1L, 2L), ids(book()))
        assertEquals(2, dir.list()!!.size)
        val b = book()
        b.take(2)
        assertEquals("not in either file any more", listOf(1L), ids(book()))
        assertFalse(undo.exists())
    }

    @Test fun aListWithoutTheNewFieldIsRead() {
        main.writeText(hw.old("""[{"id":7,"threadId":3,"addresses":["+100"],"text":"hi","at":9,"subId":0}]"""))
        assertEquals(listOf(7L), ids(book()))
    }
}
