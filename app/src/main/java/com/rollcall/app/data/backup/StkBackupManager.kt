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
 * the app, so the file is tamper-evident and not casually human-readable — but this is integrity
 * protection and obfuscation, NOT encryption. Anyone with the app could decode it.
 *
 * The file lives in shared Downloads (`Download/RollCall/rollcall_backup.stk`) so it survives an
 * uninstall/reinstall — that's what lets a fresh install offer to restore it. Every write
 * overwrites the same file, so it never accumulates.
 */
class StkBackupManager(private val context: Context) {

    fun wrap(payloadJson: String): ByteArray {
        val payloadB64 = Base64.encodeToString(payloadJson.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        val hash = sha256Hex(payloadB64 + SALT)
        val envelope = JSONObject()
            .put("magic", MAGIC)
            .put("version", FORMAT_VERSION)
            .put("hash", hash)
            .put("payload", payloadB64)
        return envelope.toString().toByteArray(Charsets.UTF_8)
    }

    /** Returns the decoded backup JSON, or null if the file is not a valid/untampered `.stk`. */
    fun unwrap(bytes: ByteArray): String? {
        return runCatching {
            val envelope = JSONObject(String(bytes, Charsets.UTF_8))
            if (envelope.optString("magic") != MAGIC) return null
            val payloadB64 = envelope.optString("payload")
            val expected = envelope.optString("hash")
            if (payloadB64.isBlank() || expected.isBlank()) return null
            if (sha256Hex(payloadB64 + SALT) != expected) return null // tampered / corrupt
            String(Base64.decode(payloadB64, Base64.NO_WRAP), Charsets.UTF_8)
        }.getOrNull()
    }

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
        // Integrity salt. Not a secret key — see the class doc: this is tamper-evidence, not crypto.
        private const val SALT = "rollcall.sanctuary.stk.v1"
    }
}
