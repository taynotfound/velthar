package app.velthar.ai

import android.content.Context
import android.util.Base64
import app.velthar.data.Character
import app.velthar.data.Lang
import app.velthar.data.tr
import kotlinx.serialization.json.*
import java.io.Closeable
import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Voices from the internet, for players who choose them: they act, but the text leaves the phone.
 *
 * Either through the Velthar server (free models only, small daily quota shared by all) or straight from the phone with the
 * player's own Gemini or OpenRouter key. Sound arrives as a stream of 16-bit samples, so speech starts at the first piece.
 * Whatever goes wrong before that, the voice on the phone takes over ([NaturalVoice.speak]).
 */
object OnlineVoice {
    /** [key] = the provider whose own API key it needs; null = our server. */
    class Choice(val id: String, val label: String, val note: String, val key: String? = null)
    val CHOICES get() = listOf(
        Choice("auto", tr("Automatisch", "Automatic"), tr("Nimmt die beste freie Stimme, die gerade erreichbar ist.", "Takes the best free voice available right now.")),
        Choice("gemini", "Google Gemini", tr("Spielt Gefühle und Regieanweisungen aus. Gratis über den Velthar-Server.", "Acts out feelings and stage directions. Free through the Velthar server.")),
        Choice("fish", "Fish Audio", tr("Lebendig, mit denselben zehn Stimmen wie offline. Gratis über den Velthar-Server.", "Lively, with the same ten voices as offline. Free through the Velthar server.")),
        Choice("heygen", "HeyGen", tr("Ruhige Vorlesestimmen. Gratis über den Velthar-Server.", "Calm reading voices. Free through the Velthar server.")),
        Choice("own-gemini", tr("Gemini, dein Schlüssel", "Gemini, your key"), tr("Eigenes Gratis-Kontingent bei Google, unabhängig von anderen Spielern.", "Your own free quota at Google, independent of other players."), "gemini"),
        Choice("own-eleven", tr("ElevenLabs, dein Schlüssel", "ElevenLabs, your key"), tr("Eleven v4 über deinen OpenRouter-Schlüssel. Kostet dich etwa 8 US-Cent je 1000 Zeichen.", "Eleven v4 through your OpenRouter key. Costs you about 8 US cents per 1000 characters."), "openrouter"),
        Choice("own-eleven-turbo", tr("ElevenLabs Turbo, dein Schlüssel", "ElevenLabs Turbo, your key"), tr("Schneller und halb so teuer: etwa 4 US-Cent je 1000 Zeichen.", "Faster at half the price: about 4 US cents per 1000 characters."), "openrouter"),
    )

    private const val GEMINI = "https://generativelanguage.googleapis.com/v1beta/interactions"
    private const val OPENROUTER = "https://openrouter.ai/api/v1/audio/speech"
    internal val GEMINI_MODELS = listOf("gemini-3.8-flash-tts", "gemini-3.8-flash-lite-tts")
    /** The ten voices in the provider's own cast; server/speech.js has the same list for Gemini. */
    private val GEMINI_CAST = mapOf("f1" to "Aoede", "f2" to "Leda", "f3" to "Vindemiatrix", "f4" to "Laomedeia", "f5" to "Gacrux", "m1" to "Orus", "m2" to "Enceladus", "m3" to "Alnilam", "m4" to "Charon", "m5" to "Algenib")
    private val ELEVEN_CAST = mapOf("f1" to "sarah", "f2" to "jessica", "f3" to "lily", "f4" to "laura", "f5" to "alice", "m1" to "liam", "m2" to "bill", "m3" to "daniel", "m4" to "george", "m5" to "brian")

    data class Order(val provider: String, val keys: Map<String, String>)

    /** How a line is to be said: the stage directions in front of and between the words ("*flüstert*"), short. */
    fun style(c: Character?, text: String, narrator: Boolean): String {
        if (narrator) return tr("lebendig erzählt wie in einem Hörbuch", "told vividly, like an audiobook")
        val acts = Regex("\\*([^*]{3,})\\*").findAll(text).map { it.groupValues[1].replace(Regex("\\s+"), " ").trim() }.toList()
        // Only what one can hear: a nod or a look out of the window tells the voice nothing.
        val heard = acts.filter { HEARD.containsMatchIn(it) }.joinToString(", ") { it.take(70) }
        return heard.take(150)
    }
    private val HEARD = Regex("flüster|leis|laut|ruf|schrei|lach|kicher|grins|lächel|seufz|schluchz|wein|tränen|zitter|stotter|murmel|brumm|knurr|zisch|hauch|sanft|zärtlich|streng|kalt|wütend|zornig|traurig|fröhlich|aufgeregt|ängstlich|müde|gähn|spött|neck|" +
        "atem|räusper|singt|sing |stimme|whisper|soft|quiet|loud|shout|scream|laugh|giggl|chuckl|grin|smil|sigh|sob|cry|tear|trembl|stutter|mutter|growl|hiss|breath|gentl|tender|stern|cold|angr|furious|sad|cheer|excited|afraid|scared|tired|yawn|mock|teas|voice", RegexOption.IGNORE_CASE)

    /** An open stream of sound. */
    class Stream(val rate: Int, val by: String, private val input: InputStream, private val owner: Closeable) : Closeable {
        /** The next piece (about a fifth of a second), or null at the end. */
        fun next(): FloatArray? {
            val buf = ByteArray(rate / 5 * 2); var n = 0
            while (n < buf.size) { val r = input.read(buf, n, buf.size - n); if (r < 0) break; n += r }
            if (n < 2) return null
            return FloatArray(n / 2) { i -> ((buf[2 * i].toInt() and 255) or (buf[2 * i + 1].toInt() shl 8)) / 32768f }
        }
        override fun close() { runCatching { owner.close() } }
    }

    /** Asks for [text] in the voice [s]; returns once sound is coming. Throws if there is none. */
    fun open(s: NaturalVoice.Speaker, text: String, style: String, o: Order): Stream {
        val own = o.keys["gemini"].orEmpty()
        return when (o.provider) {
            "own-gemini" -> gemini(s, text, style, own)
            "own-eleven", "own-eleven-turbo" -> eleven(s, text, style, o)
            // One's own Gemini key has its own quota: it is asked first, the shared one stays for others.
            "auto" -> if (own.isBlank()) server(s, text, style, "auto") else runCatching { gemini(s, text, style, own) }.getOrElse { server(s, text, style, "auto") }
            else -> server(s, text, style, o.provider)
        }
    }

    private fun server(s: NaturalVoice.Speaker, text: String, style: String, provider: String): Stream {
        val c = post(VeltharApi.V1 + "/speech", mapOf("X-Velthar-Device" to VeltharApi.deviceId), buildJsonObject { put("text", text); put("voice", s.id); put("style", style); put("provider", provider); put("lang", if (Lang.en) "en" else "de") })
        return raw(c, c.getHeaderField("X-Velthar-Voice").orEmpty(), 24_000)
    }

    private fun gemini(s: NaturalVoice.Speaker, text: String, style: String, key: String): Stream {
        var last: Exception? = null
        for (model in GEMINI_MODELS) try {
            val c = post(GEMINI, mapOf("x-goog-api-key" to key), buildJsonObject {
                put("model", model); put("stream", true); put("store", false)
                putJsonArray("input") { addJsonObject { put("type", "user_input"); putJsonArray("content") { addJsonObject {
                    put("type", "text"); put("text", text)
                    if (style.isNotBlank()) putJsonArray("annotations") { addJsonObject { put("type", "speech_metadata"); put("style", style) } }
                } } } }
                putJsonObject("response_format") { put("type", "audio") }
                putJsonObject("generation_config") { putJsonArray("speech_config") { addJsonObject { put("voice", GEMINI_CAST.getValue(s.id)) } } }
            })
            val sound = Events(c.inputStream).buffered()
            sound.mark(8); if (sound.read() < 0) throw LlmException(tr("Gemini hat keinen Ton geschickt", "Gemini sent no sound")); sound.reset()
            return Stream(24_000, "gemini", sound) { c.disconnect() }
        } catch (e: Exception) { last = e }
        throw last!!
    }

    private fun eleven(s: NaturalVoice.Speaker, text: String, style: String, o: Order): Stream {
        val c = post(OPENROUTER, mapOf("Authorization" to "Bearer " + o.keys["openrouter"].orEmpty()), buildJsonObject {
            put("model", if (o.provider == "own-eleven") "elevenlabs/eleven-v4" else "elevenlabs/eleven-v4-turbo")
            put("input", if (style.isBlank()) text else "[$style] $text"); put("voice", ELEVEN_CAST.getValue(s.id)); put("response_format", "pcm")
        })
        return raw(c, "elevenlabs", 24_000)
    }

    private fun raw(c: HttpURLConnection, by: String, rate: Int): Stream {
        val type = c.contentType.orEmpty()
        if ("json" in type || "text" in type) { c.disconnect(); throw LlmException(tr("Unerwartete Antwort der Stimme", "Unexpected reply from the voice")) }
        return Stream(Regex("rate=(\\d+)").find(type)?.groupValues?.get(1)?.toInt() ?: rate, by, c.inputStream.buffered()) { c.disconnect() }
    }

    private fun post(url: String, headers: Map<String, String>, body: JsonObject): HttpURLConnection {
        val c = (app.velthar.ai.Net.open(URL(url)) as HttpURLConnection).apply {
            requestMethod = "POST"; connectTimeout = 8_000; readTimeout = 25_000; doOutput = true
            setRequestProperty("Content-Type", "application/json"); headers.forEach { (k, v) -> setRequestProperty(k, v) }
        }
        try {
            c.outputStream.use { it.write(body.toString().toByteArray()) }
            val code = c.responseCode
            if (code !in 200..299) throw LlmException("HTTP $code " + c.errorStream?.use { it.readBytes().decodeToString().take(200) }.orEmpty())
            return c
        } catch (e: Exception) { c.disconnect(); throw e }
    }

    /** The sound inside Gemini's event stream: base64 pieces in "data:" lines. */
    internal class Events(input: InputStream) : InputStream() {
        private val lines = input.bufferedReader(); private var piece = ByteArray(0); private var at = 0
        private fun fill(): Boolean {
            while (at >= piece.size) {
                val l = lines.readLine() ?: return false
                if (!l.startsWith("data:")) continue
                val o = runCatching { Json.parseToJsonElement(l.substring(5)) as? JsonObject }.getOrNull() ?: continue
                (o["error"] as? JsonObject)?.let { throw java.io.IOException(it["message"]?.jsonPrimitive?.contentOrNull ?: "error") }
                val d = o["delta"] as? JsonObject ?: continue
                if (d["type"]?.jsonPrimitive?.contentOrNull != "audio") continue
                piece = Base64.decode(d["data"]?.jsonPrimitive?.contentOrNull ?: continue, Base64.DEFAULT); at = 0
            }
            return true
        }
        override fun read(): Int = if (fill()) piece[at++].toInt() and 255 else -1
        override fun read(b: ByteArray, off: Int, len: Int): Int {
            if (len == 0) return 0; if (!fill()) return -1
            val n = minOf(len, piece.size - at); piece.copyInto(b, off, at, at + n); at += n; return n
        }
        override fun close() = lines.close()
    }

    // ---------------------------------------------------------------- memory: hearing a line again costs nothing
    private const val KEEP = 40_000_000L
    private fun box(ctx: Context) = File(ctx.cacheDir, "voice").apply { mkdirs() }
    internal fun name(s: NaturalVoice.Speaker, text: String, style: String, o: Order) =
        MessageDigest.getInstance("SHA-256").digest("${s.id}|${o.provider}|$style|$text".toByteArray()).joinToString("") { "%02x".format(it) }.take(40)
    /** Sound heard before, or null. */
    fun remembered(ctx: Context, name: String): Stream? {
        val f = box(ctx).listFiles { f -> f.name.startsWith("$name-") && f.name.endsWith(".pcm") }?.firstOrNull() ?: return null
        f.setLastModified(System.currentTimeMillis())
        val i = f.inputStream().buffered(); return Stream(f.name.substringAfter('-').substringBefore('.').toInt(), "cache", i, i)
    }
    /** Writes along while a line plays; kept only once it is whole. */
    class Recorder(private val ctx: Context, private val name: String, private val rate: Int) {
        private val tmp = File(box(ctx), "$name.part"); private val out = tmp.outputStream().buffered()
        fun add(a: FloatArray) { val b = ByteArray(a.size * 2); a.forEachIndexed { i, x -> val v = (x * 32768f).toInt().coerceIn(-32768, 32767); b[2 * i] = v.toByte(); b[2 * i + 1] = (v shr 8).toByte() }; out.write(b) }
        fun keep() {
            out.close(); tmp.renameTo(File(box(ctx), "$name-$rate.pcm"))
            var sum = 0L
            box(ctx).listFiles().orEmpty().sortedByDescending { it.lastModified() }.forEach { f -> sum += f.length(); if (sum > KEEP) f.delete() }
        }
        fun drop() { runCatching { out.close() }; tmp.delete() }
    }
}
