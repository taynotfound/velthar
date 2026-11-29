package app.velthar.update

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.Settings
import androidx.core.content.FileProvider
import app.velthar.ai.VeltharApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

/**
 * In-app updates. The repo is private, so the Velthar server looks up the newest GitHub release and hands
 * out its APK. Android's DownloadManager fetches it (keeps going in the background), then the system installer
 * takes over – the app can't install silently, the player always confirms.
 */
object AppUpdate {
    @Serializable
    data class Release(val version: String, val name: String = "", val notes: String = "", val publishedAt: String = "", val size: Long = 0, val apk: String = "")

    private val json = Json { ignoreUnknownKeys = true }

    /** "0.15.1" > "0.15.0" > "0.9.9"; anything after a dash or space is ignored. */
    fun newer(candidate: String, current: String): Boolean {
        fun parts(v: String) = v.trim().removePrefix("v").substringBefore('-').substringBefore(' ').split('.').map { it.toIntOrNull() ?: 0 }
        val a = parts(candidate); val b = parts(current)
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }; val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    fun currentVersion(ctx: Context): String =
        runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "0"

    /** The newest release, or an exception the caller turns into a message (503 = updates off on the server). */
    suspend fun latest(): Release = withContext(Dispatchers.IO) {
        json.decodeFromString(Release.serializer(), VeltharApi.request("GET", "${VeltharApi.V1}/app/latest").decodeToString())
    }

    private fun dir(ctx: Context) = ctx.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
    private fun file(ctx: Context, version: String) = File(dir(ctx), "velthar-update-$version.apk")

    /** Downloads the APK; [progress] gets 0..1. Returns the file, or throws with a readable reason. */
    suspend fun download(ctx: Context, r: Release, progress: (Float) -> Unit): File {
        val dm = ctx.getSystemService(DownloadManager::class.java)
        // Old update files go; one APK at a time.
        dir(ctx)?.listFiles { f -> f.name.startsWith("velthar-update-") }?.forEach { it.delete() }
        val target = file(ctx, r.version).also { it.parentFile?.mkdirs() }
        val id = dm.enqueue(DownloadManager.Request(Uri.parse(VeltharApi.BASE + r.apk))
            .setTitle("Velthar ${r.version}")
            .setMimeType("application/vnd.android.package-archive")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE)
            .setDestinationUri(Uri.fromFile(target)))
        while (true) {
            delay(400)
            dm.query(DownloadManager.Query().setFilterById(id))?.use { c ->
                if (!c.moveToFirst()) throw IllegalStateException("Download abgebrochen / cancelled")
                val status = c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                val done = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
                val total = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)).takeIf { it > 0 } ?: r.size
                if (total > 0) progress((done.toFloat() / total).coerceIn(0f, 1f))
                when (status) {
                    DownloadManager.STATUS_SUCCESSFUL -> return target
                    DownloadManager.STATUS_FAILED -> throw IllegalStateException("Download fehlgeschlagen / failed (${c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON))})")
                }
            }
        }
    }

    /** Android 8+: apps need the player's OK to install APKs. False = we opened that settings page instead. */
    fun install(ctx: Context, apk: File): Boolean {
        if (!ctx.packageManager.canRequestPackageInstalls()) {
            ctx.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${ctx.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return false
        }
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.updates", apk)
        ctx.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK))
        return true
    }

    /** An APK that's already downloaded for this version (e.g. the player came back from the permission page). */
    fun downloaded(ctx: Context, version: String): File? = file(ctx, version).takeIf { it.exists() && it.length() > 0 }
}
