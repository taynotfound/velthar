package app.velthar.ai

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import app.velthar.data.Character
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class NaturalVoiceTest {
    private val ctx get() = ApplicationProvider.getApplicationContext<Application>()

    @Test fun textIsSpokenSentenceBySentence() {
        assertEquals(listOf("Hallo!", "Pim hat einen Knopf.", "Willst du ihn sehen?"), NaturalVoice.sentences("Hallo! Pim hat einen Knopf. Willst du ihn sehen?"))
        assertEquals(emptyList<String>(), NaturalVoice.sentences(" … "))
        val long = "Der Rabe hüpft auf die Lehne deines Stuhls, legt den Kopf schief und stiehlt dir einen Krümel vom Brot."
        assertEquals("a long start is cut, so the voice begins sooner", listOf("Der Rabe hüpft auf die Lehne deines Stuhls,", "legt den Kopf schief und stiehlt dir einen Krümel vom Brot."), NaturalVoice.pieces(listOf(long to "de")).map { it.first })
        assertEquals(listOf("Ciao!" to "it", "Setz dich." to "de"), NaturalVoice.pieces(listOf("Ciao!" to "it", " Setz dich." to "de")))
    }

    @Test fun voicesAreChosenSensibly() {
        assertEquals("f3", NaturalVoice.voiceFor(Character(id = "y", fromTemplate = "ysolde")).id)
        val pim = Character(id = "p", fromTemplate = "pim")
        assertEquals("m1", NaturalVoice.voiceFor(pim.copy(voice = "m1")).id)                                // explicit choice wins
        assertEquals("a voice chosen among the old ones keeps its kind", "f1", NaturalVoice.voiceFor(pim.copy(voice = "kerstin")).id)
        val own = Character(id = "custom-123")
        assertEquals(NaturalVoice.voiceFor(own), NaturalVoice.voiceFor(own))                                  // steady
        assertEquals(NaturalVoice.VOICES.size, NaturalVoice.VOICES.map { it.sid }.toSet().size)
        assertNotNull(NaturalVoice.voiceFor(null))
    }

    @Test fun theOldVoicesMakeRoom() {
        val root = File(ctx.filesDir, "voices")
        listOf("thorsten", "espeak-ng-data", "supertonic3").forEach { File(root, it).mkdirs(); File(root, "$it/.complete").writeText("ok") }
        assertTrue(NaturalVoice.dropOld(ctx)); assertFalse(NaturalVoice.dropOld(ctx))
        assertEquals(listOf("supertonic3"), root.list()!!.toList()); assertTrue(NaturalVoice.installed(ctx))
        assertFalse("nothing to play without the voices", File(root, "supertonic3").deleteRecursively().let { NaturalVoice.installed(ctx) })
    }

    private fun have(vararg ids: String) { VoicePacks.root(ctx).deleteRecursively(); ids.forEach { File(VoicePacks.root(ctx), it).mkdirs(); File(VoicePacks.root(ctx), "$it/.complete").writeText("ok") } }

    @Test fun theBestModelForALanguageAndThisPhone() {
        have(); assertNull(VoicePacks.best(ctx, "de", "auto"))
        have("supertonic3"); assertEquals("supertonic3", VoicePacks.best(ctx, "ja", "auto")!!.id)
        have("de-small", "supertonic3")
        assertEquals("de-small", VoicePacks.best(ctx, "de", "big")!!.id)
        assertEquals("a German model can't read Italian", "supertonic3", VoicePacks.best(ctx, "it", "auto")!!.id)
        have("de-small", "de-big")
        assertEquals("de-big", VoicePacks.best(ctx, "de", "auto")!!.id); assertEquals("de-small", VoicePacks.best(ctx, "de", "small")!!.id)
        assertNull(VoicePacks.best(ctx, "it", "auto"))
        VoicePacks.Pace.note(ctx, true, 1.2f)
        assertEquals("too slow here: the small one speaks", "de-small", VoicePacks.best(ctx, "de", "auto")!!.id)
        assertEquals("unless the player insists", "de-big", VoicePacks.best(ctx, "de", "big")!!.id)
    }

    @Test fun everyListedModelIsComplete() {
        val all = VoicePacks.all(ctx)
        for (l in listOf("de", "en", "fr", "es", "it")) assertNotNull(l, VoicePacks.of(ctx, l, false))
        for (l in listOf("de", "en")) assertNotNull(l, VoicePacks.of(ctx, l, true))
        for (p in all) { assertEquals(p.id, 7, p.parts.size); assertTrue(p.parts.all { it.sha.length == 64 && it.size > 0 && p.url(it).startsWith("https://") }) }
    }

    @Test fun textIsMadeSayable() {
        fun say(a: String, b: String) = assertEquals(b, NaturalVoice.sayable(a))
        say("„Komm“, sagt sie – leise", "Komm, sagt sie, leise.")
        say("wirklich?", "Wirklich?"); say("Hm…", "Hm..."); say("Ich (und du) gehen; jetzt!", "Ich und du gehen, jetzt!"); say("Pim’s Knopf", "Pim's Knopf."); say("**", ".")
        say("Ein Bernstein-Ring", "Ein Bernstein-Ring.")
    }

    @Test fun longPagesGoOnlineInPieces() {
        val text = List(400) { "Der Rabe Nummer $it hüpft." }.joinToString(" ")
        val c = NaturalVoice.chunks(text)
        assertTrue(c.size > 1 && c.all { it.length <= 3500 }); assertEquals(text, c.joinToString(" "))
        assertTrue(NaturalVoice.chunks("a".repeat(8000)).all { it.length <= 3500 })
    }

    @Test fun onlyWhatOneCanHearBecomesTheStyle() {
        val c = Character(id = "x")
        assertEquals("flüstert dir ins Ohr", OnlineVoice.style(c, "*nickt* Ja. *flüstert dir ins Ohr* Komm mit.", false))
        assertEquals("", OnlineVoice.style(c, "*geht zum Fenster* Es regnet.", false))
    }

    @Test fun geminisStreamBecomesSound() {
        fun ev(b: ByteArray) = "event: step.delta\ndata: {\"event_type\":\"step.delta\",\"delta\":{\"type\":\"audio\",\"data\":\"${java.util.Base64.getEncoder().encodeToString(b)}\"}}\n\n"
        val all = "data: {\"event_type\":\"start\"}\n\n" + ev(byteArrayOf(0, 64, 0)) + ev(byteArrayOf(-64)) + "data: [DONE]\n"
        val s = OnlineVoice.Stream(24_000, "gemini", OnlineVoice.Events(all.byteInputStream()).buffered()) {}
        assertArrayEquals(floatArrayOf(0.5f, -0.5f), s.next()!!, 1e-4f); assertNull(s.next())
        assertThrows(java.io.IOException::class.java) { OnlineVoice.Events("data: {\"error\":{\"message\":\"quota\"}}\n".byteInputStream()).read() }
    }

    @Test fun aLineHeardOnceIsRemembered() {
        val v = NaturalVoice.voice("f3")!!; val o = OnlineVoice.Order("auto", emptyMap())
        val n = OnlineVoice.name(v, "Hallo.", "", o)
        assertNull(OnlineVoice.remembered(ctx, n)); assertNotEquals(n, OnlineVoice.name(v, "Hallo.", "flüstert", o))
        OnlineVoice.Recorder(ctx, n, 24_000).apply { add(floatArrayOf(0.25f)); drop() }; assertNull(OnlineVoice.remembered(ctx, n))
        OnlineVoice.Recorder(ctx, n, 24_000).apply { add(floatArrayOf(0.25f, -1f)); keep() }
        OnlineVoice.remembered(ctx, n)!!.use { assertEquals(24_000, it.rate); assertArrayEquals(floatArrayOf(0.25f, -1f), it.next()!!, 1e-4f) }
    }

    /**
     * The real thing: the app's own download (interrupted once), then the real models through the real native interface, and a
     * real voice from the internet. Opt-in: -Pvelthar.netTests -Pvelthar.voiceOut=<folder>, -Pvelthar.sherpaLinux=<folder of the Linux JNI library>.
     */
    @Test fun realDownloadAndRealSpeech() {
        assumeTrue(System.getProperty("velthar.netTests") == "true")
        val small = VoicePacks.of(ctx, "de", false)!!
        runBlocking { runCatching { VoicePacks.install(ctx, small) { f -> if (f > 0.1f) error("connection lost") } } }
        assertFalse(NaturalVoice.installed(ctx))
        assertTrue("what came is kept", VoicePacks.dir(ctx, small).listFiles()!!.any { it.name.endsWith(".part") && it.length() > 1_000_000 })
        runBlocking { VoicePacks.install(ctx, small) { } }
        assertTrue(NaturalVoice.installed(ctx))
        VeltharApi.deviceId = "test-" + java.util.UUID.randomUUID()
        val out = System.getProperty("velthar.voiceOut").orEmpty().ifEmpty { return }
        fun save(name: String, a: List<NaturalVoice.Sound>) = com.k2fsa.sherpa.onnx.GeneratedAudio(a.flatMap { it.samples.toList() }.toFloatArray(), a[0].rate).save("$out/$name.wav")
        val text = "Hast du Angst, dass der Rabe dir die Kreide klaut?"
        for (id in listOf("f3", "m1", "m5")) save("app_klein_$id", listOf(NaturalVoice.sound(ctx, small, NaturalVoice.voice(id)!!, text, "de", 1f)))
        assertTrue(NaturalVoice.sound(ctx, small, NaturalVoice.voice("m4")!!, text, "de", 1f).samples.size > 24_000)
        assertNotNull("the pace of this machine is known now", VoicePacks.Pace.of(ctx, false))
        // The whole way of a reading: no key for the internet voice, so the phone speaks. It ends by itself, without an error.
        fun read(parts: List<Pair<String, String>>, plan: NaturalVoice.Plan): Triple<Boolean, String?, Boolean> {
            var bad: String? = null; var silent = false
            val ok = NaturalVoice.speak(ctx, NaturalVoice.voice("f3")!!, parts, 0.9f, plan, { bad = it }) { silent = true }
            val end = System.currentTimeMillis() + 40_000
            while (ok && Speech.speaking && System.currentTimeMillis() < end) Thread.sleep(50)
            assertFalse("it ends", Speech.speaking)
            return Triple(ok, bad, silent)
        }
        val noKey = NaturalVoice.Plan(OnlineVoice.Order("own-gemini", emptyMap()))
        val before = VoicePacks.Pace.of(ctx, false)
        assertEquals(Triple(true, null, false), read(listOf(text to "de", "Ho vent'anni." to "it", text to "de"), noKey))
        assertNotEquals("the model on the phone did speak", before, VoicePacks.Pace.of(ctx, false))
        assertEquals(Triple(true, null, false), read(listOf(text to "de"), NaturalVoice.Plan()))
        // The internet voice, through the same way, and a second time from memory.
        val order = OnlineVoice.Order("gemini", emptyMap()); val line = "Hallo, kleiner Rabe."
        assertEquals(Triple(true, null, false), read(listOf(line to "de"), NaturalVoice.Plan(order)))
        // Stopping in the middle is quiet and at once.
        assertTrue(NaturalVoice.speak(ctx, NaturalVoice.voice("f3")!!, List(8) { text to "de" }, 1f, NaturalVoice.Plan(), { fail(it) }))
        Thread.sleep(700); Speech.stop(); Thread.sleep(300); assertFalse(Speech.speaking)
        NaturalVoice.release()
        // Nothing on the phone and no internet voice: the caller hears about it and lets Android speak.
        VoicePacks.delete(ctx, small)
        assertEquals(Triple(true, null, true), read(listOf(text to "de"), noKey))
        assertFalse(NaturalVoice.speak(ctx, NaturalVoice.voice("f3")!!, listOf(text to "de"), 1f, NaturalVoice.Plan(), { fail(it) }))
        OnlineVoice.open(NaturalVoice.voice("f3")!!, text, "flüstert", OnlineVoice.Order("gemini", emptyMap())).use { s -> save("app_gemini_f3", generateSequence { s.next() }.map { NaturalVoice.Sound(it, s.rate) }.toList()) }
    }

    /** Velthar's own ear hears Velthar's own voice: both models downloaded by the app, through the real native interface. Opt-in like above. */
    @Test fun theEarUnderstandsTheVoice() {
        assumeTrue(System.getProperty("velthar.netTests") == "true"); val light = VoicePacks.pack(ctx, VoicePacks.LIGHT); runBlocking { VoicePacks.install(ctx, light) { } }
        for ((en, line) in listOf(false to "Ich war heute den ganzen Tag arbeiten, aber jetzt will ich mit dir reden.", true to "Tell me what happened at the tavern last night.")) {
            val p = Ear.pack(en); runBlocking { VoicePacks.install(ctx, p) { } }; assertTrue(VoicePacks.installed(ctx, p)); val s = NaturalVoice.sound(ctx, light, NaturalVoice.voice("f3")!!, line, if (en) "en" else "de", 1f)
            val x = FloatArray((s.samples.size.toLong() * Ear.RATE / s.rate).toInt()) { i -> s.samples[(i.toLong() * s.rate / Ear.RATE).toInt().coerceAtMost(s.samples.size - 1)] }
            val r = com.k2fsa.sherpa.onnx.OfflineRecognizer(null, Ear.config(VoicePacks.dir(ctx, p), en)); fun plain(t: String) = t.lowercase().filter { it.isLetter() || it == ' ' }
            val said = plain(Ear.read(r, x)).split(' '); val words = plain(line).split(' '); assertTrue("$said", words.count { it in said } >= words.size * 0.85f); r.release()
            val v = com.k2fsa.sherpa.onnx.Vad(null, com.k2fsa.sherpa.onnx.VadModelConfig(com.k2fsa.sherpa.onnx.SileroVadModelConfig(model = File("src/main/assets/silero_vad.onnx").absolutePath)))
            fun most(a: FloatArray): Float { v.reset(); return (0 until a.size / Ear.WINDOW).maxOf { v.compute(a.copyOfRange(it * Ear.WINDOW, (it + 1) * Ear.WINDOW)) } }
            assertTrue("speech", most(x) > 0.8f); assertTrue("silence", most(FloatArray(Ear.RATE * 2)) < 0.35f); v.release() } }

    @Test fun aModelForAnotherLanguageDoesNotReadGerman() {
        have("it-small")
        assertFalse(NaturalVoice.speak(ctx, NaturalVoice.voice("f3")!!, listOf("Guten Morgen." to "de"), 1f, NaturalVoice.Plan(), { fail(it) }))
    }

    /** Every model a player can choose, downloaded by the app and spoken with by the app. Opt-in like above (2 GB). */
    @Test fun everyModelSpeaks() {
        val which = System.getProperty("velthar.voicePacks").orEmpty().split(',').filter { it.isNotBlank() }
        assumeTrue(which.isNotEmpty())
        val out = System.getProperty("velthar.voiceOut")!!
        val say = mapOf("de" to "Hast du Angst, dass der Rabe dir die Kreide klaut?", "en" to "Are you afraid that the raven will steal your chalk?", "fr" to "Tu as peur que le corbeau vole ta craie ?",
            "es" to "¿Tienes miedo de que el cuervo te robe la tiza?", "it" to "Hai paura che il corvo ti rubi il gesso?", "ru" to "Ты боишься, что ворон украдёт твой мел?", "ja" to "カラスにチョークを盗まれるのが怖いですか？")
        for (id in which) {
            val p = VoicePacks.pack(ctx, id)
            runBlocking { VoicePacks.install(ctx, p) { } }
            for (l in listOfNotNull(p.lang).ifEmpty { listOf("ru", "ja", "de") }) for (v in listOf("f2", "m4")) {
                assertEquals(p.id, VoicePacks.best(ctx, l, "auto")!!.id)
                val a = NaturalVoice.sound(ctx, p, NaturalVoice.voice(v)!!, say.getValue(l), l, 1f)
                com.k2fsa.sherpa.onnx.GeneratedAudio(a.samples, a.rate).save("$out/${id}_${l}_$v.wav")
            }
            VoicePacks.delete(ctx, p)
        }
    }
}
