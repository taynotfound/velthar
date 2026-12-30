package app.velthar.ai

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import app.velthar.data.Character
import app.velthar.data.tr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Our own backend (server/ in this repo, runs on the panel): the AI proxy that keeps the OpenRouter key off
 * the phone, and the community character library. Every call carries a random install id (never personal data),
 * which the server only stores hashed – for fair daily limits, likes and "this one is mine".
 */
object VeltharApi {
    const val BASE = "https://velthar-api.taymaerz.de"
    const val V1 = "$BASE/v1"

    /** Set once from AppSettings.deviceId when the app starts. */
    @Volatile var deviceId: String = ""
    /** Only the live tests set this: the server lets them through and does not count them as players. */
    var testKey: String? = null

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    @Serializable
    data class Card(
        val id: String, val name: String, val tagline: String = "", val emoji: String = "", val tags: List<String> = emptyList(),
        val author: String = "", val likes: Int = 0, val downloads: Int = 0, val created: Long = 0, val hasPortrait: Boolean = false,
        val nsfw: Boolean = false,
    )
    @Serializable data class Page(val total: Int = 0, val page: Int = 0, val items: List<Card> = emptyList())
    @Serializable
    data class Full(
        val id: String, val name: String, val tagline: String = "", val emoji: String = "", val tags: List<String> = emptyList(),
        val author: String = "", val likes: Int = 0, val downloads: Int = 0, val hasPortrait: Boolean = false,
        val traits: Map<String, Int> = emptyMap(), val categories: Map<String, String> = emptyMap(),
        val outfit: String = "", val look: String = "", val mine: Boolean = false, val liked: Boolean = false,
    )

    class ApiException(msg: String, val code: Int) : Exception(msg)

    fun request(method: String, url: String, body: String? = null, timeout: Int = 30_000, headers: Map<String, String> = emptyMap()): ByteArray {
        // While explicit scenes are on, what is said stays between the phone and the model that was chosen for it.
        if (app.velthar.game.Grown.on && (url.endsWith("/embeddings") || "/library/search" in url)) throw IOException("kept on the phone")
        val c = (app.velthar.ai.Net.open(URL(url)) as HttpURLConnection).apply {
            requestMethod = method; connectTimeout = 15_000; readTimeout = timeout
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("X-Velthar-Device", deviceId)
            headers.forEach { (k, v) -> if (v.isNotEmpty()) setRequestProperty(k, v) }
            doOutput = body != null
        }
        try {
            body?.let { c.outputStream.use { os -> os.write(it.toByteArray()) } }
            val code = c.responseCode
            val bytes = (if (code in 200..299) c.inputStream else c.errorStream)?.use { it.readBytes() } ?: ByteArray(0)
            if (code !in 200..299) {
                val m = runCatching { json.parseToJsonElement(bytes.decodeToString()).jsonObject["error"]?.jsonObject?.get("message")?.jsonPrimitive?.contentOrNull }.getOrNull()
                throw ApiException(m ?: tr("Server-Fehler $code", "Server error $code"), code)
            }
            return bytes
        } catch (e: java.net.UnknownHostException) {
            // The name resolves on every public DNS; failing here means the phone's DNS blocks it.
            throw ApiException(tr("Dein Handy findet den Velthar-Server nicht. Prüfe privates DNS (Einstellungen → Netzwerk), Werbeblocker oder VPN, oder wechsle zwischen WLAN und mobilen Daten.",
                "Your phone can't find the Velthar server. Check Private DNS (Settings → Network), ad blocker or VPN, or switch between Wi-Fi and mobile data."), 0)
        } catch (e: IOException) {
            throw ApiException(tr("Keine Verbindung zum Velthar-Server", "Can't reach the Velthar server") + " (${e.message})", 0)
        } finally { c.disconnect() }
    }

    /** How many messages each player gets today. */
    suspend fun freeMessages(): Int? = withContext(Dispatchers.IO) {
        json.parseToJsonElement(request("GET", "$V1/limits", timeout = 10_000).decodeToString()).jsonObject["free"]?.jsonPrimitive?.intOrNull
    }

    /** What a photo shows, in a few sentences. The server passes it to Claude and keeps nothing. 422 = not a picture for this place. */
    /** What a photo shows. [receipt]: what a receipt says, as JSON (game/LifeBook.kt); a server that doesn't know that yet describes the photo. */
    suspend fun look(jpeg: ByteArray, receipt: Boolean = false): String = withContext(Dispatchers.IO) {
        val body = buildJsonObject { put("image", Base64.encodeToString(jpeg, Base64.NO_WRAP)); put("lang", if (app.velthar.data.Lang.en) "en" else "de"); if (receipt) put("kind", "receipt") }
        json.parseToJsonElement(request("POST", "$V1/look", body.toString(), timeout = 45_000).decodeToString()).jsonObject.getValue("text").jsonPrimitive.content
    }

    @Serializable data class Adult(val code: String? = null, val ok: Boolean = false)
    /** May this phone have explicit scenes over the server? With a [name]: ask for it. */
    suspend fun adult(name: String? = null): Adult = withContext(Dispatchers.IO) { json.decodeFromString(Adult.serializer(), request(if (name == null) "GET" else "POST", "$V1/adult", name?.let { buildJsonObject { put("name", it) }.toString() }, 12_000).decodeToString()) }
    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    suspend fun list(sort: String, query: String, page: Int, mature: Boolean): Page = withContext(Dispatchers.IO) {
        json.decodeFromString(Page.serializer(), request("GET", "$V1/characters?sort=$sort&q=${enc(query)}&page=$page&mature=${if (mature) 1 else 0}").decodeToString())
    }

    suspend fun get(id: String): Full = withContext(Dispatchers.IO) {
        json.decodeFromString(Full.serializer(), request("GET", "$V1/characters/${enc(id)}").decodeToString())
    }

    fun portraitUrl(id: String) = "$V1/characters/${enc(id)}/portrait"

    suspend fun portrait(id: String): Bitmap? = withContext(Dispatchers.IO) {
        runCatching { request("GET", portraitUrl(id)).let { BitmapFactory.decodeByteArray(it, 0, it.size) } }.getOrNull()
    }

    suspend fun like(id: String): Pair<Int, Boolean> = withContext(Dispatchers.IO) {
        val o = json.parseToJsonElement(request("POST", "$V1/characters/${enc(id)}/like", "{}").decodeToString()).jsonObject
        (o["likes"]?.jsonPrimitive?.intOrNull ?: 0) to (o["liked"]?.jsonPrimitive?.booleanOrNull ?: false)
    }

    /** Closed-testing feedback: the server forwards it to the team's Discord; the webhook never ships in the app. */
    suspend fun feedback(fields: Map<String, String>) = withContext(Dispatchers.IO) {
        request("POST", "$V1/feedback", buildJsonObject { fields.forEach { (k, v) -> put(k, v) } }.toString())
    }

    suspend fun report(id: String, reason: String) = withContext(Dispatchers.IO) {
        request("POST", "$V1/characters/${enc(id)}/report", buildJsonObject { put("reason", reason) }.toString())
    }

    suspend fun delete(id: String) = withContext(Dispatchers.IO) { request("DELETE", "$V1/characters/${enc(id)}") }

    /** Shares a character. Returns (id, status) – "live", or "pending" when a person checks it first. */
    suspend fun publish(c: Character, author: String, tags: List<String>, mature: Boolean, portrait: Bitmap?): Pair<String, String> = withContext(Dispatchers.IO) {
        val body = buildJsonObject {
            putJsonObject("character") {
                put("name", c.name); put("tagline", c.tagline); put("emoji", c.emoji); put("outfit", c.outfit); put("look", c.look)
                putJsonObject("traits") { c.traits.forEach { (k, v) -> put(k, v) } }
                // Private things stay private: what the character knows about you, memories, bag, chats are never sent.
                putJsonObject("categories") { c.categories.filterValues { it.isNotBlank() }.filterKeys { it != "Interview" && it != app.velthar.data.CLOSE_KEY }.forEach { (k, v) -> put(k, v) } }
            }
            put("author", author); put("mature", mature)
            putJsonArray("tags") { tags.forEach { add(it) } }
            portrait?.let { put("portrait", jpegBase64(it, 512)) }
        }
        val o = json.parseToJsonElement(request("POST", "$V1/characters", body.toString(), 60_000).decodeToString()).jsonObject
        o.getValue("id").jsonPrimitive.content to (o["status"]?.jsonPrimitive?.contentOrNull ?: "pending")
    }

    // ---- the market hall (server/market.js); every profile on the phone has its own purse, so each is somebody else there
    private fun purse(profile: String) = mapOf("X-Velthar-Device" to java.util.UUID.nameUUIDFromBytes("$deviceId/$profile".toByteArray()).toString())
    suspend fun hall(profile: String, kind: String, sort: String, query: String, page: Int): app.velthar.game.Market.Hall = withContext(Dispatchers.IO) { json.decodeFromString(app.velthar.game.Market.Hall.serializer(), request("GET", "$V1/market?kind=$kind&sort=$sort&q=${enc(query)}&page=$page", headers = purse(profile)).decodeToString()) }
    suspend fun stall(profile: String): app.velthar.game.Market.Mine = withContext(Dispatchers.IO) { json.decodeFromString(app.velthar.game.Market.Mine.serializer(), request("GET", "$V1/market/mine", headers = purse(profile)).decodeToString()) }
    suspend fun market(profile: String, method: String, path: String, body: JsonObject = JsonObject(emptyMap())): JsonObject = withContext(Dispatchers.IO) { json.parseToJsonElement(request(method, "$V1/market$path", if (method == "POST") body.toString() else null, 45_000, purse(profile)).decodeToString()).jsonObject }

    // ---- the story hub (server/stories.js)
    @Serializable data class Made(val kind: String = "", val url: String = "")
    @Serializable
    data class Tale(val id: String, val title: String = "", val genre: String = "", val hook: String = "", val summary: String = "", val tags: List<String> = emptyList(), val author: String = "", val likes: Int = 0, val plays: Int = 0,
        val nsfw: Boolean = false, val made: List<Made> = emptyList(), val prompts: Map<String, String> = emptyMap(), val mine: Boolean = false, val liked: Boolean = false, val listed: Boolean = false, val release: Boolean = false)
    @Serializable data class Tales(val total: Int = 0, val page: Int = 0, val items: List<Tale> = emptyList())
    suspend fun tales(sort: String, query: String, page: Int, mature: Boolean): Tales = withContext(Dispatchers.IO) { json.decodeFromString(Tales.serializer(), request("GET", "$V1/stories?sort=$sort&q=${enc(query)}&page=$page&mature=${if (mature) 1 else 0}").decodeToString()) }
    suspend fun tale(id: String): Tale = withContext(Dispatchers.IO) { json.decodeFromString(Tale.serializer(), request("GET", "$V1/stories/${enc(id)}").decodeToString()) }
    /** like, play, report, consent. */
    suspend fun taleDo(id: String, what: String, body: JsonObject = JsonObject(emptyMap())): JsonObject = withContext(Dispatchers.IO) { json.parseToJsonElement(request("POST", "$V1/stories/${enc(id)}/$what", body.toString()).decodeToString()).jsonObject }
    suspend fun taleGone(id: String) = withContext(Dispatchers.IO) { request("DELETE", "$V1/stories/${enc(id)}") }
    /** Only what stands on the form goes out: title, opening, summary, genre. Never the pages you played. */
    suspend fun publishTale(title: String, genre: String, hook: String, summary: String, tags: List<String>, author: String, mature: Boolean, listed: Boolean, release: Boolean): Pair<String, String> = withContext(Dispatchers.IO) {
        val body = buildJsonObject { put("title", title); put("genre", genre); put("hook", hook); put("summary", summary); put("author", author); put("mature", mature); put("listed", listed); put("release", release); put("lang", if (app.velthar.data.Lang.en) "en" else "de"); putJsonArray("tags") { tags.forEach { add(it) } } }
        val o = json.parseToJsonElement(request("POST", "$V1/stories", body.toString(), 60_000).decodeToString()).jsonObject; o.getValue("id").jsonPrimitive.content to (o["status"]?.jsonPrimitive?.contentOrNull ?: "pending") }

    fun jpegBase64(bmp: Bitmap, max: Int): String {
        val s = if (bmp.width > max) Bitmap.createScaledBitmap(bmp, max, bmp.height * max / bmp.width, true) else bmp
        val out = ByteArrayOutputStream()
        s.compress(Bitmap.CompressFormat.JPEG, 85, out)
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }
}
