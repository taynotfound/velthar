package app.velthar.ai

import app.velthar.data.tr

import android.content.Context
import android.graphics.Bitmap
import com.google.mediapipe.framework.image.BitmapExtractor
import com.google.mediapipe.tasks.vision.imagegenerator.ImageGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.zip.ZipInputStream

/**
 * On-device image generation: Stable Diffusion 1.5 through Google's MediaPipe Image Generator
 * (runs on the phone's GPU, no internet needed once the model is downloaded).
 */
object ImageGen {
    val PRESET get() = LocalModelPreset(
        tr("Stable Diffusion 1.5 (Bilder)", "Stable Diffusion 1.5 (images)"), "sd15-mediapipe.zip",
        "https://huggingface.co/cuesetac/sd15-mediapipe/resolve/main/sd15-mediapipe.zip",
        sizeGb = 2.07, minRamGb = 7.0,
        note = tr("Porträts & Szenenbilder direkt auf dem Handy. Braucht beim Entpacken kurz ~4,5 GB Platz.", "Portraits & scene pictures right on the phone. Briefly needs ~4.5 GB while unpacking."),
        kind = "image",
    )

    private const val DIR = "sd15_bins"
    private val lock = Mutex()
    @Volatile private var generator: ImageGenerator? = null

    fun modelDir(ctx: Context) = File(LocalModels.dir(ctx), DIR)
    fun ready(ctx: Context) = File(modelDir(ctx), ".complete").exists()

    /** Phones that can realistically run it (GPU + RAM). */
    fun capable(d: DeviceInfo) = d.arm64 && !d.lowRamDevice && d.totalRamGb >= PRESET.minRamGb && d.sdk >= 29

    /** Unzips the downloaded archive into models/sd15_bins and removes the zip. */
    suspend fun install(ctx: Context, onProgress: (Float) -> Unit = {}) = withContext(Dispatchers.IO) {
        val zip = File(LocalModels.dir(ctx), PRESET.file)
        require(zip.exists()) { tr("Download nicht gefunden", "Download not found") }
        val out = modelDir(ctx).apply { deleteRecursively(); mkdirs() }
        val total = zip.length().toFloat()
        var read = 0L
        ZipInputStream(zip.inputStream().buffered(1 shl 16)).use { zin ->
            while (true) {
                val e = zin.nextEntry ?: break
                // The archive holds one folder (sd15_bins/…); flatten it.
                val name = e.name.substringAfterLast('/')
                if (e.isDirectory || name.isBlank() || name.contains("..")) continue
                File(out, name).outputStream().use { o ->
                    val buf = ByteArray(1 shl 16)
                    while (true) { val n = zin.read(buf); if (n < 0) break; o.write(buf, 0, n); read += n }
                }
                onProgress((read / (total * 1.05f)).coerceAtMost(0.99f))
            }
        }
        File(out, ".complete").writeText("ok")
        zip.delete()
        onProgress(1f)
    }

    fun delete(ctx: Context) {
        release()
        modelDir(ctx).deleteRecursively()
        File(LocalModels.dir(ctx), PRESET.file).delete()
    }

    fun release() { generator?.close(); generator = null }

    /**
     * Generates a 512×512 image. [steps]: 10 fast … 30 best. Progress is reported per step.
     * The on-device text model is unloaded first so both don't compete for memory.
     */
    suspend fun generate(ctx: Context, prompt: String, steps: Int, seed: Int, onProgress: (Float) -> Unit): Bitmap =
        withContext(Dispatchers.Default) {
            lock.withLock {
                if (!ready(ctx)) throw IllegalStateException(tr("Bildmodell ist noch nicht installiert.", "Image model isn't installed yet."))
                LocalProvider.release()
                val g = generator ?: ImageGenerator.createFromOptions(
                    ctx,
                    ImageGenerator.ImageGeneratorOptions.builder().setImageGeneratorModelDirectory(modelDir(ctx).absolutePath).build(),
                ).also { generator = it }
                g.setInputs(prompt, steps, seed)
                var result: Bitmap? = null
                for (i in 0 until steps) {
                    val last = i == steps - 1
                    val r = g.execute(last)
                    onProgress((i + 1f) / steps)
                    if (last) result = r?.generatedImage()?.let { BitmapExtractor.extract(it) }
                }
                result ?: throw IllegalStateException(tr("Kein Bild erzeugt", "No picture created"))
            }
        }

    // ---------------------------------------------------------------- storage

    fun imagesDir(ctx: Context) = File(ctx.filesDir, "images").apply { mkdirs() }
    fun file(ctx: Context, name: String) = File(imagesDir(ctx), name)

    fun save(ctx: Context, bmp: Bitmap, name: String): String {
        file(ctx, name).outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        return name
    }

    /**
     * Subject first, then a style suffix. No "adult"/"clothed" words here: they make SD 1.5 paint a human
     * even for creature characters (the content rules live in the prompt-writing instructions instead).
     */
    fun finalPrompt(core: String, portrait: Boolean): String =
        // The core (fixed character look first) leads: SD 1.5 only reads ~75 tokens and weighs early words most.
        core.trim().trimEnd(',', '.') + (if (portrait) ", portrait, centered, simple background" else "") +
            ", fantasy art, digital painting, highly detailed, best quality"
}
