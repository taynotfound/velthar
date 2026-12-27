package app.velthar.ui

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.*
import android.graphics.pdf.PdfDocument
import android.text.*
import android.text.style.*
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import app.velthar.R
import app.velthar.ai.Portraits
import app.velthar.data.*
import app.velthar.game.*
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Sets an adventure as a small printed book (A5): title page, the tale with its pictures and throws, the last page. */
internal class BookPrint(private val ctx: Context, private val s: Story, private val hero: String, private val companions: List<String>, private val world: String) {
    /** Where the pages go: a PDF, or pictures for a look at them. */
    interface Press { fun page(n: Int): Canvas; fun done() }
    class Pdf(private val out: File) : Press { private val doc = PdfDocument(); private var open: PdfDocument.Page? = null
        override fun page(n: Int): Canvas { open?.let(doc::finishPage); return doc.startPage(PdfDocument.PageInfo.Builder(W, H, n).create()).also { open = it }.canvas }
        override fun done() { open?.let(doc::finishPage); open = null; try { out.outputStream().use(doc::writeTo) } finally { doc.close() } } }
    class Proof(private val scale: Float) : Press { val pages = mutableListOf<Bitmap>()
        override fun page(n: Int): Canvas { val b = Bitmap.createBitmap((W * scale).toInt(), (H * scale).toInt(), Bitmap.Config.ARGB_8888); pages += b; return Canvas(b).apply { scale(scale, scale) } }
        override fun done() {} }

    private fun font(id: Int) = ResourcesCompat.getFont(ctx, id)!!
    private val roman = font(R.font.literata_regular); private val slanted = font(R.font.literata_italic); private val strong = font(R.font.literata_semibold); private val display = font(R.font.fraunces_semibold)
    private fun ink(f: Typeface, size: Float, c: Int = INK) = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply { typeface = f; textSize = size; color = c }
    private class Face(private val f: Typeface, private val scale: Float = 1f, private val c: Int? = null) : MetricAffectingSpan() {
        override fun updateMeasureState(p: TextPaint) { p.typeface = f; p.textSize *= scale }
        override fun updateDrawState(p: TextPaint) { updateMeasureState(p); c?.let { p.color = it } } }

    private lateinit var press: Press; private lateinit var c: Canvas; private var n = 0; private var y = 0f
    private fun turn(numbered: Boolean = true) { n++; c = press.page(n); c.drawColor(PAPER); y = TOP
        if (numbered) { c.drawText("$n", W / 2f, H - 24f, ink(roman, 8.5f, SOFT).apply { textAlign = Paint.Align.CENTER })
            val head = TextUtils.ellipsize(s.title, ink(slanted, 8.5f, SOFT), W - 2 * SIDE, TextUtils.TruncateAt.END).toString(); c.drawText(head, W / 2f, 28f, ink(slanted, 8.5f, SOFT).apply { textAlign = Paint.Align.CENTER }) } }
    private fun lay(t: CharSequence, p: TextPaint, width: Float = W - 2 * SIDE, align: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL, lead: Float = 1.42f): StaticLayout =
        StaticLayout.Builder.obtain(t, 0, t.length, p, width.toInt()).setAlignment(align).setLineSpacing(0f, lead).setIncludePad(false).setHyphenationFrequency(Layout.HYPHENATION_FREQUENCY_NORMAL).setBreakStrategy(Layout.BREAK_STRATEGY_HIGH_QUALITY).build()
    /** Draws a text across as many pages as it takes, and never leaves a single line of it alone. */
    private fun flow(l: StaticLayout, x: Float = SIDE, after: Float = 6f) { var line = 0
        while (line < l.lineCount) { val from = l.getLineTop(line); var to = line; while (to < l.lineCount && y + l.getLineBottom(to) - from <= END) to++
            val left = l.lineCount - to; if (left == 1 && to - line > 2) to-- ; if (left > 0 && to - line < 2 && y > TOP + 1f) { turn(); continue }
            if (to == line) to = line + 1
            c.save(); c.translate(x, y - from); c.clipRect(-4f, from.toFloat() - 2f, l.width + 4f, l.getLineBottom(to - 1).toFloat() + 1f); l.draw(c); c.restore()
            y += l.getLineBottom(to - 1) - from; line = to; if (line < l.lineCount) turn() }
        y += after }
    private fun centred(t: CharSequence, p: TextPaint, after: Float = 8f, width: Float = W - 2 * SIDE) = flow(lay(t, p, width, Layout.Alignment.ALIGN_CENTER, 1.2f), (W - width) / 2, after)
    /** A line that thins out to both sides of a small diamond. */
    private fun ornament(at: Float, width: Float = 90f) { val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = GOLD; strokeWidth = 0.7f }; val m = W / 2f
        c.drawLine(m - width / 2, at, m - 7, at, p); c.drawLine(m + 7, at, m + width / 2, at, p); c.drawPath(Path().apply { moveTo(m, at - 3.4f); lineTo(m + 3.4f, at); lineTo(m, at + 3.4f); lineTo(m - 3.4f, at); close() }, p) }
    private fun picture(b: Bitmap, box: RectF) { val k = maxOf(box.width() / b.width, box.height() / b.height); val w = box.width() / k; val h = box.height() / k; val l = (b.width - w) / 2; val t = (b.height - h) * 0.35f
        c.drawBitmap(b, Rect(l.toInt(), t.toInt(), (l + w).toInt(), (t + h).toInt()), box, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)); c.drawRect(box, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 0.8f; color = GOLD }) }

    fun print(to: Press): Int { press = to; val parts = StoryBook.parts(s); val images = parts.filterIsInstance<StoryBook.Plate>().map { it.image }.distinct().mapNotNull { i -> Portraits.load(ctx, i, 900)?.let { i to it } }.toMap()
        title(parts.firstNotNullOfOrNull { (it as? StoryBook.Plate)?.let { p -> images[p.image] } } ?: PageCard.paint(viewOf(s.copy(state = GameState())), 900, 620))
        turn(); var first = true; y += 26f
        parts.forEach { when (it) {
            is StoryBook.Told -> { told(it.text, first); first = false }
            is StoryBook.Move -> move(it)
            is StoryBook.Plate -> images[it.image]?.let(::plate)
            is StoryBook.Whisper -> whisper(it)
        } }
        last(); to.done(); return n }

    private fun title(cover: Bitmap?) { turn(numbered = false)
        val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = GOLD; strokeWidth = 1.4f }; c.drawRect(20f, 20f, W - 20f, H - 20f, edge); c.drawRect(24f, 24f, W - 24f, H - 24f, edge.apply { strokeWidth = 0.5f })
        if (cover != null) { picture(cover, RectF(44f, 44f, W - 44f, 292f)); y = 326f } else y = 170f
        ornament(y); y += 20f
        var size = 32f; while (size > 18f && lay(s.title, ink(display, size), W - 100f, Layout.Alignment.ALIGN_CENTER, 1.1f).lineCount > 3) size -= 2f
        centred(s.title, ink(display, size), 10f, W - 100f)
        centred(listOf(label(s.genre), world).filter { it.isNotBlank() }.joinToString(" · "), ink(slanted, 11f, SOFT), 20f, W - 100f)
        val by = if (companions.isEmpty()) hero else tr("$hero\nmit ${StoryBook.people(companions)}", "$hero\nwith ${StoryBook.people(companions)}"); centred(by, ink(strong, 11.5f), 0f, W - 110f)
        val day = SimpleDateFormat(tr("d. MMMM yyyy", "MMMM d, yyyy"), if (Lang.en) Locale.ENGLISH else Locale.GERMAN); val from = day.format(Date(s.messages.firstOrNull { it.time > 0 }?.time ?: s.lastPlayed)); val to = day.format(Date(s.ending?.time ?: s.lastPlayed))
        c.drawText(if (from == to) from else "$from – $to", W / 2f, H - 56f, ink(slanted, 9f, SOFT).apply { textAlign = Paint.Align.CENTER }); c.drawText("VELTHAR", W / 2f, H - 40f, ink(strong, 7.5f, GOLD).apply { textAlign = Paint.Align.CENTER; letterSpacing = 0.3f }) }

    private fun told(text: String, first: Boolean) {
        StoryBook.paragraphs(text).forEachIndexed { i, par -> val (plain, italic) = StoryBook.italics(par); val sp = SpannableString(plain); italic.forEach { sp.setSpan(Face(slanted), it.first, it.last + 1, 0) }
            // The first letter of the tale is an initial; new paragraphs are set in a little, as in print.
            val at = plain.indexOfFirst { it.isLetter() }
            if (first && i == 0 && at == 0 && plain.length > 120) { initial(sp.subSequence(1, sp.length), plain.take(1)); return@forEachIndexed }
            if (i > 0) sp.setSpan(LeadingMarginSpan.Standard(14, 0), 0, plain.length, 0)
            flow(lay(sp, ink(roman, 10.5f)), after = GAP) }
        y += 2f }
    /** An initial over two lines, with the text set round it. */
    private fun initial(rest: CharSequence, letter: String) { val p = ink(display, 41f, GOLD); val wide = p.measureText(letter) + 4f
        val sp = SpannableString(rest); sp.setSpan(object : LeadingMarginSpan.LeadingMarginSpan2 { override fun getLeadingMargin(first: Boolean) = if (first) wide.toInt() else 0; override fun getLeadingMarginLineCount() = 2
            override fun drawLeadingMargin(c: Canvas, p: Paint, x: Int, dir: Int, top: Int, base: Int, bottom: Int, t: CharSequence, start: Int, end: Int, first: Boolean, l: Layout) {} }, 0, sp.length, 0)
        val l = lay(sp, ink(roman, 10.5f)); c.drawText(letter, SIDE - 1f, y + l.getLineBaseline(minOf(1, l.lineCount - 1)), p); flow(l, after = GAP) }
    private fun move(m: StoryBook.Move) { val l = lay("— " + m.text, ink(slanted, 10.5f, WINE), W - 2 * SIDE - 44f); if (y + l.height + 62f > END) turn() else y += 3f
        c.drawLine(SIDE + 14f, y, SIDE + 14f, y + l.height, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = WINE; alpha = 90; strokeWidth = 1f }); flow(l, SIDE + 24f, 3f)
        m.roll?.let { r -> flow(lay(StoryBook.rollLine(r), ink(strong, 8f, if (Checks.end(r).good) GOLD else SOFT), W - 2 * SIDE - 44f), SIDE + 24f, 3f) }; y += 7f }
    /** A quiet word stands in from the edge, a little smaller, under the name it was shared with. */
    private fun whisper(w: StoryBook.Whisper) { val inset = 26f; val wide = W - 2 * SIDE - 2 * inset; val asked = lay("— " + w.asked, ink(slanted, 9.5f, WINE), wide); if (y + asked.height + 70f > END) turn() else y += 6f
        flow(lay(if (w.name.isBlank()) tr("Beiseite", "Aside") else tr("Beiseite mit ${w.name}", "Aside with ${w.name}"), ink(strong, 7.5f, GOLD), wide), SIDE + inset, 4f); flow(asked, SIDE + inset, 3f)
        StoryBook.paragraphs(w.told).forEach { par -> val (plain, italic) = StoryBook.italics(par); val sp = SpannableString(plain); italic.forEach { sp.setSpan(Face(slanted), it.first, it.last + 1, 0) }; flow(lay(sp, ink(roman, 9.5f), wide), SIDE + inset, 3f) }; y += 9f }
    private fun plate(b: Bitmap) { val w = W - 2 * SIDE; val h = (w * b.height / b.width).coerceIn(w * 0.56f, w * 1.15f); if (y + h > END) turn(); picture(b, RectF(SIDE, y + 4f, W - SIDE, y + 4f + h)); y += h + 18f }
    private fun last() { val e = s.ending
        if (e == null) { if (y + 60f > END) turn(); y += 12f; ornament(y); y += 14f; centred(tr("Fortsetzung folgt …", "To be continued …"), ink(slanted, 12f, SOFT)); return }
        turn(); y += 40f; ornament(y); y += 22f; centred(tr("ENDE", "THE END"), ink(strong, 9f, GOLD).apply { letterSpacing = 0.3f }, 6f); centred(e.title, ink(display, 23f), 16f)
        StoryBook.paragraphs(e.text).forEach { flow(lay(StoryBook.italics(it).first, ink(roman, 10.5f)), after = GAP + 3f) }
        if (e.epithet.isNotBlank()) { if (y + 70f > END) turn(); y += 14f; centred(tr("Seitdem nennt man $hero", "Ever since, they call $hero"), ink(slanted, 10f, SOFT), 4f); centred(e.epithet, ink(display, 17f, WINE), 12f) }
        val sum = Endings.numbers(s).joinToString("   ·   ") { "${it.first} ${it.second}" }; if (sum.isNotBlank()) { if (y + 50f > END) turn(); ornament(y + 6f, 60f); y += 20f; centred(sum, ink(roman, 9f, SOFT)) } }

    companion object {
        const val W = 420; const val H = 595; private const val SIDE = 50f; private const val TOP = 48f; private const val END = H - 46f
        private const val GAP = 6.5f       // the last line of a layout comes without its leading: this gives it back
        private const val PAPER = 0xFFFBF6EA.toInt(); private const val INK = 0xFF2C2118.toInt(); private const val SOFT = 0xFF85735C.toInt(); private const val GOLD = 0xFFA9782A.toInt(); private const val WINE = 0xFF8A2F3B.toInt()
        /** Prints the book into a file that may be handed to other apps. */
        fun file(ctx: Context, s: Story, hero: String, companions: List<String>, world: String): File { val dir = File(ctx.cacheDir, "photos").apply { mkdirs(); listFiles()?.filter { it.extension == "pdf" }?.forEach { it.delete() } }
            return File(dir, StoryBook.fileName(s.title)).also { BookPrint(ctx, s, hero, companions, world).print(Pdf(it)) } }
        fun share(ctx: Context, f: File) { val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.updates", f)
            ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("application/pdf").putExtra(Intent.EXTRA_STREAM, uri).apply { clipData = ClipData.newRawUri("", uri); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }, null)) }
    }
}
