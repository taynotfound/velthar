package app.velthar.stickers

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.UriMatcher
import android.content.pm.PackageManager
import android.content.res.AssetFileDescriptor
import android.database.Cursor
import android.database.MatrixCursor
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import androidx.core.content.FileProvider
import app.velthar.data.tr
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import java.io.File

@Serializable data class Sticker(val file: String, val emoji: String, val text: String, val key: String = "")
/** One roll of the dice: 3 to 30 stickers, which is what WhatsApp takes as a pack. */
@Serializable data class StickerPack(val id: String, val name: String, val time: Long, val stickers: List<Sticker>, val tray: String = "tray.png", val owner: String = "", val album: Boolean = false) {
    /** Messengers take nothing under three. */
    val full get() = stickers.size >= 3
}

/** Packs on the phone (files/stickers/<id>): the pictures, a small one for the messenger's tab, and a list of what is in it. */
object StickerPacks {
    const val MAX_STICKER = 100 * 1024; const val MAX_TRAY = 50 * 1024
    private val json = Json { ignoreUnknownKeys = true }
    private fun root(ctx: Context) = File(ctx.filesDir, "stickers")
    fun file(ctx: Context, pack: String, name: String) = File(File(root(ctx), pack), name)

    fun all(ctx: Context): List<StickerPack> = kept(ctx).filter { it.full }
    /** With albums that have only just begun. */
    fun kept(ctx: Context): List<StickerPack> = root(ctx).listFiles().orEmpty().mapNotNull { d -> runCatching { json.decodeFromString<StickerPack>(File(d, "pack.json").readText()) }.getOrNull() }.filter { it.full || it.album && it.stickers.isNotEmpty() }.sortedByDescending { it.time }

    /** The list is written last: a pack that was interrupted half way does not exist. */
    fun save(ctx: Context, name: String, pictures: List<Pair<Bitmap, Recipe>>, owner: String = "", now: Long = System.currentTimeMillis()): StickerPack {
        val id = "velthar-$now"; val dir = File(root(ctx), id).apply { mkdirs() }
        val list = pictures.mapIndexed { i, (b, r) -> val f = "$i.webp"; File(dir, f).writeBytes(webp(b)); Sticker(f, r.mood.emoji, r.text) }
        val small = Bitmap.createScaledBitmap(pictures.first().first, 96, 96, true); File(dir, "tray.png").writeBytes(ByteArrayOutputStream().also { small.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray())
        return StickerPack(id, name, now, list, owner = owner).also { File(dir, "pack.json").writeText(json.encodeToString(StickerPack.serializer(), it)) }
    }
    /**
     * Puts a sticker of something experienced into [owner]'s album; every [key] only once, and after thirty a new album begins.
     * Returns the album, or null if it was in there already.
     */
    @Synchronized fun remember(ctx: Context, owner: String, key: String, picture: () -> Bitmap, r: Recipe, now: Long = System.currentTimeMillis()): StickerPack? {
        val albums = kept(ctx).filter { it.album && it.owner == owner }; if (albums.any { a -> a.stickers.any { it.key == key } }) return null
        val was = albums.maxByOrNull { it.time }?.takeIf { it.stickers.size < 30 }
        val n = albums.size + 1; val pack = was ?: StickerPack("velthar-erlebt-$now", if (n == 1) tr("Erlebtes", "Memories") else tr("Erlebtes $n", "Memories $n"), now, emptyList(), owner = owner, album = true)
        val dir = File(root(ctx), pack.id).apply { mkdirs() }; val b = picture(); val f = "${pack.stickers.size}.webp"; File(dir, f).writeBytes(webp(b))
        if (was == null) File(dir, pack.tray).writeBytes(ByteArrayOutputStream().also { Bitmap.createScaledBitmap(b, 96, 96, true).compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray())
        val list = pack.copy(stickers = pack.stickers + Sticker(f, r.mood.emoji, r.text, key)); val half = File(dir, "pack.half"); half.writeText(json.encodeToString(StickerPack.serializer(), list)); half.renameTo(File(dir, "pack.json")); return list
    }
    fun delete(ctx: Context, pack: StickerPack) { File(root(ctx), pack.id).deleteRecursively() }

    /** WhatsApp refuses anything of 100 KB or more, so the quality goes down until it fits. */
    fun webp(b: Bitmap): ByteArray {
        @Suppress("DEPRECATION") val format = if (Build.VERSION.SDK_INT >= 30) Bitmap.CompressFormat.WEBP_LOSSY else Bitmap.CompressFormat.WEBP
        var out = ByteArray(0); for (q in listOf(92, 84, 74, 62, 48, 32, 15)) { out = ByteArrayOutputStream().also { b.compress(format, q, it) }.toByteArray(); if (out.size < MAX_STICKER - 2048) break }
        return out
    }

    // ---- out of the app
    fun uri(ctx: Context, pack: StickerPack, s: Sticker): Uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.updates", file(ctx, pack.id, s.file))

    /** Saves [stickers] as PNG (every gallery shows those) in Pictures/Velthar; returns how many arrived. */
    fun toGallery(ctx: Context, pack: StickerPack, stickers: List<Sticker> = pack.stickers): Int = stickers.count { s ->
        BitmapFactory.decodeFile(file(ctx, pack.id, s.file).path)?.let { picture(ctx, it, "${pack.id}-${s.file.substringBefore('.')}.png") } == true
    }
    /** The finished file of a GIF, made once. */
    fun gif(ctx: Context, g: Gif): File = File(File(root(ctx), "gifs").apply { mkdirs() }, "velthar-${g.nr}.gif").also { f -> if (!f.exists()) { val half = File(f.path + ".half"); half.writeBytes(Gifs.file(g)); half.renameTo(f) } }
    fun shareGif(ctx: Context, g: Gif): Intent { val u = FileProvider.getUriForFile(ctx, "${ctx.packageName}.updates", gif(ctx, g)); return Intent.createChooser(Intent(Intent.ACTION_SEND).setType("image/gif").putExtra(Intent.EXTRA_STREAM, u).readable(listOf(u)), null) }
    /** One PNG into Pictures/Velthar. */
    fun picture(ctx: Context, b: Bitmap, name: String): Boolean = runCatching {
        if (Build.VERSION.SDK_INT >= 29) {
            val r = ctx.contentResolver; val at = r.insert(MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), ContentValues().apply { put(MediaStore.Images.Media.DISPLAY_NAME, name); put(MediaStore.Images.Media.MIME_TYPE, "image/png"); put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Velthar"); put(MediaStore.Images.Media.IS_PENDING, 1) }) ?: error("no gallery")
            try { (r.openOutputStream(at) ?: error("no file")).use { check(b.compress(Bitmap.CompressFormat.PNG, 100, it)) }; r.update(at, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null) } catch (e: Exception) { r.delete(at, null, null); throw e }
        } else {
            @Suppress("DEPRECATION") val f = File(File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "Velthar").apply { mkdirs() }, name); f.outputStream().use { check(b.compress(Bitmap.CompressFormat.PNG, 100, it)) }; MediaScannerConnection.scanFile(ctx, arrayOf(f.path), arrayOf("image/png"), null)
        }
    }.isSuccess

    private fun installed(ctx: Context, vararg names: String) = names.firstOrNull { runCatching { ctx.packageManager.getPackageInfo(it, 0) }.isSuccess }
    /** "Add this pack?" in WhatsApp; must be started for a result, WhatsApp checks who asks. Null: not installed. */
    fun whatsApp(ctx: Context, pack: StickerPack): Intent? = installed(ctx, "com.whatsapp", "com.whatsapp.w4b")?.let { app ->
        Intent("com.whatsapp.intent.action.ENABLE_STICKER_PACK").setPackage(app).putExtra("sticker_pack_id", pack.id).putExtra("sticker_pack_authority", StickerProvider.authority(ctx)).putExtra("sticker_pack_name", pack.name)
    }
    /** Telegram makes a new pack from the pictures. Null: no Telegram that can. */
    fun telegram(ctx: Context, pack: StickerPack): Intent? {
        val i = Intent("org.telegram.messenger.CREATE_STICKER_PACK").setType("image/*"); val app = ctx.packageManager.queryIntentActivities(i, PackageManager.MATCH_DEFAULT_ONLY).firstOrNull()?.activityInfo?.packageName ?: return null; val uris = ArrayList(pack.stickers.map { uri(ctx, pack, it) })
        return i.setPackage(app).putExtra(Intent.EXTRA_STREAM, uris).putExtra("IMPORTER", ctx.packageName).putExtra("STICKER_EMOJIS", ArrayList(pack.stickers.map { it.emoji })).readable(uris)
    }
    /** Every other app: Signal, Discord, mail … as pictures. */
    fun share(ctx: Context, pack: StickerPack, stickers: List<Sticker> = pack.stickers): Intent {
        val uris = ArrayList(stickers.map { uri(ctx, pack, it) }); val i = if (uris.size == 1) Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, uris[0]) else Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
        return Intent.createChooser(i.setType("image/webp").readable(uris), null)
    }
    private fun Intent.readable(uris: List<Uri>) = apply { clipData = ClipData.newRawUri("", uris.first()).also { c -> uris.drop(1).forEach { c.addItem(ClipData.Item(it)) } }; addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }
    fun open(start: () -> Unit) = try { start(); true } catch (_: ActivityNotFoundException) { false } catch (_: SecurityException) { false }
}

/** Where WhatsApp reads the packs from; the paths and columns are its own (github.com/WhatsApp/stickers). Reading only. */
class StickerProvider : ContentProvider() {
    private val match = UriMatcher(UriMatcher.NO_MATCH)
    override fun onCreate(): Boolean { val a = authority(context!!); match.addURI(a, "metadata", 1); match.addURI(a, "metadata/*", 2); match.addURI(a, "stickers/*", 3); match.addURI(a, "stickers_asset/*/*", 4); return true }
    private fun pack(id: String?) = StickerPacks.all(context!!).firstOrNull { it.id == id }

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, args: Array<out String>?, order: String?): Cursor = when (match.match(uri)) {
        1, 2 -> MatrixCursor(arrayOf("sticker_pack_identifier", "sticker_pack_name", "sticker_pack_publisher", "sticker_pack_icon", "android_play_store_link", "ios_app_download_link", "sticker_pack_publisher_email", "sticker_pack_publisher_website", "sticker_pack_privacy_policy_website", "sticker_pack_license_agreement_website", "image_data_version", "whatsapp_will_not_cache_stickers", "animated_sticker_pack")).also { c ->
            (if (match.match(uri) == 1) StickerPacks.all(context!!) else listOfNotNull(pack(uri.lastPathSegment))).forEach { c.addRow(arrayOf<Any>(it.id, it.name, "Velthar", it.tray, "", "", "", "", "", "", if (it.album) "${it.stickers.size}" else "1", 0, 0)) } }
        3 -> MatrixCursor(arrayOf("sticker_file_name", "sticker_emoji", "sticker_accessibility_text")).also { c -> pack(uri.lastPathSegment)?.stickers?.forEach { c.addRow(arrayOf<Any>(it.file, it.emoji, it.text)) } }
        else -> throw IllegalArgumentException("Unknown URI: $uri")
    }.apply { setNotificationUri(context!!.contentResolver, uri) }

    /** Only files that a pack lists; a name from outside never becomes a path. */
    override fun openAssetFile(uri: Uri, mode: String): AssetFileDescriptor? {
        if (match.match(uri) != 4 || mode != "r") return null
        val p = pack(uri.pathSegments[1]) ?: return null; val name = uri.pathSegments[2]; if (name != p.tray && p.stickers.none { it.file == name }) return null
        return AssetFileDescriptor(ParcelFileDescriptor.open(StickerPacks.file(context!!, p.id, name), ParcelFileDescriptor.MODE_READ_ONLY), 0, AssetFileDescriptor.UNKNOWN_LENGTH)
    }
    override fun getType(uri: Uri): String? { val a = authority(context!!); return when (match.match(uri)) { 1 -> "vnd.android.cursor.dir/vnd.$a.metadata"; 2 -> "vnd.android.cursor.item/vnd.$a.metadata"; 3 -> "vnd.android.cursor.dir/vnd.$a.stickers"; 4 -> if (uri.lastPathSegment.orEmpty().endsWith(".png")) "image/png" else "image/webp"; else -> null } }
    override fun insert(uri: Uri, values: ContentValues?): Uri? = throw UnsupportedOperationException()
    override fun delete(uri: Uri, selection: String?, args: Array<out String>?): Int = throw UnsupportedOperationException()
    override fun update(uri: Uri, values: ContentValues?, selection: String?, args: Array<out String>?): Int = throw UnsupportedOperationException()
    companion object { fun authority(ctx: Context) = "${ctx.packageName}.stickers" }
}
