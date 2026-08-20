package com.rollcall.app.data.update

import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Build
import android.os.Environment
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.rollcall.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class UpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val notes: String,
    val apkUrl: String
)

/**
 * Minimal self-hosted OTA updater. It reads a small JSON manifest (hosted anywhere — e.g. a GitHub
 * release), and if it advertises a higher versionCode than this build, downloads the APK via the
 * system DownloadManager and fires the package installer. No Play Store, no backend.
 *
 * Manifest shape:
 * { "versionCode": 2, "versionName": "1.1", "notes": "What changed", "apkUrl": "https://…/app-release.apk" }
 */
class AppUpdater(private val context: Context) {

    /** Returns update details if the manifest advertises a newer build than this one, else null. */
    suspend fun check(): UpdateInfo? = withContext(Dispatchers.IO) {
        runCatching {
            val body = fetch(MANIFEST_URL) ?: return@runCatching null
            val json = JSONObject(body)
            val info = UpdateInfo(
                versionCode = json.optInt("versionCode", 0),
                versionName = json.optString("versionName", ""),
                notes = json.optString("notes", ""),
                apkUrl = json.optString("apkUrl", "")
            )
            if (info.versionCode > BuildConfig.VERSION_CODE && info.apkUrl.isNotBlank()) info else null
        }.getOrNull()
    }

    val currentVersionName: String get() = BuildConfig.VERSION_NAME
    val currentVersionCode: Int get() = BuildConfig.VERSION_CODE

    /** Downloads the APK and launches the installer when it finishes. */
    fun downloadAndInstall(info: UpdateInfo) {
        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        // Overwrite any previous download so we never accumulate APKs.
        File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), FILE_NAME).delete()

        val request = DownloadManager.Request(Uri.parse(info.apkUrl))
            .setTitle("RollCall ${info.versionName}")
            .setDescription("Downloading update…")
            .setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, FILE_NAME)
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setMimeType(APK_MIME)
        val downloadId = dm.enqueue(request)

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                val id = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1)
                if (id != downloadId) return
                runCatching { context.unregisterReceiver(this) }
                launchInstall()
            }
        }
        ContextCompat.registerReceiver(
            context,
            receiver,
            IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE),
            ContextCompat.RECEIVER_EXPORTED
        )
    }

    private fun launchInstall() {
        val file = File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), FILE_NAME)
        if (!file.exists()) return
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, APK_MIME)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching { context.startActivity(intent) }
    }

    private fun fetch(urlStr: String): String? {
        val url = URL(urlStr)
        val conn = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 10_000
            instanceFollowRedirects = true
            requestMethod = "GET"
        }
        return try {
            if (conn.responseCode !in 200..299) null
            else conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    companion object {
        private const val FILE_NAME = "rollcall-update.apk"
        private const val APK_MIME = "application/vnd.android.package-archive"

        // Where the app looks for update metadata. Point this at your own hosted update.json.
        // With GitHub Releases you can keep this stable and just upload a new update.json + APK to
        // each release: the "latest/download" path always resolves to the newest release's assets.
        const val MANIFEST_URL =
            "https://github.com/Soumik15630m/RollCall-Android/releases/latest/download/update.json"

        val currentBuild: Int get() = BuildConfig.VERSION_CODE
    }
}
