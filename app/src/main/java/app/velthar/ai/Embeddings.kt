package app.velthar.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.*
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File

/**
 * Meaning search on top of Recall's word search: "boat" also finds the turn about the ship. The Velthar server
 * turns texts into vectors (Gemini embeddings, 768 numbers); the phone keeps them in a small cache file, so every
 * old message is sent once, and each reply only costs the new ones plus the player's line.
 *
 * Calibrated on real vectors: raw cosine is ~0.65 for everything (the shared "der Spieler sagte …" frame), so
 * vectors are centred on the chat's own mean first. Then a hit needs ≥ 0.12 and a clear lead over the runner-up.
 */
object Embeddings {
    const val DIM = 768
    private const val MAX_CACHE = 4000
    private const val BATCH = 100
    const val MIN_SCORE = 0.12
    const val MIN_LEAD = 0.06

    @Volatile var file: File? = null
    private val cache = object : LinkedHashMap<String, ShortArray>(256, 0.75f, true) {
        override fun removeEldestEntry(e: MutableMap.MutableEntry<String, ShortArray>) = size > MAX_CACHE
    }
    private var loaded = false

    private fun key(s: String) = "${s.hashCode().toUInt().toString(16)}:${s.length}"

    private fun load() {
        if (loaded) return; loaded = true
        val f = file?.takeIf { it.exists() } ?: return
        runCatching {
            DataInputStream(f.inputStream().buffered()).use { inp ->
                repeat(inp.readInt()) { cache[inp.readUTF()] = ShortArray(DIM) { inp.readShort() } }
            }
        }.onFailure { cache.clear(); f.delete() }
    }

    private fun save() {
        val f = file ?: return
        runCatching {
            val tmp = File(f.path + ".part")
            DataOutputStream(tmp.outputStream().buffered()).use { out ->
                out.writeInt(cache.size)
                cache.forEach { (k, v) -> out.writeUTF(k); v.forEach { out.writeShort(it.toInt()) } }
            }
            tmp.renameTo(f)
        }
    }

    private fun quant(v: List<Double>) = ShortArray(DIM) { i -> ((v.getOrElse(i) { 0.0 }).coerceIn(-1.0, 1.0) * 32767).toInt().toShort() }
    private fun vec(s: ShortArray) = DoubleArray(DIM) { s[it] / 32767.0 }

    /** Fetches what is missing (at most one request); returns the vectors it has, by text. */
    private suspend fun vectors(texts: List<String>): Map<String, DoubleArray> = withContext(Dispatchers.IO) {
        synchronized(this@Embeddings) { load() }
        val missing = texts.distinct().filter { synchronized(this@Embeddings) { key(it) !in cache } }.take(BATCH)
        if (missing.isNotEmpty()) {
            val body = buildJsonObject { putJsonArray("input") { missing.forEach { add(app.velthar.game.Grown.clean(it).take(1800)) } }; put("dimensions", DIM) }.toString()
            val got = runCatching {
                Json.parseToJsonElement(VeltharApi.request("POST", "${VeltharApi.V1}/embeddings", body, timeout = 4_000).decodeToString())
                    .jsonObject["data"]!!.jsonArray.map { d -> d.jsonObject["embedding"]!!.jsonArray.map { it.jsonPrimitive.double } }
            }.getOrNull()
            if (got != null && got.size == missing.size) synchronized(this@Embeddings) {
                missing.zip(got).forEach { (t, v) -> cache[key(t)] = quant(v) }
                save()
            }
        }
        synchronized(this@Embeddings) { texts.mapNotNull { t -> cache[key(t)]?.let { t to vec(it) } }.toMap() }
    }

    /** The one old moment that clearly means the same as [query], or nothing. Never throws; gives up after 5 s. */
    suspend fun similar(query: String, docs: List<Recall.Doc>): List<Recall.Doc> = runCatching {
        if (docs.size < 6 || query.isBlank()) return emptyList()
        val v = withTimeoutOrNull(5_000) { vectors(listOf(query) + docs.map { it.text }) } ?: return emptyList()
        val q = v[query] ?: return emptyList()
        val have = docs.filter { it.text in v }
        if (have.size < 6) return emptyList()
        best(q, have.map { v.getValue(it.text) })?.let { listOf(have[it]) }.orEmpty()
    }.getOrDefault(emptyList())

    /** Index of the clear winner among [docs] for [q] after centring on the docs' mean, or null. */
    fun best(q: DoubleArray, docs: List<DoubleArray>): Int? {
        val mean = DoubleArray(q.size) { i -> docs.sumOf { it[i] } / docs.size }
        fun centre(a: DoubleArray): DoubleArray {
            val c = DoubleArray(a.size) { a[it] - mean[it] }
            val n = kotlin.math.sqrt(c.sumOf { it * it }).takeIf { it > 0 } ?: 1.0
            return DoubleArray(c.size) { c[it] / n }
        }
        val cq = centre(q)
        val s = docs.map { d -> centre(d).let { c -> c.indices.sumOf { cq[it] * c[it] } } }
        val order = s.indices.sortedByDescending { s[it] }
        val top = order[0]; val second = order.getOrNull(1)?.let { s[it] } ?: -1.0
        return top.takeIf { s[it] >= MIN_SCORE && s[it] - second >= MIN_LEAD }
    }
}
