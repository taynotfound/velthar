package app.velthar.data

import android.content.Context
import kotlinx.serialization.json.Json
import java.io.File
import java.security.MessageDigest

/** Very small JSON file store. Everything lives in the app's private storage. */
class Store(context: Context) {
    private val file = File(context.filesDir, "velthar.json")
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun load(): AppData = try {
        if (file.exists()) json.decodeFromString(AppData.serializer(), file.readText())
            .let { d -> d.copy(profiles = d.profiles.map { p -> p.copy(villages = p.villages.map(app.velthar.game.VillageGenerator::adultsOnly)) }) }
        else AppData()
    } catch (e: Exception) {
        file.copyTo(File(file.parentFile, "velthar.corrupt.json"), overwrite = true)
        AppData()
    }.also { Lang.en = it.settings.language == "en" }   // also covers the background worker

    @Synchronized
    fun save(data: AppData) {
        val tmp = File(file.parentFile, "velthar.json.tmp")
        tmp.writeText(json.encodeToString(AppData.serializer(), data))
        tmp.renameTo(file)
    }
}

fun sha256(s: String): String =
    MessageDigest.getInstance("SHA-256").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }
