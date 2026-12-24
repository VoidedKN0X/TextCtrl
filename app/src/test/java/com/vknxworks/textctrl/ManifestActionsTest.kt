package com.vknxworks.textctrl

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Android only delivers a tap on a notification when the manifest names its action; otherwise it just opens the app. */
class ManifestActionsTest {
    @Test
    fun everyActionOfMainActivityIsInTheManifest() {
        val manifest = File("src/main/AndroidManifest.xml").readText()
        val code = File("src/main/java/com/vknxworks/textctrl/MainActivity.kt").readText()
        val actions = Regex("const val ACTION_\\w+ = \"([^\"]+)\"").findAll(code).map { it.groupValues[1] }.toList()
        assertTrue(actions.size >= 4)
        assertTrue(actions.filter { "\"$it\"" !in manifest }.joinToString(), actions.all { "\"$it\"" in manifest })
    }
}
