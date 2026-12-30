package app.velthar.stickers

import android.content.ContentProvider
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.random.Random

/** The rules are WhatsApp's own (StickerPackValidator in github.com/WhatsApp/stickers) and Telegram's import page. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class StickerTest {
    private val ctx: Context = ApplicationProvider.getApplicationContext()
    private val drawn = Motif.entries.toSet() - Motif.PORTRAIT
    private val cast = listOf(Cast("Erishti", 0xFF4A78B8.toInt(), 0xFFB5462E.toInt(), 0xFFF6D3B8.toInt(), true, "a.png"), Cast("Brandt", null, null, null, null, null))
    private fun pack(n: Int, seed: Int = 4, now: Long = 1000L) = StickerPacks.save(ctx, "Velthar 1", StickerArt.roll(n, Random(seed), drawn, cast).map { StickerArt.paint(it, cast) to it }, "me", now)
    private lateinit var provider: ContentProvider
    @Before fun up() { File(ctx.filesDir, "stickers").deleteRecursively(); provider = Robolectric.buildContentProvider(StickerProvider::class.java).create(StickerProvider.authority(ctx)).get() }
    private fun uri(path: String) = Uri.parse("content://${StickerProvider.authority(ctx)}/$path")

    @Test fun rollsVary() {
        val r = StickerArt.roll(30, Random(1), drawn, cast)
        assertEquals(30, r.map { it.motif to it.mood }.distinct().size); assertEquals(Mood.entries.toSet(), r.map { it.mood }.toSet()); assertEquals(drawn, r.map { it.motif }.toSet())
        assertNotEquals(r, StickerArt.roll(30, Random(2), drawn, cast)); assertEquals(r, StickerArt.roll(30, Random(1), drawn, cast))
    }
    @Test fun portraitsOnlyOfPeopleWhoHaveOne() {
        val r = StickerArt.roll(9, Random(1), setOf(Motif.PORTRAIT), cast); assertTrue(r.all { it.motif == Motif.PORTRAIT && it.who == "Erishti" })
        assertTrue(StickerArt.roll(9, Random(1), setOf(Motif.PORTRAIT), cast.drop(1)).none { it.motif == Motif.PORTRAIT })
    }
    @Test fun everyStickerIsCutOutAndTouchesNoEdge() {
        val dir = File("build/outputs/stickers").apply { mkdirs() }; val face = Bitmap.createBitmap(300, 400, Bitmap.Config.ARGB_8888).apply { eraseColor(0xFF80A0C0.toInt()) }
        for (m in Motif.entries) for (mood in Mood.entries) {
            val r = Recipe(m, mood, mood.words.maxBy { it.length }, m.ordinal * 31 + mood.ordinal, "Erishti"); val b = StickerArt.paint(r, cast, face); val px = IntArray(512 * 512); b.getPixels(px, 0, 512, 0, 0, 512, 512)
            assertEquals(512, b.width); assertEquals(512, b.height); assertTrue("$r is empty", px.count { Color.alpha(it) == 255 } > 60_000)
            for (i in 0 until 512) for (at in intArrayOf(i, 511 * 512 + i, i * 512, i * 512 + 511)) assertEquals("$r touches the edge at ${at % 512},${at / 512}", 0, Color.alpha(px[at]))
            File(dir, "%02d-%02d.png".format(m.ordinal, mood.ordinal)).outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
    @Test fun aPackMeetsWhatsAppsRules() {
        val p = pack(30); assertEquals(listOf(p), StickerPacks.all(ctx)); assertTrue(p.id.matches(Regex("[A-Za-z0-9_.,' -]+"))); assertTrue(p.stickers.size in 3..30)
        val c = provider.query(uri("metadata/${p.id}"), null, null, null, null)!!; assertEquals(1, c.count); c.moveToFirst()
        val col = { n: String -> c.getString(c.getColumnIndexOrThrow(n)) }; assertEquals(p.id, col("sticker_pack_identifier")); assertEquals("Velthar 1", col("sticker_pack_name")); assertEquals("Velthar", col("sticker_pack_publisher")); assertEquals("0", col("animated_sticker_pack")); assertEquals("1", col("image_data_version"))
        val tray = provider.openAssetFile(uri("stickers_asset/${p.id}/${col("sticker_pack_icon")}"), "r")!!.createInputStream().readBytes(); assertTrue(tray.size < StickerPacks.MAX_TRAY); BitmapFactory.decodeByteArray(tray, 0, tray.size).let { assertEquals(96, it.width); assertEquals(96, it.height) }
        val s = provider.query(uri("stickers/${p.id}"), null, null, null, null)!!; assertEquals(30, s.count)
        while (s.moveToNext()) {
            val name = s.getString(s.getColumnIndexOrThrow("sticker_file_name")); val data = provider.openAssetFile(uri("stickers_asset/${p.id}/$name"), "r")!!.createInputStream().readBytes()
            assertTrue("$name: ${data.size}", data.size < StickerPacks.MAX_STICKER); assertEquals("WEBP", String(data, 8, 4)); BitmapFactory.decodeByteArray(data, 0, data.size).let { assertEquals(512, it.width); assertEquals(512, it.height); assertTrue(it.hasAlpha()) }
            assertTrue(s.getString(s.getColumnIndexOrThrow("sticker_emoji")).split(",").size in 1..3); assertTrue(s.getString(s.getColumnIndexOrThrow("sticker_accessibility_text")).length <= 125)
        }
        assertEquals("image/webp", provider.getType(uri("stickers_asset/${p.id}/0.webp"))); assertEquals("image/png", provider.getType(uri("stickers_asset/${p.id}/tray.png")))
    }
    @Test fun theProviderGivesNothingElseAway() {
        val p = pack(3); for (name in listOf("pack.json", "..%2F..%2Fdata.json", "9.webp")) assertNull(name, provider.openAssetFile(uri("stickers_asset/${p.id}/$name"), "r"))
        assertNull(provider.openAssetFile(uri("stickers_asset/${p.id}/0.webp"), "rw")); assertEquals(0, provider.query(uri("metadata/other"), null, null, null, null)!!.count)
        val info = ctx.packageManager.resolveContentProvider(StickerProvider.authority(ctx), 0)!!; assertTrue(info.exported); assertEquals("com.whatsapp.sticker.READ", info.readPermission)
    }
    @Test fun messengersGetWhatTheyAskFor() {
        val p = pack(3); assertNull(StickerPacks.whatsApp(ctx, p)); assertNull(StickerPacks.telegram(ctx, p))
        shadowOf(ctx.packageManager).installPackage(PackageInfo().apply { packageName = "com.whatsapp"; applicationInfo = ApplicationInfo().also { it.packageName = "com.whatsapp" } })
        val w = StickerPacks.whatsApp(ctx, p)!!; assertEquals("com.whatsapp", w.`package`); assertEquals(p.id, w.getStringExtra("sticker_pack_id")); assertEquals(StickerProvider.authority(ctx), w.getStringExtra("sticker_pack_authority"))
        @Suppress("DEPRECATION") val many = StickerPacks.share(ctx, p).getParcelableExtra<Intent>(Intent.EXTRA_INTENT)!!; assertEquals(Intent.ACTION_SEND_MULTIPLE, many.action); assertEquals(3, many.clipData!!.itemCount); assertTrue(many.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
        ctx.contentResolver.openInputStream(StickerPacks.uri(ctx, p, p.stickers[0]))!!.use { assertTrue(it.readBytes().isNotEmpty()) }
    }
    /** What you live through goes into one album: every event once, and messengers only hear of it once there are three. */
    @Test fun memoriesFillAnAlbum() {
        fun keep(key: String, now: Long = 50L, owner: String = "me") = Recipe(Motif.FIGURE, Mood.PARTY, "Stufe 5!", 3, "Erishti", "⭐", "27.12.2026").let { r -> StickerPacks.remember(ctx, owner, key, { StickerArt.paint(r, cast) }, r, now) }
        assertEquals(1, keep("level:5")!!.stickers.size); assertNull("twice the same", keep("level:5")); assertEquals(1, StickerPacks.kept(ctx).size); assertTrue(StickerPacks.all(ctx).isEmpty())
        keep("level:6"); keep("visit:x"); val a = StickerPacks.all(ctx).single(); assertTrue(a.album); assertEquals(listOf("level:5", "level:6", "visit:x"), a.stickers.map { it.key })
        provider.query(uri("metadata"), null, null, null, null)!!.use { it.moveToFirst(); assertEquals("a grown album is a new version for WhatsApp", "3", it.getString(it.getColumnIndexOrThrow("image_data_version"))) }
        assertEquals("everyone has their own", 1, keep("level:5", 60L, "you")!!.stickers.size)
        for (i in 0 until 28) keep("n:$i", 1000L + i); assertEquals(listOf(1, 30), StickerPacks.kept(ctx).filter { it.owner == "me" }.map { it.stickers.size }.sorted())
        a.stickers.forEach { assertTrue(StickerPacks.file(ctx, a.id, it.file).length() in 1000 until StickerPacks.MAX_STICKER) }
    }
    @Test fun halfWrittenAndDeletedPacksAreGone() { val a = pack(3, now = 1); pack(3, now = 2); File(File(ctx.filesDir, "stickers/velthar-3").apply { mkdirs() }, "0.webp").writeText("x"); assertEquals(listOf("velthar-2", "velthar-1"), StickerPacks.all(ctx).map { it.id }); StickerPacks.delete(ctx, a); assertEquals(1, StickerPacks.all(ctx).size) }

    @Test fun gifsAreOneOfAKind() { val all = (1L..400L).map { Gifs.roll(it * 7_919_113) }; assertEquals(Rare.entries.toSet(), all.map { it.rare }.toSet()); assertEquals(Move.entries.toSet(), all.map { it.move }.toSet()); assertTrue(all.count { it.rare == Rare.COMMON } > 180)
        assertEquals("the same number must stay the same picture for ever", Gifs.roll(123_456_789L), Gifs.roll(123_456_789L)); val out = System.getenv("VELTHAR_STREET")
        for (r in Rare.entries) { val g = all.first { it.rare == r }; val b = Gifs.file(g); assertEquals("GIF89a", String(b, 0, 6)); assertEquals(0x3B, b.last().toInt()); assertTrue("${b.size}", b.size in 20_000..1_500_000); if (out != null) File(out, "gif_$r.gif").writeBytes(b)
            val back = javax.imageio.ImageIO.getImageReadersByFormatName("gif").next().apply { input = javax.imageio.ImageIO.createImageInputStream(java.io.ByteArrayInputStream(b)) }; assertEquals(Gifs.FRAMES, back.getNumImages(true)); val was = Gifs.frames(g)
            for (k in listOf(0, 9)) { val p = back.read(k); var off = 0L; for (y in 0 until Gifs.SIZE step 5) for (x in 0 until Gifs.SIZE step 5) { val a = p.getRGB(x, y); val c = was[k].getPixel(x, y); off += Math.abs((a shr 16 and 255) - Color.red(c)) + Math.abs((a shr 8 and 255) - Color.green(c)) + Math.abs((a and 255) - Color.blue(c)) }; assertTrue("$r $k: $off", off / (52 * 52) < 24) } } }
}
