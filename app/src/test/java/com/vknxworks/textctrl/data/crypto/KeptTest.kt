package com.vknxworks.textctrl.data.crypto

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files

/** A made-up Keystore: "old" stands for the key of earlier versions, "k2" for a new one. */
class FakeSealer : TextSealer {
    var oldDead = false
    var newDead = false
    /** Not one key can be asked for anything. */
    var busy = false
    override fun seal(plain: String): String? = if (busy || newDead) null else "k2:" + plain.reversed()
    override fun open(sealed: String): String? = when {
        busy -> null
        sealed.startsWith("k2:") -> if (newDead) null else sealed.removePrefix("k2:").reversed()
        else -> if (oldDead) null else sealed.removePrefix("old:").reversed()
    }
    override fun isOld(sealed: String) = !sealed.startsWith("k2:")
    fun old(plain: String) = "old:" + plain.reversed()
}

class KeptTest {
    private lateinit var dir: File
    private val hw = FakeSealer()
    private val file get() = File(dir, "x.enc")

    @Before fun setUp() { dir = Files.createTempDirectory("kept").toFile() }
    @After fun tearDown() { dir.deleteRecursively() }

    private fun kept() = Kept(KeptFile(file), hw, { it }, { check(it != "broken"); it })
    private fun files() = dir.listFiles()!!.associate { it.name to it.readText() }

    @Test fun nothingThereIsNotTheSameAsUnreadable() {
        val k = kept()
        assertNull(k.load().now)
        assertFalse(k.anyUnreadable)
    }

    @Test fun aTextOfAnEarlierVersionMovesToANewKey() {
        file.writeText(hw.old("one"))
        assertEquals("one", kept().load().now)
        assertEquals("k2:eno", file.readText())
        hw.oldDead = true
        assertEquals("one", kept().load().now)
    }

    @Test fun ifItCantBeSealedAgainTheOldOneStays() {
        file.writeText(hw.old("one"))
        hw.newDead = true
        assertEquals("one", kept().load().now)
        assertEquals(hw.old("one"), file.readText())
    }

    @Test fun whatCantBeOpenedIsLeftByteForByte() {
        file.writeText(hw.old("one"))
        val before = files()
        for (fault in listOf<(Boolean) -> Unit>({ hw.busy = it }, { hw.oldDead = it })) {
            fault(true)
            val k = kept()
            assertNull(k.load().now)
            assertTrue(k.unreadable)
            // Nothing left to keep is no reason to delete it.
            assertTrue(k.save(null))
            assertEquals(before, files())
            fault(false)
        }
        hw.busy = true
        val k = kept()
        k.load()
        assertFalse("can't be sealed, so nothing is written", k.save("two"))
        assertEquals(before, files())
        hw.busy = false
        assertEquals("the same object finds it later", "one", k.load().now)
        assertFalse(k.anyUnreadable)
    }

    @Test fun aTextThatOpensButMakesNoSenseIsKeptToo() {
        file.writeText(hw.old("broken"))
        val k = kept()
        assertNull(k.load().now)
        assertTrue(k.unreadable)
        assertTrue(k.save(null))
        assertEquals(hw.old("broken"), file.readText())
    }

    @Test fun somethingNewSetsTheOldAsideAndItComesBack() {
        file.writeText(hw.old("one"))
        hw.oldDead = true
        val k = kept()
        k.load()
        assertTrue(k.save("two"))
        assertFalse(k.unreadable)
        assertTrue(k.anyUnreadable)
        val aside = files().filterKeys { it != "x.enc" }
        assertEquals(listOf(hw.old("one")), aside.values.toList())
        // Emptying the new one doesn't touch the old one.
        assertTrue(k.save(null))
        assertEquals(aside, files())
        hw.oldDead = false
        val again = kept()
        val found = again.load()
        assertEquals(listOf("one"), found.older.values.toList())
        assertFalse(again.anyUnreadable)
        assertTrue(again.save("one+two"))
        found.older.keys.forEach { assertTrue(again.forgetAside(it)) }
        assertEquals(mapOf("x.enc" to "k2:owt+eno"), files())
    }

    @Test fun aSecondOneSetAsideNeverReplacesTheFirst() {
        for (n in 1..5) {
            file.writeText(hw.old("v$n"))
            hw.oldDead = true
            val k = kept()
            k.load()
            assertTrue(k.save("new"))
            hw.oldDead = false
        }
        assertEquals((1..5).map { "v$it" }.toSet(), kept().load().older.values.toSet())
    }

    @Test fun startingOverRenamesAndWipingDeletes() {
        file.writeText(hw.old("one"))
        hw.oldDead = true
        val k = kept()
        k.load()
        assertTrue(k.startOver())
        assertEquals(listOf(hw.old("one")), files().values.toList())
        assertTrue(k.save("two"))
        assertTrue(k.wipe())
        assertTrue(files().isEmpty())
        assertFalse(k.anyUnreadable)
    }

    /** The process ends at any one step of a save over a text that can't be opened: the old text is still there. */
    @Test fun killedAnywhereInASaveNothingIsLost() {
        class Dies(val at: Int) : KeptPlace {
            val real = KeptFile(file)
            var step = 0
            private fun <R> next(f: () -> R): R { if (step++ == at) throw Error("killed"); return f() }
            override fun read() = real.read()
            override fun write(sealed: String) = next { real.write(sealed) }
            override fun delete() = next { real.delete() }
            override fun setAside() = next { real.setAside() }
            override fun aside() = real.aside()
            override fun deleteAside(name: String) = next { real.deleteAside(name) }
        }
        for (at in 0..2) {
            dir.listFiles()!!.forEach { it.delete() }
            file.writeText(hw.old("one"))
            hw.oldDead = true
            try {
                Kept(Dies(at), hw, { it }, { it: String -> it }).apply { load(); save("two") }
            } catch (e: Error) {
                assertEquals("killed", e.message)
            }
            hw.oldDead = false
            val found = kept().load()
            assertTrue("step $at", "one" in listOfNotNull(found.now) + found.older.values)
            if (at == 2) assertEquals("two", found.now)
        }
    }

    @Test fun whatCouldntBeSavedIsTriedAgainUntilItWorksAndOnlyOnceAtATime() {
        val tries = java.util.concurrent.atomic.AtomicInteger()
        val done = java.util.concurrent.CountDownLatch(1)
        val later = SaveLater(List(20) { 5L }) { (tries.incrementAndGet() == 3).also { if (it) done.countDown() } }
        repeat(5) { later.start() }
        assertTrue(done.await(5, java.util.concurrent.TimeUnit.SECONDS))
        Thread.sleep(60)
        assertEquals(3, tries.get())
    }
}
