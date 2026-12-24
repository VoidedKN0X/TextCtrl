package com.vknxworks.textctrl.data.settings

import com.vknxworks.textctrl.data.filters.FilterFile
import com.vknxworks.textctrl.data.filters.FilterRule
import com.vknxworks.textctrl.data.filters.RuleKind
import com.vknxworks.textctrl.data.filters.merged
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** What couldn't be opened joins what was made meanwhile. */
class MergeTest {
    @Test fun filters() {
        fun rule(id: Long, p: String) = FilterRule(id, RuleKind.KEYWORD, p)
        val all = merged(FilterFile(listOf(rule(1, "a"), rule(2, "b")), skipContacts = false), FilterFile(listOf(rule(3, "b"), rule(4, "c")), blockedCount = 2))
        assertEquals(listOf("a", "b", "c"), all.rules.map { it.pattern })
        assertEquals(false, all.skipContacts)
        assertEquals(2, all.blockedCount)
    }

    @Test fun snippets() {
        assertEquals(Snippets("Alice", listOf("b", "a")), Snippets.merged(Snippets("", listOf("b")), Snippets("Alice", listOf("a", "b"))))
        assertNull("two signatures: the old one stays aside", Snippets.merged(Snippets("Al"), Snippets("Alice")))
        assertNull("too many", Snippets.merged(Snippets(templates = (1..30).map { "n$it" }), Snippets(templates = (1..30).map { "o$it" })))
    }
}
