package app.velthar.ai

import android.app.ActivityManager
import android.content.Context
import app.velthar.data.tr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.*
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * The voice models a player can put on the phone.
 *
 *  - Pocket TTS (Kyutai), one language each, small or big. It raises its voice for a question and lowers it at the end of a
 *    sentence. Measured on eight German questions (2026-12-23): big +6.3 semitones, small −0.6, Supertonic −3.0.
 *  - Supertonic 3: one light package for every course language, flatter. The only one here for Russian and Japanese.
 *
 * assets/voices.json lists files, sizes and checksums (written by tools/voices/index.py): what was measured is what players get.
 */
object VoicePacks {
    class Part(val name: String, val size: Long, val sha: String)
    /** [lang] null = speaks every course language. */
    class Pack(val id: String, val lang: String?, val big: Boolean, private val base: String, val parts: List<Part>) {
        val mb: Int get() = (parts.sumOf { it.size } / 1_000_000).toInt()
        val pocket: Boolean get() = lang != null
        /** What it needs in memory while speaking, measured with sherpa-onnx 2.0.4. */
        val ramMb: Int get() = if (!pocket) 250 else if (big) 930 else 400
        fun url(p: Part) = base + p.name
    }
    const val LIGHT = "supertonic3"

    @Volatile private var loaded: List<Pack>? = null
    fun all(ctx: Context): List<Pack> = loaded ?: ctx.assets.open("voices.json").use { Json.parseToJsonElement(it.readBytes().decodeToString()) }.jsonArray.map { e ->
        val o = e.jsonObject
        Pack(o["id"]!!.jsonPrimitive.content, o["lang"]?.jsonPrimitive?.contentOrNull, o["big"]?.jsonPrimitive?.booleanOrNull == true, o["base"]!!.jsonPrimitive.content,
            o["files"]!!.jsonArray.map { f -> f.jsonArray.let { Part(it[0].jsonPrimitive.content, it[1].jsonPrimitive.long, it[2].jsonPrimitive.content) } })
    }.also { loaded = it }
    fun pack(ctx: Context, id: String) = all(ctx).first { it.id == id }
    fun of(ctx: Context, lang: String, big: Boolean) = all(ctx).firstOrNull { it.lang == lang && it.big == big }

    // ---------------------------------------------------------------- storage
    fun root(ctx: Context) = File(ctx.filesDir, "voices")
    fun dir(ctx: Context, p: Pack) = File(root(ctx), p.id)
    fun installed(ctx: Context, p: Pack) = File(dir(ctx, p), ".complete").exists()
    fun installed(ctx: Context) = all(ctx).filter { installed(ctx, it) }
    fun delete(ctx: Context, p: Pack) { NaturalVoice.release(); dir(ctx, p).deleteRecursively() }

    /**
     * The model that reads [lang], or null if none on the phone can. With both sizes there, "auto" takes the big one
     * unless it was measured to be slower than the speech it makes on this phone.
     */
    fun best(ctx: Context, lang: String, size: String): Pack? {
        fun have(big: Boolean) = of(ctx, lang, big)?.takeIf { installed(ctx, it) }
        val small = have(false); val big = have(true)
        val own = when {
            small == null || big == null -> big ?: small
            size == "small" -> small
            size == "big" -> big
            else -> if ((Pace.of(ctx, true) ?: 0f) <= Pace.OK) big else small
        }
        return own ?: pack(ctx, LIGHT).takeIf { installed(ctx, it) }
    }

    /** Downloads a pack; an interrupted download goes on where it stopped, and nothing unchecked is ever used. */
    suspend fun install(ctx: Context, pack: Pack, onProgress: (Float) -> Unit) = withContext(Dispatchers.IO) {
        val total = pack.parts.sumOf { it.size }; val dir = dir(ctx, pack)
        var done = 0L
        dir.mkdirs()
        val need = total - dir.listFiles().orEmpty().sumOf { it.length() }
        check(dir.usableSpace > need + 50_000_000) { tr("Zu wenig Speicher: ${need / 1_000_000 + 50} MB werden gebraucht.", "Not enough storage: ${need / 1_000_000 + 50} MB are needed.") }
        for (p in pack.parts) {
            val target = File(dir, p.name); val part = File(target.path + ".part")
            if (target.length() == p.size) { done += p.size; continue }
            if (part.length() > p.size) part.delete()
            if (part.length() < p.size) {
                val c = (app.velthar.ai.Net.open(URL(pack.url(p))) as HttpURLConnection).apply {
                    connectTimeout = 20_000; readTimeout = 60_000
                    if (part.length() > 0) setRequestProperty("Range", "bytes=${part.length()}-")
                }
                try {
                    check(c.responseCode in 200..299) { "HTTP ${c.responseCode}: ${p.name}" }
                    val goOn = c.responseCode == 206
                    var have = if (goOn) part.length() else 0L
                    c.inputStream.use { input -> java.io.FileOutputStream(part, goOn).use { out ->
                        val buf = ByteArray(1 shl 16); var shown = -1
                        while (true) {
                            val n = input.read(buf); if (n < 0) break
                            ensureActive()
                            out.write(buf, 0, n); have += n
                            val pct = ((done + have) * 100 / total).toInt(); if (pct != shown) { shown = pct; onProgress(pct / 100f) }
                        }
                    } }
                } finally { c.disconnect() }
            }
            // Cut off early: what came is kept for the next try. Complete but wrong: it goes.
            check(part.length() >= p.size) { tr("Verbindung abgebrochen", "Connection lost") }
            if (sha256(part) != p.sha) { part.delete(); error(tr("Download beschädigt, bitte noch einmal versuchen.", "The download was damaged, please try again.")) }
            check(part.renameTo(target)) { "rename ${p.name}" }
            done += p.size
        }
        File(dir, ".complete").writeText("ok")
        onProgress(1f)
    }
    private fun sha256(f: File): String {
        val md = MessageDigest.getInstance("SHA-256"); val buf = ByteArray(1 shl 16)
        f.inputStream().use { i -> while (true) { val n = i.read(buf); if (n < 0) break; md.update(buf, 0, n) } }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    /** How fast this phone makes speech, measured while it speaks: seconds of work for one second of sound. */
    object Pace {
        /** Above this the next sentence isn't ready when the last one ends. */
        const val OK = 0.85f
        /** The big model takes this much longer than the small one (0.22 → 0.55 on the test machine). */
        private const val BIG = 2.5f
        private fun prefs(ctx: Context) = ctx.getSharedPreferences("voice-pace", Context.MODE_PRIVATE)
        fun of(ctx: Context, big: Boolean): Float? = prefs(ctx).getFloat(if (big) "big" else "small", 0f).takeIf { it > 0f }
        fun note(ctx: Context, big: Boolean, took: Float) {
            val old = of(ctx, big); prefs(ctx).edit().putFloat(if (big) "big" else "small", if (old == null) took else old * 0.7f + took * 0.3f).apply()
        }
        fun ramMb(ctx: Context): Int = ActivityManager.MemoryInfo().also { (ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(it) }.let { (it.totalMem / 1_000_000).toInt() }
        /** Will the big model keep up on this phone? Null = not known yet, the small one has to speak first. */
        fun bigFits(ctx: Context): Boolean? = if (ramMb(ctx) < 5_200) false else of(ctx, true)?.let { it <= OK } ?: of(ctx, false)?.let { it * BIG <= OK }
    }
}
