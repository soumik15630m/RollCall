package com.rollcall.app.data.backup

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Crypto helpers for encrypted `.stk` backups.
 *
 * Two independent things live here:
 *  1. Passphrase-derived AES-GCM for the backup file itself (PBKDF2 -> AES-256-GCM). The passphrase
 *     never leaves the device inside the file - only a random salt and IV do - so the file can only
 *     be opened by someone who knows the passphrase.
 *  2. A device-bound Android Keystore key used to store the user's passphrase at rest, so scheduled
 *     backups can encrypt unattended. That key is hardware-backed where available and is wiped on
 *     uninstall - which is exactly why a restore on a fresh install must re-prompt for the passphrase.
 */
object BackupCrypto {

    private const val PBKDF2_ITERATIONS = 120_000
    private const val KEY_BITS = 256
    private const val GCM_TAG_BITS = 128
    private const val KEYSTORE = "AndroidKeyStore"
    private const val PASSPHRASE_KEY_ALIAS = "rollcall_backup_passphrase_key"

    // ---- Passphrase-derived file encryption ----

    fun randomBytes(n: Int): ByteArray = ByteArray(n).also { java.security.SecureRandom().nextBytes(it) }

    private fun deriveKey(passphrase: String, salt: ByteArray): SecretKey {
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, PBKDF2_ITERATIONS, KEY_BITS)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        return SecretKeySpec(factory.generateSecret(spec).encoded, "AES")
    }

    /** Encrypts [plain] with a key derived from [passphrase]+[salt]. Returns (iv, ciphertext). */
    fun encryptWithPassphrase(plain: ByteArray, passphrase: String, salt: ByteArray): Pair<ByteArray, ByteArray> {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, deriveKey(passphrase, salt))
        val iv = cipher.iv
        val ct = cipher.doFinal(plain)
        return iv to ct
    }

    /** Returns the decrypted bytes, or null if the passphrase is wrong / data is corrupt. */
    fun decryptWithPassphrase(ct: ByteArray, passphrase: String, salt: ByteArray, iv: ByteArray): ByteArray? {
        return runCatching {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, deriveKey(passphrase, salt), GCMParameterSpec(GCM_TAG_BITS, iv))
            cipher.doFinal(ct)
        }.getOrNull()
    }

    // ---- Passphrase-at-rest (device Keystore) ----

    private fun keystoreKey(): SecretKey {
        val ks = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (ks.getEntry(PASSPHRASE_KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                PASSPHRASE_KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build()
        )
        return generator.generateKey()
    }

    /** Encrypts the passphrase for local storage; returns base64(iv || ciphertext) or null on failure. */
    fun sealPassphrase(passphrase: String): String? = runCatching {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, keystoreKey())
        val iv = cipher.iv
        val ct = cipher.doFinal(passphrase.toByteArray(Charsets.UTF_8))
        Base64.encodeToString(iv + ct, Base64.NO_WRAP)
    }.getOrNull()

    /** Reverses [sealPassphrase]. Returns null if the Keystore key is gone (e.g. after reinstall). */
    fun openPassphrase(sealed: String): String? = runCatching {
        val raw = Base64.decode(sealed, Base64.NO_WRAP)
        val iv = raw.copyOfRange(0, 12)
        val ct = raw.copyOfRange(12, raw.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, keystoreKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
        String(cipher.doFinal(ct), Charsets.UTF_8)
    }.getOrNull()
}
