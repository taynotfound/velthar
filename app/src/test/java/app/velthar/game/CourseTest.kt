package app.velthar.game

import app.velthar.ai.OutputParser
import app.velthar.data.Drill
import app.velthar.data.Lang
import app.velthar.data.Lesson
import app.velthar.data.Filters
import app.velthar.data.Memo
import app.velthar.data.Profile
import app.velthar.data.Vocab
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import java.io.File

/** The language courses: the shipped sentences are complete, the memory schedule holds, and marking is fair. */
class CourseTest {
    private fun book(code: String) = Course.parse((File("src/main/assets/courses/$code.json").takeIf { it.exists() } ?: File("app/src/main/assets/courses/$code.json")).readText())
    private val it = Course.language("it")!!
    @After fun german() { Lang.en = false }

    @Test fun everyCourseIsCompleteAndDecodedWordForWord() {
        for (l in Course.LANGUAGES) {
            val b = book(l.code)
            assertEquals(l.code, Course.THEMES.map { it.id }, b.units.map { it.id })
            for (en in listOf(false, true)) {
                Lang.en = en
                if (Course.offered().none { it.code == l.code }) continue
                b.units.forEach { u -> assertTrue("${l.code}/${u.id}", u.note.length > 20); assertEquals(8, u.items.size); u.items.forEach { i ->
                    assertTrue(i.t, i.meaning.isNotBlank() && i.gloss.size == i.w.size && (l.code != "ja" || i.r.size == i.w.size))
                    assertEquals(Course.Mark.RIGHT, Course.mark(i.t, i, l.code))
                } }
            }
            val all = b.items
            assertTrue("${l.code}: native speakers", all.count { it.id > 0 } >= 60)
        }
    }

    @Test fun nobodyIsOfferedTheirOwnLanguage() {
        assertTrue(Course.offered().none { it.code == "de" } && Course.offered().any { it.code == "en" })
        Lang.en = true
        assertTrue(Course.offered().none { it.code == "en" } && Course.offered().any { it.code == "de" })
        assertEquals("it", Course.forTopic("Italian – travel")?.code); assertEquals("fr", Course.forTopic("französisch")?.code); assertNull(Course.forTopic("Kochen"))
    }

    @Test fun aWholeCourseCanBeLearnedCardByCard() {
        for (l in Course.LANGUAGES) { Lang.en = l.code == "de"; val b = book(l.code); val rnd = kotlin.random.Random(7)
            var p = Profile(); var last = listOf<Drill?>(); val met = HashSet<String>(); val kinds = HashSet<String>()
            for (day in 100L..400L) repeat(12) {
                val d = Course.nextDrill(p, l, b, last, day, rnd); last = listOf(d?.copy(right = true)) + last.take(1)
                if (d == null) return@repeat
                val i = Course.item(b, d)!!; kinds += d.kind
                if (d.kind == Drill.MEET) { assertTrue("${d.key} twice", met.add(d.key)); p = p.copy(memory = p.memory + (d.key to Memo(0, day))) }
                else {
                    assertTrue("asked before met", d.key in met)
                    if (d.kind == Drill.PICK) { assertEquals(3, d.options.toSet().size); assertTrue(i.meaning in d.options) }
                    if (d.kind == Drill.BUILD) { val left = d.options.toMutableList(); i.w.map(Course::tile).forEach { w -> assertTrue("$w in $left", left.remove(w)) }; assertTrue(left.isNotEmpty()) }
                    p = Course.book(p, d.key, true, day).first
                }
            }
            assertEquals(l.code, 64, met.size); assertEquals(5, kinds.size)
            assertTrue(Course.tally(p, l.code).second > 50)
        }
    }

    @Test fun noDayIsOverloadedAndTheTalkHasRoom() {
        val b = book("it"); var p = Profile(); var last = listOf<Drill?>(); var fresh = 0; var free = 0
        val lang = it
        repeat(90) { _ ->
            val d = Course.nextDrill(p, lang, b, last, 100); last = listOf(d?.copy(right = true)) + last.take(1)
            when { d == null -> free++; d.kind == Drill.MEET -> { fresh++; p = p.copy(memory = p.memory + (d.key to Memo(0, 100))) }; else -> p = Course.book(p, d.key, true, 100).first }
        }
        assertEquals(Course.NEW_A_DAY, fresh); assertTrue(free > 30)
        val open = Drill("it", "it|Ciao!", Drill.PICK)
        assertNull("an open question is not buried", Course.nextDrill(Profile(), it, b, listOf(open), 100))
        assertEquals(Drill.MEET, Course.nextDrill(Profile(), it, b, listOf(null, open), 100)!!.kind)
    }

    @Test fun askingACompanionIsEnoughToBegin() {
        listOf("Bring mir Italienisch bei!", "Kannst du mir Italienisch beibringen?", "Ich will Italienisch lernen", "Ich würde gern mit dir Italienisch üben", "Lass uns Italienisch lernen").forEach { t -> assertEquals(t, "it", Course.wish(t)?.code) }
        listOf("Ich mag italienisches Essen", "Sprichst du Italienisch?", "Ich will kein Italienisch lernen", "Bring mir einen Kaffee", "Ich will kochen lernen", "Ich will Deutsch lernen").forEach { t -> assertNull(t, Course.wish(t)) }
        Lang.en = true
        listOf("Teach me Italian", "I want to learn Italian", "Can you teach me some Italian?", "Let's practise Italian").forEach { t -> assertEquals(t, "it", Course.wish(t)?.code) }
        assertNull(Course.wish("I like Italian food"))
    }

    @Test fun aCardComesBackLaterEachTimeAndSoonerAfterASlip() {
        var m: Memo? = null; var day = 100L; val gaps = ArrayList<Long>()
        repeat(6) { m = Course.remember(m, true, day); gaps += m!!.due - day; day = m!!.due }
        assertEquals(gaps.sorted(), gaps); assertEquals(1L, gaps.first()); assertTrue(gaps.last() > 60)
        val slip = Course.remember(m, false, day)
        assertEquals(m!!.step - 2, slip.step); assertEquals(day + 1, slip.due); assertEquals(1, slip.slips)
        assertEquals("cramming ahead of time changes nothing", m, Course.remember(m, true, day - 5))
        assertEquals("a new sentence you got wrong is due again today", day, Course.remember(null, false, day).due)
    }

    @Test fun aSentenceRememberedPaysOnItsDayOnly() {
        val k = Course.key("it", book("it").items[0]); val p = Profile(coins = 0, memory = mapOf(k to Memo(0, 50)))
        val (a, first) = Course.book(p, k, true, 50)
        assertEquals(Lessons.WORD_COINS + Lessons.dailyBonus(1), first); assertEquals(first, a.coins)
        assertEquals("not due any more", 0, Course.book(a, k, true, 50).second)
        assertEquals(Course.REVIEW_COINS + Lessons.dailyBonus(2), Course.book(a, k, true, 51).second)
        assertEquals("wrong pays only the day", Lessons.dailyBonus(1), Course.book(p, k, false, 50).second)
    }

    @Test fun wordsFromChatsComeUpToo() {
        val p = Profile(vocab = listOf(Vocab("Italienisch", "il vino", "der Wein"), Vocab("Kochen", "blanchieren", "kurz kochen")))
        val d = Course.nextDrill(p, it, book("it"), emptyList(), 20_000)!!
        assertEquals(Drill.WRITE, d.kind); assertEquals("il vino", d.back); assertEquals("der Wein", d.front)
        assertTrue(Course.due(Course.book(p, d.key, true, 20_000).first, it, book("it"), 20_000).isEmpty())
    }

    @Test fun usingACardInTheChatCountsButAnAccidentDoesNot() {
        val b = book("it"); val i = b.units[1].items.first { it.t == "Ho vent'anni." }; val k = Course.key("it", i)
        val p = Profile(memory = mapOf(k to Memo(1, 10)), vocab = listOf(Vocab("Italienisch", "ora", "jetzt")))
        assertEquals(setOf(k), Course.used(p, it, "*lächelt* »Ho vent’anni, e tu?«", 10))
        assertTrue("'ora' inside 'ancora' is no proof", Course.used(p, it, "ancora", 10).isEmpty())
        assertTrue("not due", Course.used(p, it, "Ho vent'anni", 9).isEmpty())
        assertTrue(Course.used(p, it, "", 10).isEmpty())
    }

    @Test fun markingForgivesAccentsAndOneSlipButNotAnotherWord() {
        val i = Course.Item("È troppo caro.", listOf("È", "troppo", "caro."))
        assertEquals(Course.Mark.RIGHT, Course.mark("è troppo caro", i, "it"))
        assertEquals(Course.Mark.ALMOST, Course.mark("e troppo caro", i, "it"))
        assertEquals(Course.Mark.ALMOST, Course.mark("È tropo caro", i, "it"))
        assertEquals(Course.Mark.WRONG, Course.mark("È molto caro", i, "it"))
        assertEquals(Course.Mark.WRONG, Course.mark("", i, "it"))
        val ja = book("ja").units[0].items.first { it.r == listOf("o-genki", "desu", "ka") }
        assertNotEquals(Course.Mark.WRONG, Course.mark("ogenki desu ka", ja, "ja")); assertEquals(Course.Mark.RIGHT, Course.mark("お元気ですか", ja, "ja"))
        assertEquals(Course.Mark.RIGHT, Course.mark("еще", listOf("ещё"), "ru"))
        assertEquals("three of four words understood", Course.Mark.ALMOST, Course.heard(listOf("è troppo caro"), Course.Item("È troppo caro adesso.", listOf("È", "troppo", "caro", "adesso.")), "it"))
        assertEquals(Course.Mark.WRONG, Course.heard(listOf("buonasera"), i, "it"))
        assertEquals("privet", Course.cyrillic("Привет"))
    }

    @Test fun aCorrectionMustBeAboutSomethingThePlayerWrote() {
        val raw = OutputParser.parse("*Sie lacht.* »Ah!«\n<fix>Sono vent'anni → Ho vent'anni = Das Alter hat man.</fix>")
        assertFalse("<fix>" in raw.text || "→" in raw.text)
        val f = Lessons.parseFix(raw.fix!!, "Ciao! Sono vent’anni.", "Italienisch")!!
        assertEquals("Ho vent'anni", f.right); assertEquals("Das Alter hat man.", f.why)
        assertEquals("a small model forgets the closing tag", "a → b", OutputParser.parse("Hallo.\n<fix>a → b").fix)
        assertEquals("„soy“ ist sein.", Lessons.parseFix("Soy hambre → Tengo hambre = „soy“ ist sein.", "Soy hambre.", "Spanisch")!!.why)
        assertNull("made up", Lessons.parseFix(raw.fix!!, "Ciao, come stai?", "Italienisch"))
        assertNull("only punctuation", Lessons.parseFix("ciao → Ciao! = Satzzeichen", "ciao", "Italienisch"))
        assertNull(Lessons.parseFix("kein Pfeil", "kein Pfeil", "Italienisch"))
    }

    /** From a talk with the real AI: it praised "Sono vent'anni" until the right sentence went along. */
    @Test fun aSentenceCloseToACheckedOneIsCompared() {
        val b = book("it")
        assertEquals("Ho vent'anni.", Course.close(b, "it", "Sono vent’anni.").first().t)
        assertTrue(Course.close(b, "it", "Io sono fame!").any { it.t == "Ho fame." })
        assertTrue("right is right", Course.close(b, "it", "Ho vent'anni").isEmpty()); assertTrue(Course.close(b, "it", "Erzähl mir von dir").isEmpty())
        assertTrue("PRÜFE ZUERST" in Course.chatNote(Profile(), it, b, null, "Sono vent'anni"))
        assertTrue(Course.asks("Wie sagt man Tisch?") && !Course.asks("Und du?"))
    }

    @Test fun cardAndReplyBelongTogether() {
        val b = book("it"); val k = Course.key("it", b.items[0])
        assertTrue(Course.fits(b, Drill("it", k), "»Ciao, Tay!«")); assertFalse(Course.fits(b, Drill("it", k), "»Hallo, Tay!«"))
        assertFalse("the answer slipped out", Course.fits(b, Drill("it", k, Drill.WRITE), "Sag ciao.")); assertTrue(Course.fits(b, Drill("it", k, Drill.PICK), "Ciao!"))
    }

    @Test fun theTeacherIsToldWhatThisReplyIsAbout() {
        val b = book("it"); val i = b.units[2].items[0]; val k = Course.key("it", i)
        val meet = Course.chatNote(Profile(), it, b, Course.nextDrill(Profile(), it, b, emptyList(), 5))
        assertTrue("»${b.items[0].t}«" in meet && "genau einmal" in meet)
        assertTrue("NICHT hin" in Course.chatNote(Profile(memory = mapOf(k to Memo(1, 5))), it, b, Drill("it", k, Drill.BUILD)))
        assertTrue("Gespräch weiter" in Course.chatNote(Profile(), it, b, null))
        val note = Lessons.note(Lesson("c", "Italienisch"), emptyList(), "Mirelle", Filters())
        assertTrue("<fix>" in note && "Aussprache" in note && "1–2 neue" !in note)
        assertTrue("a language without a plan is taught as before", "1–2 neue" in Lessons.note(Lesson("c", "Türkisch"), emptyList(), "Mirelle", Filters()))
        assertFalse("<fix>" in Lessons.note(Lesson("c", "Kochen"), emptyList(), "Mirelle", Filters()))
    }
}
