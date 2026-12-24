package com.vknxworks.textctrl.data.crypto

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Encrypts data TextCtrl must read while the app lock is closed (scheduled messages, filters, which chats are hidden,
 * your signature and templates) with a non-exportable AES key held in the Android Keystore.
 *
 * Every text says which key it was made with ("k2:<key>:..."); one without that is from before 0.18.6 and belongs to
 * [OLD_ALIAS], maybe in the phone's separate security chip, where keys can stop working after a phone update. New keys
 * are never made there. Reading never makes a key, and making one never replaces another: what can't be read today may
 * be readable again later. Used through [Kept].
 */
object KeystoreCrypto : TextSealer {
    private const val OLD_ALIAS = "textctrl_data"
    private const val NEW_ALIAS = "textctrl_kept_"
    private const val PROVIDER = "AndroidKeyStore"
    private const val TRANSFORM = "AES/GCM/NoPadding"
    private const val PREFIX = "k2:"
    private const val IV_LEN = 12

    /** The key new texts are sealed with, once one worked. */
    @Volatile private var current: String? = null

    private fun store() = KeyStore.getInstance(PROVIDER).apply { load(null) }

    private fun find(alias: String): SecretKey? = store().getKey(alias, null) as? SecretKey

    private fun make(): String {
        val alias = NEW_ALIAS + ByteArray(6).also(SecureRandom()::nextBytes).joinToString("") { "%02x".format(it) }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, PROVIDER)
        gen.init(
            KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .setKeySize(256)
                .build(),
        )
        gen.generateKey()
        return alias
    }

    // One at a time, so two callers never make a key each.
    @Synchronized
    override fun seal(plain: String): String? {
        val known = current?.let(::listOf)
            ?: runCatching { store().aliases().toList().filter { it.startsWith(NEW_ALIAS) } }.getOrDefault(emptyList())
        for (alias in known) runCatching { return sealWith(alias, plain) }
        return runCatching { sealWith(make(), plain) }.getOrNull()
    }

    /** Encrypts, and opens it again before giving it back. */
    private fun sealWith(alias: String, plain: String): String {
        val cipher = Cipher.getInstance(TRANSFORM)
        cipher.init(Cipher.ENCRYPT_MODE, checkNotNull(find(alias)) { "no key" })
        val ct = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        val text = PREFIX + alias.removePrefix(NEW_ALIAS) + ":" + Base64.encodeToString(cipher.iv + ct, Base64.NO_WRAP)
        check(openNow(text) == plain) { "read back something else" }
        current = alias
        return text
    }

    override fun isOld(sealed: String): Boolean = !sealed.startsWith(PREFIX)

    override fun open(sealed: String): String? = runCatching { openNow(sealed) }.getOrNull()

    private fun openNow(sealed: String): String {
        val alias = if (isOld(sealed)) OLD_ALIAS else NEW_ALIAS + sealed.removePrefix(PREFIX).substringBefore(':')
        val data = Base64.decode(sealed.substringAfterLast(':'), Base64.NO_WRAP)
        val cipher = Cipher.getInstance(TRANSFORM)
        cipher.init(Cipher.DECRYPT_MODE, checkNotNull(find(alias)) { "no key" }, GCMParameterSpec(128, data, 0, IV_LEN))
        return String(cipher.doFinal(data, IV_LEN, data.size - IV_LEN), Charsets.UTF_8)
    }
}
