package com.rollcall.app.data.backup

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Base64
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

/**
 * Reads and writes the app's single, overwriting `.stk` backup file.
 *
 * The file is a small JSON envelope: `{ magic, version, hash, payload }` where `payload` is the
 * base64 of the full backup JSON and `hash` is `SHA-256(payload + SALT)`. The salt is baked into
 * the app, so the file is tamper-evident and not casually human-readable - but this is integrity
 * protection and obfuscation, NOT encryption. Anyone with the app could decode it.
 *
 * The file lives in shared Downloads (`Download/RollCall/rollcall_backup.stk`) so it survives an
 * uninstall/reinstall - that's what lets a fresh install offer to restore it. Every write
 * overwrites the same file, so it never accumulates.
 */
class StkBackupManager(private val context: Context) {

    /**
     * Builds a `.stk` envelope. When [passphrase] is non-blank the payload is AES-256-GCM encrypted
     * (PBKDF2 key), otherwise it falls back to the integrity-hashed plaintext form.
     */
    fun wrap(payloadJson: String, passphrase: String? = null): ByteArray {
        val envelope = JSONObject().put("magic", MAGIC).put("version", FORMAT_VERSION)
        if (!passphrase.isNullOrBlank()) {
            val salt = BackupCrypto.randomBytes(16)
            val (iv, ct) = BackupCrypto.encryptWithPassphrase(payloadJson.toByteArray(Charsets.UTF_8), passphrase, salt)
            envelope.put("enc", true)
                .put("salt", Base64.encodeToString(salt, Base64.NO_WRAP))
                .put("iv", Base64.encodeToString(iv, Base64.NO_WRAP))
                .put("ct", Base64.encodeToString(ct, Base64.NO_WRAP))
        } else {
            val payloadB64 = Base64.encodeToString(payloadJson.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
            envelope.put("enc", false)
                .put("hash", sha256Hex(payloadB64 + SALT))
                .put("payload", payloadB64)
        }
        return envelope.toString().toByteArray(Charsets.UTF_8)
    }

    /** True if the given `.stk` bytes are passphrase-encrypted. */
    fun isEncrypted(bytes: ByteArray): Boolean = runCatching {
        JSONObject(String(bytes, Charsets.UTF_8)).optBoolean("enc", false)
    }.getOrDefault(false)

    /**
     * Returns the decoded backup JSON, or null if the file is invalid, tampered, or (for encrypted
     * files) the [passphrase] is missing/wrong.
     */
    fun unwrap(bytes: ByteArray, passphrase: String? = null): String? {
        return runCatching {
            val envelope = JSONObject(String(bytes, Charsets.UTF_8))
            if (envelope.optString("magic") != MAGIC) return null
            if (envelope.optBoolean("enc", false)) {
                if (passphrase.isNullOrBlank()) return null
                val salt = Base64.decode(envelope.optString("salt"), Base64.NO_WRAP)
                val iv = Base64.decode(envelope.optString("iv"), Base64.NO_WRAP)
                val ct = Base64.decode(envelope.optString("ct"), Base64.NO_WRAP)
                val plain = BackupCrypto.decryptWithPassphrase(ct, passphrase, salt, iv) ?: return null
                String(plain, Charsets.UTF_8)
            } else {
                val payloadB64 = envelope.optString("payload")
                val expected = envelope.optString("hash")
                if (payloadB64.isBlank() || expected.isBlank()) return null
                if (sha256Hex(payloadB64 + SALT) != expected) return null // tampered / corrupt
                String(Base64.decode(payloadB64, Base64.NO_WRAP), Charsets.UTF_8)
            }
        }.getOrNull()
    }

    /** Reads the stored backup and reports whether it exists and whether it's encrypted. */
    fun inspect(): BackupInfo? {
        val bytes = read() ?: return null
        return BackupInfo(encrypted = isEncrypted(bytes))
    }

    data class BackupInfo(val encrypted: Boolean)

    fun write(bytes: ByteArray): Boolean = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) writeViaMediaStore(bytes)
        else writeViaFile(bytes)
    }.getOrDefault(false)

    fun read(): ByteArray? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) readViaMediaStore()
        else readViaFile()
    }.getOrNull()

    fun exists(): Boolean = read() != null

    // --- MediaStore (API 29+) ---

    private fun writeViaMediaStore(bytes: ByteArray): Boolean {
        val resolver = context.contentResolver
        val existing = findMediaStoreUri()
        val uri = existing ?: run {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, DISPLAY_NAME)
                put(MediaStore.Downloads.MIME_TYPE, "application/octet-stream")
                put(MediaStore.Downloads.RELATIVE_PATH, RELATIVE_PATH)
            }
            resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
        } ?: return false
        // "wt" truncates so each backup fully overwrites the previous one.
        resolver.openOutputStream(uri, "wt")?.use { it.write(bytes) } ?: return false
        return true
    }

    private fun readViaMediaStore(): ByteArray? {
        val uri = findMediaStoreUri() ?: return null
        return context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
    }

    private fun findMediaStoreUri(): Uri? {
        val collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI
        val projection = arrayOf(MediaStore.Downloads._ID)
        val selection = "${MediaStore.Downloads.DISPLAY_NAME} = ? AND ${MediaStore.Downloads.RELATIVE_PATH} LIKE ?"
        val args = arrayOf(DISPLAY_NAME, "%$RELATIVE_PATH%")
        context.contentResolver.query(collection, projection, selection, args, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val id = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.Downloads._ID))
                return ContentUris.withAppendedId(collection, id)
            }
        }
        return null
    }

    // --- Legacy file (API < 29) ---

    private fun legacyFile(): File {
        val downloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        return File(File(downloads, "RollCall").apply { mkdirs() }, DISPLAY_NAME)
    }

    private fun writeViaFile(bytes: ByteArray): Boolean {
        legacyFile().writeBytes(bytes)
        return true
    }

    private fun readViaFile(): ByteArray? {
        val f = legacyFile()
        return if (f.exists()) f.readBytes() else null
    }

    private fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    companion object {
        private const val MAGIC = "RCSTK"
        private const val FORMAT_VERSION = 1
        private const val DISPLAY_NAME = "rollcall_backup.stk"
        // Environment.DIRECTORY_DOWNLOADS resolves to "Download".
        private const val RELATIVE_PATH = "Download/RollCall/"
        // Integrity salt. Not a secret key - see the class doc: this is tamper-evidence, not crypto.
        private const val SALT = "rollcall.sanctuary.stk.v1"
    }
}
