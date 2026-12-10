package com.rollcall.app.data.backup

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Covers only the passphrase-derived AES-GCM path (pure JVM crypto). The device-Keystore-backed
 * passphrase-at-rest path needs the Android runtime and is exercised by instrumentation instead.
 */
class BackupCryptoTest {

    @Test
    fun `randomBytes produces the requested length`() {
        assertEquals(16, BackupCrypto.randomBytes(16).size)
    }

    @Test
    fun `encrypt then decrypt with the correct passphrase recovers the original bytes`() {
        val plain = "hello rollcall".toByteArray(Charsets.UTF_8)
        val salt = BackupCrypto.randomBytes(16)
        val passphrase = "correct-horse-battery-staple"

        val (iv, ciphertext) = BackupCrypto.encryptWithPassphrase(plain, passphrase, salt)
        val decrypted = BackupCrypto.decryptWithPassphrase(ciphertext, passphrase, salt, iv)

        assertArrayEquals(plain, decrypted)
    }

    @Test
    fun `decrypting with the wrong passphrase fails closed instead of returning garbage`() {
        val plain = "hello rollcall".toByteArray(Charsets.UTF_8)
        val salt = BackupCrypto.randomBytes(16)
        val (iv, ciphertext) = BackupCrypto.encryptWithPassphrase(plain, "right-passphrase", salt)

        val decrypted = BackupCrypto.decryptWithPassphrase(ciphertext, "wrong-passphrase", salt, iv)

        assertNull(decrypted)
    }

    @Test
    fun `decrypting with the wrong salt fails closed`() {
        val plain = "hello rollcall".toByteArray(Charsets.UTF_8)
        val salt = BackupCrypto.randomBytes(16)
        val otherSalt = BackupCrypto.randomBytes(16)
        val (iv, ciphertext) = BackupCrypto.encryptWithPassphrase(plain, "a-passphrase", salt)

        val decrypted = BackupCrypto.decryptWithPassphrase(ciphertext, "a-passphrase", otherSalt, iv)

        assertNull(decrypted)
    }

    @Test
    fun `encrypting the same plaintext twice yields different ciphertext and iv`() {
        val plain = "hello rollcall".toByteArray(Charsets.UTF_8)
        val salt = BackupCrypto.randomBytes(16)
        val passphrase = "same-passphrase"

        val (iv1, ct1) = BackupCrypto.encryptWithPassphrase(plain, passphrase, salt)
        val (iv2, ct2) = BackupCrypto.encryptWithPassphrase(plain, passphrase, salt)

        assertNotEquals(String(iv1, Charsets.ISO_8859_1), String(iv2, Charsets.ISO_8859_1))
        assertNotEquals(String(ct1, Charsets.ISO_8859_1), String(ct2, Charsets.ISO_8859_1))
    }
}
