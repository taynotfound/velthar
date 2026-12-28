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

    /** What was typed and not sent yet, in a file of its own: it is written often and belongs in no backup. */
    private val drafts = File(context.filesDir, "drafts.json"); private val lines = kotlinx.serialization.builtins.MapSerializer(kotlinx.serialization.serializer<String>(), kotlinx.serialization.serializer<String>())
    fun loadDrafts(): Map<String, String> = try { if (drafts.exists()) json.decodeFromString(lines, drafts.readText()) else emptyMap() } catch (_: Exception) { emptyMap() }
    @Synchronized
    fun saveDrafts(all: Map<String, String>) { try { if (all.isEmpty()) drafts.delete() else { val tmp = File(drafts.parentFile, "drafts.json.tmp"); tmp.writeText(json.encodeToString(lines, all)); tmp.renameTo(drafts) } } catch (_: java.io.IOException) { } }

    @Synchronized
    fun save(data: AppData) {
        val tmp = File(file.parentFile, "velthar.json.tmp")
        tmp.writeText(json.encodeToString(AppData.serializer(), data))
        tmp.renameTo(file)
    }
}

fun sha256(s: String): String =
    MessageDigest.getInstance("SHA-256").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }
