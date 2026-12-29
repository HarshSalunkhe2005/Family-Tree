package familytree

import familytree.core.*
import kotlin.random.Random
import kotlin.test.*

private val M = Gender.MALE
private val F = Gender.FEMALE

/** Four generations. Ravi is the centre; Meera is his wife, with her own family. */
fun sample(): Family {
    fun p(id: String, g: Gender, parent: String? = null, spouse: String? = null) =
        Person(id, id.replaceFirstChar(Char::uppercase) + " Patil", g, parentId = parent, spouseId = spouse)
    return Family(listOf(
        p("panjoba", M, spouse = "panji"), p("panji", F, spouse = "panjoba"),
        p("dada", M, "panjoba", "dadi"), p("dadi", F, "dadisfather", "dada"), p("dadisfather", M),
        p("pita", M, "dada", "aai"), p("aai", F, "nana", "pita"),
        p("kaka", M, "dada", "kaku"), p("kaku", F, spouse = "kaka"), p("kakason", M, "kaka"),
        p("bua", F, "dada", "phupha"), p("phupha", M, spouse = "bua"), p("buadaughter", F, "bua"),
        p("nana", M, spouse = "nani"), p("nani", F, spouse = "nana"),
        p("mama", M, "nana", "mami"), p("mami", F, spouse = "mama"), p("mamason", M, "mama"),
        p("mausi", F, "nana", "mausa"), p("mausa", M, spouse = "mausi"), p("mausidaughter", F, "mausi"),
        p("ravi", M, "pita", "meera"), p("tai", F, "pita", "jija"), p("jija", M, spouse = "tai"), p("bhanja", M, "tai"),
        p("bhau", M, "pita", "vahini"), p("vahini", F, spouse = "bhau"), p("bhatiji", F, "bhau"),
        p("meera", F, "sasur", "ravi"), p("sasur", M, "sasursfather", "saas"), p("saas", F, spouse = "sasur"), p("sasursfather", M),
        p("sala", M, "sasur", "salhaj"), p("salhaj", F, spouse = "sala"), p("sali", F, "sasur", "sadu"), p("sadu", M, spouse = "sali"),
        p("beta", M, "ravi", "bahu"), p("bahu", F, "vyahi", "beta"), p("vyahi", M, spouse = "vihin"), p("vihin", F, spouse = "vyahi"),
        p("beti", F, "ravi", "damad"), p("damad", M, spouse = "beti"), p("pota", M, "beta"), p("natin", F, "beti"),
        p("stranger", M),
    ))
}

class KinshipTest {
    private val f = sample()
    private fun ask(a: String, b: String, l: Language) = Kinship.between(f, f[a]!!, f[b]!!, l)

    @Test fun `every relation to Ravi has the right name in three languages`() {
        val expected = """
            pita|Father|Pita|Vadil
            aai|Mother|Maa|Aai
            dada|Grandfather|Dada|Aajoba
            nani|Grandmother|Nani|Aaji
            panjoba|Great-Grandfather|Pardada|Panjoba
            dadisfather|Great-Grandfather|Pita ke Nana|Panjoba
            kaka|Uncle|Chacha / Tau|Kaka
            kaku|Aunt by marriage|Chachi / Tai|Kaku
            bua|Aunt|Bua|Aatya
            phupha|Uncle by marriage|Phupha|Aatoba
            mama|Uncle|Mama|Mama
            mami|Aunt by marriage|Mami|Mami
            mausi|Aunt|Mausi|Mavshi
            mausa|Uncle by marriage|Mausa|Mavsa
            kakason|Cousin|Chachera Bhai|Chulat Bhau
            buadaughter|Cousin|Phupheri Behan|Aate Bahin
            mamason|Cousin|Mamera Bhai|Mame Bhau
            mausidaughter|Cousin|Mauseri Behan|Mavas Bahin
            tai|Sister|Behan|Bahin
            jija|Brother-in-law|Jija|Bhauji
            bhanja|Nephew|Bhanja|Bhacha
            vahini|Sister-in-law|Bhabhi|Vahini
            bhatiji|Niece|Bhatiji|Putni
            meera|Wife|Patni|Patni
            sasur|Father-in-law|Sasur|Sasre
            sasursfather|Grandfather-in-law|Dadiya Sasur|Aaje Sasre
            sala|Brother-in-law|Sala|Mehuna
            salhaj|Sister-in-law|Salhaj|Natevaik
            sadu|Brother-in-law|Sadhu|Sadu
            beta|Son|Beta|Mulga
            bahu|Daughter-in-law|Bahu|Sun
            damad|Son-in-law|Damad|Javai
            pota|Grandson|Pota|Natu
            natin|Granddaughter|Natin|Naat
            vyahi|Child's father-in-law|Samdhi|Vyahi
            vihin|Child's mother-in-law|Samdhan|Vihin
            stranger|Not connected|Koi rishta nahi|Naate nahi
            ravi|Same person|Swayam|Swatah
        """.trimIndent().lines()
        for (line in expected) {
            val (who, en, hi, mr) = line.trim().split("|")
            assertEquals(en, ask(who, "ravi", Language.ENGLISH).term, "$who in English")
            assertTrue(ask(who, "ravi", Language.HINDI).term.startsWith(hi), "$who: ${ask(who, "ravi", Language.HINDI).term}")
            assertTrue(ask(who, "ravi", Language.MARATHI).term.startsWith(mr), "$who: ${ask(who, "ravi", Language.MARATHI).term}")
        }
    }

    @Test fun `seen from the wife`() {
        assertEquals("Husband", ask("ravi", "meera", Language.ENGLISH).term)
        assertTrue(ask("bhau", "meera", Language.MARATHI).term.startsWith("Dir"))
        assertTrue(ask("tai", "meera", Language.HINDI).term.startsWith("Nanad"))
        assertTrue(ask("vahini", "meera", Language.MARATHI).term.startsWith("Jau"))
        assertTrue(ask("jija", "meera", Language.HINDI).term.startsWith("Nandoi"))
    }

    @Test fun `a woman calls her brother's daughter bhachi`() =
        assertTrue(ask("bhatiji", "tai", Language.MARATHI).term.startsWith("Bhachi"))

    @Test fun `sentences spell out each step`() {
        assertEquals("Mamason Patil is Ravi Patil's mother's brother's son.", ask("mamason", "ravi", Language.ENGLISH).sentence)
        assertEquals("Mamason Patil, Ravi Patil की माँ के भाई का बेटा है।", ask("mamason", "ravi", Language.HINDI).sentence)
        assertEquals("Mamason Patil, Ravi Patil यांच्या आईच्या भावाचा मुलगा आहे.", ask("mamason", "ravi", Language.MARATHI).sentence)
        assertEquals("Meera Patil, Ravi Patil की पत्नी हैं।", ask("meera", "ravi", Language.HINDI).sentence)
        assertEquals("Meera Patil, Ravi Patil यांची पत्नी आहेत.", ask("meera", "ravi", Language.MARATHI).sentence)
        assertEquals("Pota Patil, Kaka Patil के भाई के बेटे के बेटे का बेटा है।", ask("pota", "kaka", Language.HINDI).sentence)
    }

    @Test fun `distant English terms`() {
        mapOf(
            "FFB" to "Great-Uncle", "FFBS" to "Cousin once removed", "FFBSS" to "Second cousin", "FBSS" to "Cousin once removed",
            "FFFBSSS" to "Third cousin", "BSD" to "Great-Niece", "FFFF" to "Great-Great-Grandfather", "SDS" to "Great-Grandson",
            "HMB" to "Uncle-in-law", "FBSW" to "Cousin by marriage", "SWFB" to "Relative by marriage", "SSW" to "Granddaughter-in-law",
        ).forEach { (code, term) -> assertEquals(term, Kinship.english(code), code) }
    }

    @Test fun `the path starts and ends at the two people`() =
        assertEquals(listOf("ravi", "pita", "dada", "kaka", "kakason"), ask("kakason", "ravi", Language.ENGLISH).path)
}

class FamilyTest {
    private fun d(name: String, g: Gender = M) = Details(name, g)

    @Test fun `building a family from one person`() {
        var (f, ravi) = Family.EMPTY.addPerson(d("  Ravi   Patil "))
        assertEquals("Ravi Patil", ravi.name)
        val (f1, mother) = f.addRelative(ravi.id, Relative.MOTHER, d("Asha", M))
        assertEquals(F, mother.gender)
        val (f2, father) = f1.addRelative(ravi.id, Relative.FATHER, d("Mohan"))
        val (f3, sister) = f2.addRelative(ravi.id, Relative.SISTER, d("Tara"))
        assertEquals(setOf(mother.id, father.id), f3.parents(f3[ravi.id]!!).map { it.id }.toSet())
        assertEquals(listOf(sister.id), f3.siblings(f3[ravi.id]!!).map { it.id })
        assertFailsWith<FamilyError> { f3.addRelative(ravi.id, Relative.FATHER, d("Other")) }
        assertFailsWith<FamilyError> { f3.addRelative(ravi.id, Relative.HUSBAND, d("Other")) }
        assertFailsWith<FamilyError> { f3.addPerson(d("  ")) }
        assertEquals(1, f.size)
    }

    @Test fun `children stay with the surviving parent`() {
        val f = sample().delete("pita")
        assertEquals("aai", f["ravi"]!!.parentId)
        assertNull(f["aai"]!!.spouseId)
        val g = f.delete("aai")
        assertNull(g["ravi"]!!.parentId)
        assertTrue(g.people.none { it.parentId in setOf("pita", "aai") })
    }

    @Test fun `gender is fixed while married`() {
        assertFailsWith<FamilyError> { sample().update("ravi", d("Ravi", F)) }
        assertEquals(F, sample().update("pota", d("Pota", F))["pota"]!!.gender)
    }

    @Test fun `surname is the shared one`() {
        assertEquals("Patil", sample().surname())
        assertNull(Family.EMPTY.surname())
    }
}

class FileTest {
    @Test fun `round trip`() = assertEquals(sample().people, FamilyFile.read(FamilyFile.write(sample())).family.people)

    @Test fun `reads version 1 files`() {
        val old = """[{"id":"1","name":"Raj","gender":"male","place":"","phone":"","parentId":null,"spouseId":"2","relationType":"independent"},
            {"id":"2","name":"Sita","gender":"female","spouseId":"1","label":"extra"},{"id":3,"name":"Om","gender":"male","parentId":"1","phone":98}]"""
        val (f, repairs) = FamilyFile.read(old)
        assertEquals(emptyList(), repairs)
        assertEquals("98", f["3"]!!.phone)
        assertEquals(2, f.parents(f["3"]!!).size)
    }

    @Test fun `repairs broken links and says so`() {
        val (f, repairs) = FamilyFile.read("""[{"id":"1","name":"","gender":"x","parentId":"gone","spouseId":"2"},{"id":"2","name":"B","gender":"female"},
            {"id":"3","name":"C","gender":"male","spouseId":"2"},{"id":"4","name":"D","gender":"male","spouseId":"4","parentId":"4"}]""")
        assertEquals("1", f["2"]!!.spouseId)
        assertNull(f["3"]!!.spouseId)
        assertNull(f["4"]!!.parentId)
        assertEquals(7, repairs.size, repairs.toString())
    }

    @Test fun `refuses what is not a tree`() {
        val bad = listOf(
            "", "{}", "null", "[1]", "[{}]", "nope", "[".repeat(200_000), "[" + """{"a":""".repeat(50_000),
            """[{"id":"1","name":"A","gender":"male"},{"id":"1","name":"B","gender":"male"}]""",
            """[{"id":"1","name":{"x":1},"gender":"male"}]""",
            """[{"id":"1","name":"A","gender":"male","parentId":"2"},{"id":"2","name":"B","gender":"male","parentId":"1"}]""",
            // Married to one's own grandchild: a loop only through the marriage.
            """[{"id":"1","name":"A","gender":"male","spouseId":"3"},{"id":"2","name":"B","gender":"male","parentId":"1"},{"id":"3","name":"C","gender":"female","spouseId":"1","parentId":"2"}]""",
            (0..5000).joinToString(",", "[", "]") { """{"id":"$it","name":"A","gender":"male"}""" },
        )
        bad.forEachIndexed { i, text -> assertFailsWith<FamilyError>("case $i") { FamilyFile.read(text) } }
    }

    @Test fun `strips characters that could disguise text`() {
        val (f, _) = FamilyFile.read("""[{"id":"1","name":"Ra\u202evi\n\u0007 P","gender":"male","place":"${"x".repeat(500)}"}]""")
        assertEquals("Ravi P", f["1"]!!.name)
        assertEquals(Family.MAX_FIELD, f["1"]!!.place.length)
    }
}

class StorageTest {
    private val dir = kotlin.io.path.createTempDirectory("familytree")
    private fun files(sub: String = "") = dir.resolve(sub).toFile().listFiles().orEmpty().map { it.name }.sorted()

    @AfterTest fun clean() { dir.toFile().deleteRecursively() }

    @Test fun `saves, reloads and leaves no temporary file`() {
        val s = Storage(dir)
        assertTrue(s.open())
        assertEquals(0, s.load().family.size)
        s.save(sample())
        assertEquals(sample().people, s.load().family.people)
        assertEquals(listOf(".lock", "family.json"), files())
        s.close()
    }

    @Test fun `only one window at a time`() {
        val first = Storage(dir)
        assertTrue(first.open())
        assertFalse(Storage(dir).open())
        first.close()
        val again = Storage(dir)
        assertTrue(again.open())
        again.close()
    }

    @Test fun `a damaged file falls back to the backup and is kept`() {
        Storage(dir).save(sample())
        Storage(dir).save(sample().delete("ravi")) // a new session backs up first
        dir.resolve("family.json").toFile().writeText("""[{"id":"1","na""")
        val (family, notes) = Storage(dir).load()
        assertEquals(sample().people, family.people)
        assertEquals(1, notes.size)
        assertTrue(files().any { it.startsWith("family-damaged-") })
    }

    @Test fun `keeps the last 20 backups`() {
        val s = Storage(dir)
        s.save(sample())
        repeat(25) { s.backup(); Thread.sleep(2) }
        assertEquals(Storage.KEEP, files("backups").size)
    }
}

class LayoutTest {
    private fun check(f: Family, collapsed: Set<String> = emptySet()): TreeLayout {
        val l = TreeLayout.of(f, collapsed)
        for ((_, row) in l.cards.values.groupBy { it.y }) {
            val xs = row.map { it.x }.sorted()
            for ((a, b) in xs.zipWithNext()) assertTrue(b - a >= TreeLayout.CARD_W + TreeLayout.GAP - 0.5f, "cards overlap: $a $b")
        }
        assertTrue(l.cards.values.all { it.x >= 0 && it.y >= 0 && it.x + TreeLayout.CARD_W <= l.width && it.y + TreeLayout.CARD_H <= l.height })
        for (t in l.threads) {
            assertTrue(t.toY > t.fromY, "child above parent")
            assertTrue(t.bend > t.fromY && t.bend < t.toY, "thread bends outside its gap")
        }
        return l
    }

    @Test fun `nobody is missing and nothing overlaps`() {
        val l = check(sample())
        assertEquals(sample().size, l.cards.size)
        for (p in sample().people) p.spouseId?.let { assertEquals(l.cards[p.id]!!.y, l.cards[it]!!.y) }
        assertEquals(sample().people.count { it.parentId != null }, l.threads.size)
    }

    @Test fun `brothers and sisters share a row, and families do not share a thread`() {
        val f = sample()
        val l = check(f)
        for (p in f.people) for (s in f.siblings(p)) assertEquals(l.cards[p.id]!!.y, l.cards[s.id]!!.y, "${p.id} and ${s.id}")
        for (a in l.threads) for (b in l.threads) {
            if (a.unit == b.unit || a.bend != b.bend) continue
            val apart = maxOf(a.fromX, a.toX) < minOf(b.fromX, b.toX) || maxOf(b.fromX, b.toX) < minOf(a.fromX, a.toX)
            assertTrue(apart, "${a.childId} and ${b.childId} share a thread")
        }
    }

    @Test fun `folding everything leaves only the oldest couples`() {
        val l = check(sample(), TreeLayout.foldAll(sample()))
        assertEquals(setOf("panjoba", "panji", "nana", "nani", "sasursfather", "stranger"), l.cards.keys)
    }

    @Test fun `folding hides descendants and the in-laws who came with them`() {
        val f = sample()
        val unit = TreeLayout.unitOf(f, f["ravi"]!!)
        val l = check(f, setOf(unit))
        for (gone in listOf("beta", "bahu", "pota", "vyahi", "vihin", "natin")) assertFalse(gone in l.cards, gone)
        for (here in listOf("ravi", "meera", "sala", "kaka", "stranger")) assertTrue(here in l.cards, here)
        assertEquals(6, l.knots.single { it.unit == unit }.hidden)
    }

    @Test fun `random families, with cousins marrying, always lay out`() {
        repeat(150) { seed ->
            val r = Random(seed)
            var f = Family.EMPTY.addPerson(Details("Root", M)).first
            repeat(r.nextInt(5, 90)) {
                val p = f.people.random(r)
                f = f.addRelative(p.id, f.canAdd(p).random(r), Details("P$it", M)).first
            }
            // Marry a few people already in the tree, across branches and generations.
            repeat(3) {
                val a = f.people.filter { it.spouseId == null && it.gender == M }.randomOrNull(r)
                val b = f.people.filter { it.spouseId == null && it.gender == F }.randomOrNull(r)
                if (a != null && b != null) {
                    val joined = f.people.map { if (it.id == a.id) it.copy(spouseId = b.id) else if (it.id == b.id) it.copy(spouseId = a.id) else it }
                    try { f = FamilyFile.read(FamilyFile.write(Family(joined))).family } catch (_: FamilyError) { }
                }
            }
            assertEquals(f.size, check(f).cards.size, "seed $seed")
            val some = f.people.shuffled(r).take(3).map { TreeLayout.unitOf(f, it) }.toSet()
            check(f, some)
            for (l in Language.entries) repeat(20) { Kinship.between(f, f.people.random(r), f.people.random(r), l) }
        }
    }

    @Test fun `five thousand people lay out quickly`() {
        val people = (0 until 5000).map { Person("p$it", "P$it", if (it % 2 == 0) M else F, parentId = if (it == 0) null else "p${(it - 1) / 3}") }
        val f = Family(people)
        val start = System.nanoTime()
        assertEquals(5000, TreeLayout.of(f).cards.size)
        assertTrue(System.nanoTime() - start < 3_000_000_000, "took ${(System.nanoTime() - start) / 1_000_000} ms")
        assertTrue(TreeLayout.startCollapsed(f).isNotEmpty())
    }
}
