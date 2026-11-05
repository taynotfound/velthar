package app.velthar.ai

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import app.velthar.data.tr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Free cloud pictures without account or key: Pollinations' public image endpoint
 * (currently NVIDIA's Sana model; tested 2026-11-05: ~4 s for 768 px, watermark in the corner).
 * No reference image, no guarantees – anonymous use is rate-limited and may change.
 */
object FreeImage {
    private const val BASE = "https://image.pollinations.ai/prompt/"

    suspend fun generate(prompt: String, seed: Int): Bitmap = withContext(Dispatchers.IO) {
        // Long prompts make long URLs; the look and setting come first, so cutting the tail is safe.
        val p = URLEncoder.encode(prompt.take(700), "UTF-8").replace("+", "%20")
        val url = URL("$BASE$p?width=768&height=768&seed=$seed&nologo=true&referrer=velthar")
        val c = (url.openConnection() as HttpURLConnection).apply { connectTimeout = 20_000; readTimeout = 120_000 }
        try {
            val code = c.responseCode
            if (code == 429) throw IllegalStateException(tr("Der Gratis-Bilddienst ist gerade ausgelastet. Warte ein paar Sekunden und versuch es nochmal.", "The free picture service is busy. Wait a few seconds and try again."))
            if (code !in 200..299 || c.contentType?.startsWith("image/") != true)
                throw IllegalStateException(tr("Gratis-Bilddienst nicht erreichbar", "Free picture service unavailable") + " ($code)")
            val bytes = c.inputStream.use { it.readBytes() }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: throw IllegalStateException(tr("Bild konnte nicht gelesen werden", "Couldn't read the picture"))
        } catch (e: IOException) {
            throw IllegalStateException(tr("Netzwerkfehler: ", "Network error: ") + e.message)
        } finally { c.disconnect() }
    }
}
