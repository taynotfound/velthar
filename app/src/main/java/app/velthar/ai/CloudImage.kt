package app.velthar.ai

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import app.velthar.data.tr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.*
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Pictures from an image model in the cloud via OpenRouter (default: Google's Gemini image model).
 * Much better than SD 1.5 on the phone, and it takes a reference picture: scenes are painted with the
 * character's portrait attached, so Pim looks like Pim in every picture.
 */
object CloudImage {
    // IDs as listed by openrouter.ai/api/v1/models (output modality "image", image input supported).
    const val DEFAULT_MODEL = "google/gemini-3.1-flash-image"
    const val CHEAP_MODEL = "google/gemini-3.1-flash-lite-image"
    const val BEST_MODEL = "google/gemini-3-pro-image"
    private const val URL_CHAT = "https://openrouter.ai/api/v1/chat/completions"

    /** SD tags → a short natural-language brief; image LLMs follow sentences better than tag soup. */
    fun brief(tags: String, portrait: Boolean, hasReference: Boolean): String = buildString {
        append(if (portrait) "Character portrait, centered, simple painterly background. " else "A scene, square composition. ")
        if (hasReference) append("The attached image shows the main character: keep exactly the same species, design, colours and proportions. ")
        append("Content: ").append(tags.replace(Regex(",\\s*(fantasy art|digital painting|highly detailed|best quality)"), "")).append(". ")
        append("Style: rich fantasy digital painting, storybook atmosphere, soft dramatic light. No text, no letters, no watermark, no frame.")
    }

    suspend fun generate(apiKey: String, model: String, prompt: String, reference: Bitmap?): Bitmap = withContext(Dispatchers.IO) {
        val content = buildJsonArray {
            add(buildJsonObject { put("type", "text"); put("text", prompt) })
            reference?.let { ref ->
                add(buildJsonObject {
                    put("type", "image_url")
                    putJsonObject("image_url") { put("url", "data:image/jpeg;base64," + base64(ref)) }
                })
            }
        }
        val body = buildJsonObject {
            put("model", model.ifBlank { DEFAULT_MODEL })
            putJsonArray("messages") { add(buildJsonObject { put("role", "user"); put("content", content) }) }
            putJsonArray("modalities") { add("image"); add("text") }
            putJsonObject("image_config") { put("aspect_ratio", "1:1") }
        }
        val o = Json.parseToJsonElement(post(apiKey, body.toString())).jsonObject
        val msg = o["choices"]?.jsonArray?.firstOrNull()?.jsonObject?.get("message")?.jsonObject
        val url = msg?.get("images")?.jsonArray?.firstNotNullOfOrNull { it.jsonObject["image_url"]?.jsonObject?.get("url")?.jsonPrimitive?.contentOrNull }
            ?: (msg?.get("content") as? JsonArray)?.firstNotNullOfOrNull { it.jsonObject["image_url"]?.jsonObject?.get("url")?.jsonPrimitive?.contentOrNull }
            ?: throw IllegalStateException(
                tr("Das Modell hat kein Bild geliefert", "The model returned no picture") +
                    (msg?.get("content")?.jsonPrimitive?.contentOrNull?.take(120)?.let { ": $it" } ?: ""),
            )
        val bytes = Base64.decode(url.substringAfter("base64,"), Base64.DEFAULT)
        val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: throw IllegalStateException(tr("Bild konnte nicht gelesen werden", "Couldn't read the picture"))
        // Keep files small: 1024 px is plenty on a phone screen.
        if (bmp.width > 1024) Bitmap.createScaledBitmap(bmp, 1024, bmp.height * 1024 / bmp.width, true) else bmp
    }

    private fun base64(bmp: Bitmap): String {
        val s = if (bmp.width > 512) Bitmap.createScaledBitmap(bmp, 512, bmp.height * 512 / bmp.width, true) else bmp
        val out = ByteArrayOutputStream()
        s.compress(Bitmap.CompressFormat.JPEG, 85, out)
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }

    /** The Velthar server paints no pictures right now (free-only mode or no key there). */
    class NoServerPictures : IllegalStateException("Velthar server paints no pictures")

    /** Without an own key the picture is painted through the Velthar server (it picks the image model). */
    private fun post(apiKey: String, body: String): String {
        if (apiKey.isBlank()) return try { VeltharApi.request("POST", VeltharApi.V1 + "/chat/completions", body, 180_000).decodeToString() }
            catch (e: VeltharApi.ApiException) { throw if (e.code == 503) NoServerPictures() else IllegalStateException("Velthar-Server: " + e.message) }
        val c = (app.velthar.ai.Net.open(URL(URL_CHAT)) as HttpURLConnection).apply {
            requestMethod = "POST"; connectTimeout = 20_000; readTimeout = 180_000; doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Authorization", "Bearer $apiKey")
            setRequestProperty("X-Title", "Velthar")
        }
        try {
            c.outputStream.use { it.write(body.toByteArray()) }
            val code = c.responseCode
            val text = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                val m = runCatching { Json.parseToJsonElement(text).jsonObject["error"]?.jsonObject?.get("message")?.jsonPrimitive?.contentOrNull }.getOrNull()
                throw IllegalStateException("OpenRouter ($code): " + (m ?: text.take(160)) + if (code == 402) tr(" – Guthaben aufladen oder Bilder auf dem Handy malen.", " – top up credit or paint on the phone.") else "")
            }
            return text
        } catch (e: IOException) {
            throw IllegalStateException(tr("Netzwerkfehler: ", "Network error: ") + e.message)
        } finally { c.disconnect() }
    }
}
