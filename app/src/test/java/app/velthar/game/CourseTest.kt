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

    /** A phone knows other patterns than the computer the tests run on: \p{IsCyrillic} threw there and nowhere else (David, 31.12.). */
    @Test fun patternsAPhoneUnderstands() { val bad = Regex("\\\\[pP]\\{(?:Is|In|java)[A-Za-z]"); val src = java.io.File("src/main/java").walkTopDown().filter { it.extension == "kt" }.toList(); assertTrue(src.size > 100)
        assertEquals(emptyList<String>(), src.flatMap { f -> f.readLines().filter { !it.trim().startsWith("/**") && bad.containsMatchIn(it) }.map { f.name + ": " + it.trim().take(120) } }) }
    @Test fun privetCounts() { val ru = Course.forTopic("Russisch")!!; val b = book("ru"); assertTrue("privet" in Course.chatNote(Profile(), ru, b, null, "privet")); assertFalse("Tastatur" in Course.chatNote(Profile(), ru, b, null, "Привет")); assertFalse("Tastatur" in Course.chatNote(Profile(), ru, b, null, "*Ich winke.*")); assertFalse("Tastatur" in Course.chatNote(Profile(), Course.forTopic("Italienisch")!!, book("it"), null, "ciao")) }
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

    @Test fun onlyMessagesInTheLanguageAreProofread() {
        for (t in listOf("Sono vent'anni.", "Sono sete, hast du Wasser?", "*Ich winke.* Buongiorno a tutti!")) assertTrue(t, Course.foreign(t, "it"))
        for (t in listOf("Mir geht es gut.", "Ich frage nach dem Weg zum Hafen.", "*Sono stanco.* Was machst du heute?", "Bring mir Italienisch bei!", "Ciao!")) assertFalse(t, Course.foreign(t, "it"))
        assertTrue(Course.foreign("Я не понимать", "ru")); assertFalse(Course.foreign("Was heißt das?", "ja"))
        assertTrue(Course.certain("Ciao! Ho vent’anni.", book("it"), "it")); assertFalse(Course.certain("Sono vent'anni.", book("it"), "it"))
    }

    @Test fun theProofreaderIsOnlyBelievedWhenItCorrects() {
        val b = book("it")
        fun check(said: String, text: String) = Course.parseCheck("GRUND: x\nTEXT: $text", said, "it", b)
        val f = check("Ciao! Sono vent'anni.", "Ciao! Ho vent'anni.")!!.fix!!
        assertEquals("Sono vent'anni." to "Ho vent'anni.", f.said to f.right)                          // only the sentence that was wrong
        assertTrue("shown with a checked sentence, not with a rule", "Ho vent" in f.why); assertEquals("it", f.lang)
        assertNull("commas and accents are no mistakes", check("Perche no", "Perché no?")!!.fix)
        assertNull("a checked sentence is never corrected", check("Ho vent'anni.", "Io ho vent'anni compiuti.")!!.fix)
        assertNull("translated, not corrected", check("Sono sete, hast du Wasser?", "Ho sete, hai dell'acqua?"))
        assertNull("something else entirely", check("Mi piace il gatto nero", "Domani andiamo tutti al mare insieme"))
        assertNull("it found nothing wrong and only slipped while copying", Course.parseCheck("GRUND: -\nTEXT: Je suis allé au marché.", "Hier, je suis allé au marché.", "fr", book("fr"))!!.fix)
        assertNull(Course.parseCheck("Alles gut!", "Ho fame.", "it", b))
        assertNull("said so instead of copying", Course.parseCheck("VERBEN: x\nGRUND: Alles richtig.\nTEXT: unverändert abgeschrieben", "Me gusta leer.", "es", book("es"))!!.fix)
        assertTrue("a checked neighbour goes along", "»Ho vent'anni.«" in Course.checkPrompt(it, b, "Sono vent'anni."))
        assertEquals("音楽が好きです。", Course.parseCheck("GRUND: x\nTEXT: 音楽が好きです。", "音楽を好きです。", "ja", book("ja"))!!.fix!!.right)
    }

    @Test fun everyPartIsReadInItsOwnLanguage() {
        assertEquals(listOf("Sie winkt: »" to "de", "Buongiorno." to "it", "« Und du?" to "de"), Course.voices("Sie winkt: »Buongiorno.« Und du?", "it", "de", book("it")))
        assertEquals(listOf("Ho vent'anni!" to "it"), Course.voices("Ho vent'anni!", "it", "de", book("it")))   // another apostrophe, another mark
        assertEquals(listOf("Er ruft: " to "de", "Привет, друг! " to "ru", "Dann geht er." to "de"), Course.voices("Er ruft: Привет, друг! Dann geht er.", "ru", "de", book("ru")))
        assertEquals("駅はどこですか。" to "ja", Course.voices("„駅はどこですか。“ fragt sie.", "ja", "de", book("ja"))[0])
    }

    @Test fun inAStoryThePeopleOnlySayCheckedSentences() {
        val b = book("it"); val l = Course.language("it")!!; val d = Drill("it", Course.key("it", b.items[1]), Drill.WRITE)
        val note = Course.chatNote(Profile(), l, b, d, "Ciao", Course.Checked(null), story = true)
        assertTrue("SÄTZE FÜR DIE LEUTE HIER" in note && "»Ciao!«" in note && "ist richtig" in note)
        assertFalse("the answer isn't handed out", "»${b.items[1].t}« (${b.items[1].meaning}) /" in note)
        assertTrue("ist FALSCH" in Course.chatNote(Profile(), l, b, null, "x", Course.Checked(app.velthar.data.Fix("Sono fame", "Ho fame"))))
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
        val note = Lessons.note(Lesson("c", "Italienisch"), emptyList(), "Mirlande", Filters())
        assertTrue("<fix>" !in note && "Aussprache" in note && "1–2 neue" !in note)
        assertTrue("unchecked, the model reports mistakes itself", "<fix>was" in meet); assertFalse("<fix>was" in Course.chatNote(Profile(), it, b, null, "Ciao", Course.Checked(null)))
        assertTrue("a language without a plan is taught as before", "1–2 neue" in Lessons.note(Lesson("c", "Türkisch"), emptyList(), "Mirlande", Filters()))
        assertFalse("<fix>" in Lessons.note(Lesson("c", "Kochen"), emptyList(), "Mirlande", Filters()))
    }

    /** Real replies: what a companion does stays an action, what it says is said (and read aloud). */
    @Test fun starsAreForActionsOnly() {
        val it = book("it"); val es = book("es")
        fun u(t: String, l: String? = "it", b: Course.Book? = it) = Course.unstar(t, l, b)
        assertEquals("*grinst* Das ist „sì“. Und nein ist no. Sag mal „sì, certo“, das heißt „ja, sicher“.", u("*grinst* Das ist *sì*. Und nein ist *no*. Sag mal *sì, certo*, das heißt *ja, sicher*."))
        assertEquals("„grazie“ heißt „danke“.", u("*grazie* heißt *danke*."))
        assertEquals("Ciao! Come va? *schiebt dir den Becher hin*", u("*Ciao! Come va?* *schiebt dir den Becher hin*"))
        assertEquals("Das ist wirklich gut. Du kannst das vielleicht.", u("Das ist *wirklich* gut. Du kannst das *vielleicht*."))
        assertEquals("„soy“ heißt „ich bin“, also „guten Morgen“.", u("*soy* heißt *ich bin*, also „*guten Morgen*“.", "es", es))
        assertEquals("¿Cómo estás? *lacht*", u("*¿Cómo estás?* *lacht*", "es", es))
        assertEquals("Привет, друг! *hebt das Horn*", u("*Привет, друг!* *hebt das Horn*", "ru", book("ru")))
        assertEquals("the new word is heard", "„grazie“ heißt „danke“.", app.velthar.ai.Voice.spokenPart(u("*nickt* *grazie* heißt *danke*.")))
        assertEquals("a language without a course", "„Merhaba“ heißt „hallo“. *nickt*", u("*Merhaba* heißt *hallo*. *nickt*", null, null))
        val lost = mutableListOf<String>()
        for (a in ACTIONS) for (t in listOf("*$a*", "*$a* Na gut.", "Ciao, Tay. *$a* Und du?", "Hm, *$a* ich weiß nicht.", "Komm her *$a*")) {
            for (l in listOf("it", "es", "fr", "en", "ru", null)) if (u(t, l, l?.let(::book)) != t) lost += "$l: $t"
        }
        assertEquals(emptyList<String>(), lost)
        Lang.en = true
        assertEquals("“grazie” means “thanks”. *nods slowly* Ciao!", u("*grazie* means *thanks*. *nods slowly* *Ciao!*"))
        for (a in listOf("laughs", "leans back and taps the table", "pushes the mug over", "quietly pours you some tea")) assertEquals("*$a* Well.", u("*$a* Well."))
    }

    private val ACTIONS = listOf(
        "boxt dir gegen die Schulter, so dass dein Met überschwappt",
        "deutet mit dem Kinn zur Feuerstelle",
        "grinst",
        "grinst breit und lehnt sich an den Pfosten, Kettenhemd klirrt leise",
        "grinst schief",
        "grinst schief und tippt mit dem Horn gegen deine Brust",
        "grinst schief, die Narbe zieht sich über die Lippe",
        "hebt den Blick vom Holz, und für einen Moment ist da ein Lächeln, das schnell wieder verschwindet",
        "hebt den Blick von einer halb verschmierten Rune und mustert dich über den Rand des Notizbuchs",
        "hebt den Kopf vom Holz, und ein Mundwinkel zuckt",
        "hebt den Kopf vom Horn, grinst breit und schiebt dir den Becher über den Tisch",
        "hebt den Kopf von den Notizen und zieht die Tinte von den Fingern",
        "hebt den Kopf, die Schnitzerei ruht auf dem Knie",
        "hebt die Augenbrauen und lehnt sich mit verschränkten Armen zurück, eine Spur Belustigung im Blick",
        "hebt eine Braue und sieht dich über den Feuerrand an",
        "klopft die kalte Pfeife am Stiefel aus und grinst",
        "klopft mit dem Messer gegen das Holz",
        "kratzt sich am Bart und zieht die Stirn in Falten, als hätte er gerade eine Fährte verloren",
        "kratzt sich am Kinn",
        "kratzt sich am Ohr",
        "lacht laut und schlägt dir gegen die Schulter, dass der Met im Horn schwappt",
        "lacht laut und wischt sich einen Tropfen aus dem Bart",
        "lacht und haut dir auf den Rücken",
        "lacht und schlägt dir auf die Schulter",
        "legt das Schnitzmesser beiseite und hebt den Kopf",
        "legt den Federkiel weg und lehnt sich über den Tisch, die Hand am Kinn",
        "legt den Kopf schief und lacht leise",
        "legt den Schnitzkram beiseite und mustert dich kurz über den Rand der Pfeife hinweg",
        "legt die Feder quer über das Notizbuch und schiebt es dir hin, ohne den Blick von deinem Gesicht zu nehmen",
        "legt die Laute beiseite und beugt sich grinsend über den Tisch",
        "lehnt den Kopf zurück an die Wand, Pfeife im Mundwinkel, die nicht brennt",
        "lehnt sich mit dem Rücken an den Stamm und sieht dich an, als hättest du gerade etwas Dummes gefragt",
        "lehnt sich mit dem Rücken an die Wand und kaut langsam",
        "lehnt sich mit verschränkten Armen zurück und beobachtet, wie du den Becher anstarrst",
        "lehnt sich vor, stützt das Kinn auf die Faust und grinst breit",
        "lehnt sich zurück und hebt das Horn, ohne zu trinken",
        "lehnt sich zurück und klopft mit dem Finger auf den Tisch",
        "lehnt sich zurück, Brunhild schnappt sich einen Banner-Zipfel vom Nebentisch und du tust, als hättest du es nicht gesehen",
        "lehnt sich zurück, Kettenhemd klirrt",
        "lässt die Laute kurz einen schiefen Akkord spielen, dann grinst du breit an",
        "nickt zum Feuer hin, als wäre das Teil des Plans",
        "nimmt die Feder vom Ohr und tippt damit auf dein Notizbuch, wo du eben gar nichts geschrieben hast",
        "reicht dir lachend den Krug",
        "schiebt die Maronen ein Stück zu dir hinüber, als wäre das die Belohnung",
        "schiebt die Tintenflasche beiseite und stützt das Kinn auf die Hand",
        "schiebt dir das Horn hin",
        "schiebt dir das Horn hin, grinst schief",
        "schiebt dir den Becher mit dem heißen Kaffee hin, bevor sie weiterredet",
        "schiebt dir den Becher rüber, ein kurzer Blick",
        "schiebt dir den Brotkanten zurück, den du beinahe vergessen hast",
        "schiebt dir den Krug hin",
        "schiebt dir den Krug hin und stützt das Kinn auf die Hand",
        "schiebt dir den Wasserschlauch rüber",
        "schiebt dir die Maronen wieder näher, als müsste sie auf dich aufpassen",
        "schiebt dir ein Stück Dörrfleisch hin",
        "schiebt dir ein Stück Dörrfleisch hin, ohne aufzublicken",
        "schiebt dir ein Stück Maronen über den Tisch",
        "schiebt dir einen Blick zu, der sagt, dass sie gerade lieber etwas anderes fragen würde",
        "schiebt dir einen Brotkanten hin, den sie halb angeknabbert hat",
        "schiebt dir grinsend den Krug rüber, bevor du überhaupt Danke sagen kannst",
        "sieht von der Karte auf, auf der sie gerade mit Kreide Runen nachzieht, und legt den Kopf schief",
        "stemmt die Ellbogen auf den Tisch und sieht dich von unten herauf an, Brunhild knabbert derweil an deinem Stiefel",
        "stochert mit dem Messer in der Glut, bis ein Funke hochsteigt",
        "tippt auf den Becher",
        "tippt auf die Tischplatte",
        "tippt dir mit dem Finger auf die Nase",
        "tippt dir mit dem Horn gegen die Brust",
        "tippt dir mit dem Plektrum gegen die Brust",
        "tippt mit dem Federkiel auf die Tischkante",
        "tippt mit dem Finger auf den Holzspan in deiner Hand",
        "tippt mit dem Finger auf den Tintenfleck an deiner Manschette",
        "tippt mit dem Finger auf den Tisch, grinst schief",
        "tippt mit dem Horn auf den Tisch",
        "tippt mit der Feder gegen den Becher",
        "tippt mit der Kreide an dein Notizbuch",
        "verschränkt die Arme über den Tintenflecken und hebt eine Braue",
        "wirft ein Scheit in die Glut, der Rauch zieht schräg über deine Schulter",
        "wischt sich einen Tintenfleck vom Daumen",
        "zeigt auf den Krug",
        "zeigt mit dem Horn zur Tür",
        "zeigt mit dem Messer auf dich, dann auf den Feuerkreis",
        "zieht Brunhild vom Banner weg, die natürlich sofort wieder zurückwill",
        "zieht an der kalten Pfeife",
        "zieht den Mantel enger, Asche hebt im Schatten den Kopf",
        "zieht die Pfeife aus dem Mund, deutet damit auf dich",
        "zieht eine Braue hoch",
        "zieht eine Braue hoch und trinkt einen großen Schluck Met",
        "zieht eine Braue hoch, als wolle sie prüfen, ob du es ernst meinst",
        "zupft an der Laute",
        "zupft an der Laute, die falsch quakt",
        "zupft grinsend an der Laute, ohne den Blick von dir zu nehmen",
        "zwinkert",
        "nickt", "seufzt leise", "leise, fast zärtlich", "ein kurzes Grinsen", "Schweigt eine Weile.", "Brandt hebt den Kopf.", "Sie lehnt sich zurück.")
}
