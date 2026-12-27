package app.velthar.ui

import android.content.Context
import android.graphics.*
import android.text.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.content.res.ResourcesCompat
import app.velthar.R
import app.velthar.data.*

/** One page of an adventure, or one thing somebody said, as a picture to pass on: the place or the face above, the words below. */
internal object PageCard {
    const val W = 1080; const val ART = 560; private const val SIDE = 84f
    private const val PAPER = 0xFFFBF6EA.toInt(); private const val INK = 0xFF2C2118.toInt(); private const val SOFT = 0xFF85735C.toInt(); private const val GOLD = 0xFFA9782A.toInt()

    /** The painted place as a picture of its own. */
    fun paint(v: View, w: Int, h: Int): Bitmap { val img = androidx.compose.ui.graphics.ImageBitmap(w, h); CanvasDrawScope().draw(Density(w / 360f), LayoutDirection.Ltr, androidx.compose.ui.graphics.Canvas(img), Size(w.toFloat(), h.toFloat())) { paintView(v) }; return img.asAndroidBitmap() }

    /** Where a page plays: the last one where the story is now, an older one where its own words say. */
    fun viewAt(s: Story, m: ChatMessage): View { val now = viewOf(s); if (m === s.messages.lastOrNull { it.role == "assistant" }) return now; m.place?.let { viewOf(it, s.worldId) }?.let { return it }; val r = roomFor(m.text) ?: return now
        return View(r, nightFor(m.text) ?: now.night, weatherFor(m.text), s.worldId, Math.floorMod(m.time.toInt(), 10_000)) }

    /** As much of [t] as makes one card: whole sentences from the start. */
    fun excerpt(t: String, most: Int = 820): String { val x = t.trim().replace(Regex("\n{3,}"), "\n\n"); if (x.length <= most) return x; val cut = x.take(most); val end = Regex("[.!?…][“\"»]?(?=\\s)").findAll(cut).lastOrNull()?.range?.last
        return if (end != null && end > most / 2) cut.take(end + 1).let { if (it.count { c -> c == '*' } % 2 == 1) "$it*" else it } else cut.substringBeforeLast(' ') + " …" }

    /** [t] with its *gestures* set in italics, the stars gone. */
    private fun set(ctx: Context, t: String): SpannableStringBuilder { val slanted = ResourcesCompat.getFont(ctx, R.font.literata_italic)!!; val b = SpannableStringBuilder()
        t.split('*').forEachIndexed { i, part -> val a = b.length; b.append(part); if (i % 2 == 1) b.setSpan(object : android.text.style.MetricAffectingSpan() { override fun updateDrawState(p: TextPaint) { p.typeface = slanted; p.color = SOFT }; override fun updateMeasureState(p: TextPaint) { p.typeface = slanted } }, a, b.length, 0) }; return b }

    fun make(ctx: Context, art: Bitmap, title: String, under: String, text: String, high: Int = ART): Bitmap {
        val words = set(ctx, excerpt(text)); val roman = ResourcesCompat.getFont(ctx, R.font.literata_regular)!!; val display = ResourcesCompat.getFont(ctx, R.font.fraunces_semibold)!!
        val ink = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = roman; color = INK; textSize = if (words.length < 160) 50f else if (words.length < 420) 42f else 36f }
        val body = StaticLayout.Builder.obtain(words, 0, words.length, ink, (W - 2 * SIDE).toInt()).setLineSpacing(0f, 1.42f).setBreakStrategy(Layout.BREAK_STRATEGY_HIGH_QUALITY).build()
        val head = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = display; color = 0xFFFFF8EA.toInt(); textSize = 62f }.also { p -> p.measureText(title).let { if (it > W - 2 * SIDE) p.textSize *= (W - 2 * SIDE) / it } }
        val small = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = ResourcesCompat.getFont(ctx, R.font.literata_italic); color = SOFT; textSize = 30f }
        val out = Bitmap.createBitmap(W, (high + 72 + body.height + 150).coerceAtLeast(W), Bitmap.Config.ARGB_8888); val c = Canvas(out); c.drawColor(PAPER)
        // The art fills its window; below the middle first, so a portrait keeps its face.
        val k = maxOf(W / art.width.toFloat(), high / art.height.toFloat()); val sw = W / k; val sh = high / k; val l = (art.width - sw) / 2; val t = (art.height - sh) * 0.22f
        c.drawBitmap(art, Rect(l.toInt(), t.toInt(), (l + sw).toInt(), (t + sh).toInt()), Rect(0, 0, W, high), Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
        c.drawRect(0f, high * 0.42f, W.toFloat(), high.toFloat(), Paint().apply { shader = LinearGradient(0f, high * 0.42f, 0f, high.toFloat(), 0, 0xD9120C08.toInt(), Shader.TileMode.CLAMP) })
        c.drawText(title, SIDE, high - (if (under.isBlank()) 44f else 86f), head); if (under.isNotBlank()) c.drawText(TextUtils.ellipsize(under, TextPaint(small), W - 2 * SIDE, TextUtils.TruncateAt.END).toString(), SIDE, high - 38f, Paint(small).apply { color = 0xFFE9CF9A.toInt() })
        c.drawRect(0f, high.toFloat(), W.toFloat(), high + 5f, Paint().apply { color = GOLD })
        // Little to say: the words stand in the middle of what is left.
        val room = out.height - high - 72f - 150f; c.save(); c.translate(SIDE, high + 72f + (room - body.height).coerceAtLeast(0f) / 2); body.draw(c); c.restore()
        val y = out.height - 58f; val gold = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = GOLD; strokeWidth = 2f }; c.drawLine(SIDE, y - 44f, W - SIDE, y - 44f, gold); small.textAlign = Paint.Align.LEFT; c.drawText(app.velthar.ui.street.Postcard.today(), SIDE, y, small); small.textAlign = Paint.Align.RIGHT; small.typeface = display; small.color = GOLD; c.drawText("Velthar", W - SIDE, y, small)
        return out }

    fun ofStory(ctx: Context, s: Story, m: ChatMessage) = make(ctx, paint(viewAt(s, m), W, ART), s.title, if (m === s.messages.lastOrNull { it.role == "assistant" }) listOf(s.state.location, s.state.time).filter { it.isNotBlank() }.joinToString(" · ") else m.place?.let { listOf(it.place, it.time).filter { x -> x.isNotBlank() }.joinToString(" · ") } ?: label(s.genre), m.text)
    fun ofWords(ctx: Context, c: Character, m: ChatMessage): Bitmap { val face = (c.portrait ?: app.velthar.ai.Portraits.forTemplate(c.fromTemplate))?.let { app.velthar.ai.Portraits.load(ctx, it, W) }; return make(ctx, face ?: paint(View(Room.CHAMBER, 0.7f, Weather.CLEAR, "velthar", visualSeed(c.id)), W, ART), c.name, c.tagline, m.text, if (face != null) 760 else ART) }
}

/** Opens the share sheet as soon as the picture is there. */
@Composable
internal fun ShareWhenDone(vm: app.velthar.AppViewModel) { val ctx = androidx.compose.ui.platform.LocalContext.current; val b = vm.sharing; LaunchedEffect(b) { if (b != null) { vm.sharing = null; runCatching { app.velthar.ui.street.Postcard.share(ctx, b) } } } }
