package app.velthar.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.velthar.AppViewModel
import app.velthar.ai.VeltharApi
import app.velthar.data.*
import app.velthar.game.Market
import app.velthar.stickers.Gif
import app.velthar.stickers.Gifs
import app.velthar.stickers.StickerPacks
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The pictures of the last few GIFs; each is 16 small bitmaps, so only a handful stay. */
private val FILM = object : LinkedHashMap<Long, List<ImageBitmap>>(16, 0.75f, true) { override fun removeEldestEntry(e: MutableMap.MutableEntry<Long, List<ImageBitmap>>?) = size > 12 }

@Composable
internal fun GifView(g: Gif, modifier: Modifier = Modifier) { var film by remember(g.nr) { mutableStateOf(synchronized(FILM) { FILM[g.nr] }) }
    LaunchedEffect(g.nr) { if (film == null) film = withContext(Dispatchers.Default) { Gifs.frames(g).map { it.asImageBitmap() } }.also { synchronized(FILM) { FILM[g.nr] = it } } }
    val at by rememberInfiniteTransition(label = "gif").animateFloat(0f, Gifs.FRAMES.toFloat(), infiniteRepeatable(tween(Gifs.FRAMES * Gifs.DELAY * 10, easing = LinearEasing)), label = "frame")
    Box(modifier.aspectRatio(1f).clip(RoundedCornerShape(20.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest), contentAlignment = Alignment.Center) { film?.let { f -> Image(f[at.toInt().coerceIn(0, f.lastIndex)], g.name, Modifier.fillMaxSize()) } ?: LoadingIndicator() } }

/** Auctions between players. [preset]: for the pictures in the tests, instead of asking the server. */
@Composable
fun MarketScreen(vm: AppViewModel, back: () -> Unit, tab0: Int = 0, preset: Market.Hall? = null) { val cs = MaterialTheme.colorScheme; val type = MaterialTheme.typography; val p = vm.profile; val scope = rememberCoroutineScope(); val ctx = LocalContext.current; val now = System.currentTimeMillis()
    var tab by rememberSaveable { mutableIntStateOf(tab0) }
    var kind by rememberSaveable { mutableStateOf("") }
    var sort by rememberSaveable { mutableStateOf("ending") }
    var hall by remember { mutableStateOf(preset ?: Market.Hall()) }
    var loading by remember { mutableStateOf(preset == null) }
    var failed by remember { mutableStateOf<String?>(null) }
    var lot by remember { mutableStateOf<Market.Lot?>(null) }
    var item by remember { mutableStateOf<String?>(null) }
    var gif by remember { mutableStateOf<Long?>(null) }
    suspend fun load(more: Boolean = false) { if (preset != null) return; loading = true; failed = null; try { val h = VeltharApi.hall(p.id, kind, sort, "", if (more) hall.page + 1 else 0); hall = if (more) h.copy(items = (hall.items + h.items).distinctBy { it.id }) else h } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { failed = e.message }; loading = false }
    LaunchedEffect(Unit) { if (preset == null) vm.openMarket() }
    LaunchedEffect(kind, sort) { load() }
    Scaffolded(tr("Markthalle", "Market hall"), back, actions = { Text(tr("${p.coins} Münzen", "${p.coins} coins"), Modifier.padding(end = Gap.l), style = type.titleMedium, color = cs.primary) }) { pad ->
        LazyVerticalGrid(GridCells.Adaptive(156.dp), Modifier.padding(pad).fillMaxSize(), contentPadding = PaddingValues(Gap.page, Gap.s, Gap.page, Gap.xl), horizontalArrangement = Arrangement.spacedBy(Gap.m), verticalArrangement = Arrangement.spacedBy(Gap.m)) {
            fun wide(key: String, content: @Composable ColumnScope.() -> Unit) = item(key, { GridItemSpan(maxLineSpan) }) { Column(verticalArrangement = Arrangement.spacedBy(Gap.s), content = content) }
            wide("tabs") { ChoiceGroup(listOf(0 to tr("Halle", "Hall"), 1 to tr("Verkaufen", "Sell"), 2 to tr("Meine GIFs", "My GIFs")), tab, { tab = it })
                val aside = p.market.held.values.sum(); if (aside > 0) Text(tr("$aside Münzen liegen für deine Gebote zur Seite. Wirst du überboten, kommen sie zurück.", "$aside coins lie aside for your bids. They come back if you are outbid."), style = type.bodyMedium, color = cs.onSurfaceVariant) }
            when (tab) {
                0 -> { wide("filter") { FlowRow(horizontalArrangement = Arrangement.spacedBy(Gap.s)) { listOf("" to tr("Alles", "Everything"), "item" to tr("Funde", "Finds"), "gif" to "GIFs").forEach { (k, l) -> FilterChip(kind == k, { kind = k }, { Text(l) }) }
                        listOf("ending" to tr("Endet bald", "Ending soon"), "new" to tr("Neu", "New"), "cheap" to tr("Günstig", "Cheap")).forEach { (k, l) -> FilterChip(sort == k, { sort = k }, { Text(l) }) } } }
                    if (failed != null) wide("failed") { Text(failed!!); TextButton({ scope.launch { load() } }) { Text(tr("Nochmal", "Retry")) } }
                    else if (!loading && hall.items.isEmpty()) wide("empty") { Text(tr("Die Stände sind leer. Stell als Erster etwas aus: Es bleibt zehn Tage hier, und das höchste Gebot gewinnt.", "The stands are empty. Be the first to put something up: it stays here for ten days, and the highest bid wins."), Modifier.padding(vertical = Gap.l), style = type.bodyLarge) }
                    items(hall.items, key = { it.id }) { l -> LotCard(l, now) { lot = l } }
                    if (loading) wide("load") { LoadingIndicator(Modifier.align(Alignment.CenterHorizontally)) } else if (hall.items.size < hall.total) wide("more") { TextButton({ scope.launch { load(true) } }) { Text(tr("Mehr laden", "Load more")) } } }
                1 -> { val on = vm.hall?.selling.orEmpty(); if (on.isNotEmpty()) { wide("on") { Text(tr("Deine Stände", "Your stands"), style = type.titleLarge) }; items(on, key = { "on" + it.id }) { l -> LotCard(l, now) { lot = l } } }
                    wide("bag") { Text(tr("Aus deiner Tasche", "Out of your bag"), style = type.titleLarge); Text(if (p.bag.isEmpty()) tr("Deine Tasche ist leer. In Abenteuern und Dörfern findest du Dinge.", "Your bag is empty. You find things in adventures and villages.") else tr("Tippe an, was du versteigern willst.", "Tap what you want to auction."), style = type.bodyMedium, color = cs.onSurfaceVariant) }
                    items(p.bag.distinct(), key = { "bag$it" }) { x -> Surface({ item = x }, shape = RoundedCornerShape(18.dp), color = cs.surfaceContainerHigh) { Row(Modifier.fillMaxWidth().heightIn(min = 72.dp).padding(Gap.m), verticalAlignment = Alignment.CenterVertically) { Text(itemEmoji(x), fontSize = 28.sp); Text(itemLabel(x), Modifier.padding(start = Gap.m), style = type.titleSmall, maxLines = 3, overflow = TextOverflow.Ellipsis) } } } }
                else -> { wide("gifs") { Text(tr("Jedes GIF gibt es auf der ganzen Welt genau einmal. Verkaufst du es, ist es fort.", "Every GIF exists exactly once in the whole world. If you sell it, it is gone."), style = type.bodyMedium, color = cs.onSurfaceVariant)
                        Button({ vm.newGif { gif = it } }, Modifier.fillMaxWidth(), enabled = !vm.trading && p.coins >= Gifs.PRICE) { Icon(Icons.Default.AutoAwesome, null); Spacer(Modifier.width(Gap.s)); Text(if (vm.trading) tr("Wird gezeichnet …", "Drawing …") else tr("Neues GIF zeichnen (${Gifs.PRICE} Münzen)", "Draw a new GIF (${Gifs.PRICE} coins)")) } }
                    items(p.market.gifs.reversed(), key = { "gif$it" }) { nr -> val g = remember(nr) { Gifs.roll(nr) }; Column { Surface({ gif = nr }, shape = RoundedCornerShape(20.dp)) { GifView(g) }; Text(g.name, Modifier.padding(top = 4.dp), style = type.titleSmall); Text(g.rare.label, style = type.labelMedium, color = cs.primary) } } } } } }
    lot?.let { l -> LotSheet(vm, l, now, { lot = null }) { load(); lot = null } }
    item?.let { x -> SellSheet(vm, itemLabel(x), Market.starts(x), { item = null }, { Text(itemEmoji(x), fontSize = 64.sp) }) { s -> vm.sellItem(x, s) { load(); item = null } } }
    gif?.let { nr -> val g = remember(nr) { Gifs.roll(nr) }; ModalBottomSheet({ gif = null }) { Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Gap.m)) {
        GifView(g, Modifier.widthIn(max = 260.dp)); Text(g.name, style = type.titleLarge); Text("${g.rare.label} · ${g.move.label} · „${g.r.text}“", style = type.bodyMedium, color = cs.onSurfaceVariant)
        OutlinedButton({ scope.launch { val i = withContext(Dispatchers.Default) { runCatching { StickerPacks.shareGif(ctx, g) }.getOrNull() }; if (i != null) StickerPacks.open { ctx.startActivity(i) } } }, Modifier.fillMaxWidth()) { Icon(Icons.Default.Share, null); Spacer(Modifier.width(Gap.s)); Text(tr("Verschicken oder sichern", "Send or save")) }
        Starts(vm, listOf(g.rare.worth / 2, g.rare.worth, g.rare.worth * 2, g.rare.worth * 4)) { s -> vm.sellGif(nr, s) { load(); gif = null } } } } } }

@Composable
private fun LotCard(l: Market.Lot, now: Long, onClick: () -> Unit) { val cs = MaterialTheme.colorScheme; val type = MaterialTheme.typography
    Card(onClick, shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = if (l.leading) cs.primaryContainer else cs.surfaceContainerHigh)) { Column(Modifier.padding(Gap.m), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (l.kind == "gif") GifView(remember(l.gif) { Gifs.roll(l.gif) }) else Box(Modifier.fillMaxWidth().height(96.dp), contentAlignment = Alignment.Center) { Text(itemEmoji(l.name), fontSize = 52.sp) }
        Text(if (l.kind == "gif") remember(l.gif) { Gifs.roll(l.gif).name } else itemLabel(l.name), style = type.titleSmall, maxLines = 2, minLines = 2, overflow = TextOverflow.Ellipsis)
        Text(tr("${l.price} Münzen", "${l.price} coins"), style = type.titleMedium, color = if (l.leading) cs.onPrimaryContainer else cs.primary)
        Text((if (l.bids == 0) tr("noch kein Gebot", "no bids yet") else if (l.bids == 1) tr("1 Gebot", "1 bid") else tr("${l.bids} Gebote", "${l.bids} bids")) + " · " + Market.left(l.ends, now), style = type.labelMedium)
        if (l.leading) Text(tr("Du führst", "You lead"), style = type.labelLarge) else if (l.mine) Text(tr("Dein Stand", "Your stand"), style = type.labelLarge) } } }

@Composable
private fun LotSheet(vm: AppViewModel, l: Market.Lot, now: Long, onDismiss: () -> Unit, done: suspend () -> Unit) { val cs = MaterialTheme.colorScheme; val type = MaterialTheme.typography
    ModalBottomSheet(onDismiss) { Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Gap.m)) {
        if (l.kind == "gif") GifView(remember(l.gif) { Gifs.roll(l.gif) }, Modifier.widthIn(max = 260.dp)) else Text(itemEmoji(l.name), fontSize = 72.sp)
        Text(itemLabel(l.name), style = type.headlineSmall); if (l.note.isNotBlank()) Text(l.note, style = type.bodyMedium)
        Text(tr("von ${l.seller} · ${Market.left(l.ends, now)}", "from ${l.seller} · ${Market.left(l.ends, now)}"), style = type.bodyMedium, color = cs.onSurfaceVariant)
        Text(if (l.bids == 0) tr("Startpreis ${l.price} Münzen", "Starts at ${l.price} coins") else tr("Höchstes Gebot ${l.price} Münzen", "Highest bid ${l.price} coins"), style = type.titleLarge, color = cs.primary)
        if (l.mine) { if (l.bids == 0) OutlinedButton({ vm.takeBack(l, done) }, enabled = !vm.trading) { Text(tr("Zurücknehmen", "Take it back")) } else Text(tr("Es gibt ein Gebot, jetzt läuft es bis zum Ende.", "There is a bid, so it runs to the end."), style = type.bodyMedium) }
        else { val can = Market.bids(l, vm.profile.coins); if (can.isEmpty()) Text(tr("Dafür brauchst du mindestens ${l.next} Münzen.", "You need at least ${l.next} coins for this."), style = type.bodyMedium) else { if (l.leading) Text(tr("Du führst. Du kannst dein Gebot noch erhöhen.", "You lead. You can still raise your bid."), style = type.bodyMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Gap.s, Alignment.CenterHorizontally)) { can.forEachIndexed { i, a -> if (i == 0) Button({ vm.bidOn(l, a, done) }, enabled = !vm.trading) { Text(tr("$a bieten", "Bid $a")) } else FilledTonalButton({ vm.bidOn(l, a, done) }, enabled = !vm.trading) { Text("$a") } } } }
            TextButton({ vm.reportLot(l); onDismiss() }) { Icon(Icons.Default.Flag, null); Spacer(Modifier.width(Gap.s)); Text(tr("Melden", "Report")) } } } } }

@Composable
private fun SellSheet(vm: AppViewModel, name: String, starts: List<Int>, onDismiss: () -> Unit, picture: @Composable () -> Unit, sell: (Int) -> Unit) = ModalBottomSheet(onDismiss) { Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 28.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Gap.m)) { picture(); Text(name, style = MaterialTheme.typography.titleLarge); Starts(vm, starts, sell) } }

@Composable
private fun Starts(vm: AppViewModel, starts: List<Int>, sell: (Int) -> Unit) { var s by remember(starts) { mutableIntStateOf(starts[1]) }
    Text(tr("Zu welchem Preis soll es losgehen?", "At what price should it start?"), style = MaterialTheme.typography.bodyMedium)
    ChoiceGroup(starts.distinct().map { it to "$it" }, s, { s = it })
    Button({ sell(s) }, Modifier.fillMaxWidth(), enabled = !vm.trading) { Text(if (vm.trading) tr("Einen Moment …", "One moment …") else tr("Zehn Tage versteigern", "Auction for ten days")) } }
