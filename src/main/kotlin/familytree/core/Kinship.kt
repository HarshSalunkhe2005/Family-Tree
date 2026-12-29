package familytree.core

enum class Language(val label: String) { ENGLISH("English"), HINDI("हिन्दी"), MARATHI("मराठी") }

/**
 * @property term the name for the relation, such as "Uncle" or "Kaka (काका)"
 * @property sentence the same thing step by step, which is always exact
 * @property path everyone on the way, for highlighting
 */
data class Relation(val term: String, val sentence: String, val path: List<String>)

/**
 * Names relations. The route between two people becomes a code, one letter per
 * step: F father, M mother, S son, D daughter, H husband, W wife, B brother,
 * Z sister. "FBS" is a father's brother's son: Cousin, Chachera Bhai, Chulat Bhau.
 */
object Kinship {
    /** What is [a] to [b]? */
    fun between(family: Family, a: Person, b: Person, language: Language): Relation {
        if (a.id == b.id) {
            return Relation(pick(language, "Same person", "Swayam (स्वयं)", "Swatah (स्वतः)"), "", listOf(a.id))
        }
        val route = route(family, b, a) ?: return Relation(
            pick(language, "Not connected", "Koi rishta nahi (कोई रिश्ता नहीं)", "Naate nahi (नाते नाही)"),
            pick(
                language,
                "No link between ${a.name} and ${b.name} is recorded in this tree.",
                "इस वंशवृक्ष में ${a.name} और ${b.name} के बीच कोई संबंध दर्ज नहीं है।",
                "या वंशवृक्षात ${a.name} आणि ${b.name} यांच्यात नाते नोंदलेले नाही.",
            ),
            emptyList(),
        )
        val code = encode(route)
        val term = when (language) {
            Language.ENGLISH -> english(code)
            Language.HINDI -> hindi(code) ?: "Rishtedar (रिश्तेदार)"
            Language.MARATHI -> marathi(code, b.gender) ?: "Natevaik (नातेवाईक)"
        }
        val sentence = when (language) {
            Language.ENGLISH -> "${a.name} is ${possessive(b.name)} ${chainEnglish(code)}."
            Language.HINDI -> "${a.name}, ${b.name} ${chainHindi(code)}।"
            Language.MARATHI -> "${a.name}, ${b.name} ${chainMarathi(code)}."
        }
        return Relation(term, sentence, listOf(b.id) + route.map { it.second.id })
    }

    private enum class Step { UP, DOWN, ACROSS }

    /** Shortest route; between equals, the one with fewer marriages. */
    private fun route(family: Family, from: Person, to: Person): List<Pair<Step, Person>>? {
        val cameFrom = hashMapOf<String, Pair<Person, Step>?>(from.id to null)
        val cost = hashMapOf(from.id to 0)
        val queue = java.util.PriorityQueue<Pair<Int, Person>>(compareBy { it.first })
        queue.add(0 to from)
        while (queue.isNotEmpty()) {
            val (soFar, p) = queue.remove()
            if (soFar > cost.getValue(p.id)) continue
            if (p.id == to.id) break
            val next = family.parents(p).map { Step.UP to it } +
                family.children(p).map { Step.DOWN to it } +
                listOfNotNull(family.spouse(p)).map { Step.ACROSS to it }
            for ((step, person) in next) {
                val total = soFar + if (step == Step.ACROSS) 1001 else 1000
                if (total < (cost[person.id] ?: Int.MAX_VALUE)) {
                    cost[person.id] = total
                    cameFrom[person.id] = p to step
                    queue.add(total to person)
                }
            }
        }
        if (to.id !in cameFrom) return null
        val route = ArrayDeque<Pair<Step, Person>>()
        var at = to
        while (at.id != from.id) {
            val (previous, step) = cameFrom.getValue(at.id)!!
            route.addFirst(step to at)
            at = previous
        }
        return route
    }

    private fun encode(route: List<Pair<Step, Person>>): String = buildString {
        var i = 0
        while (i < route.size) {
            val (step, person) = route[i]
            val male = person.gender == Gender.MALE
            val next = route.getOrNull(i + 1)
            if (step == Step.UP && next?.first == Step.DOWN) {
                append(if (next.second.gender == Gender.MALE) 'B' else 'Z')
                i++
            } else {
                append(
                    when (step) {
                        Step.UP -> if (male) 'F' else 'M'
                        Step.DOWN -> if (male) 'S' else 'D'
                        Step.ACROSS -> if (male) 'H' else 'W'
                    },
                )
            }
            i++
        }
    }

    private fun pick(language: Language, en: String, hi: String, mr: String) = when (language) {
        Language.ENGLISH -> en
        Language.HINDI -> hi
        Language.MARATHI -> mr
    }

    // English

    private fun possessive(name: String) = if (name.endsWith("s")) "$name'" else "$name's"

    private val englishWords = mapOf(
        'F' to "father", 'M' to "mother", 'S' to "son", 'D' to "daughter",
        'H' to "husband", 'W' to "wife", 'B' to "brother", 'Z' to "sister",
    )

    private fun chainEnglish(code: String) = code.map { englishWords.getValue(it) }.joinToString("'s ")

    internal fun english(code: String): String {
        val female = code.last() in "MDWZ"
        val inner = code.trim('H', 'W')
        if (inner.isEmpty()) return if (female) "Wife" else "Husband"
        val before = code.first() in "HW"
        val after = code.length > 1 && code.last() in "HW"
        if (inner.any { it in "HW" }) {
            return if (Regex("[SD][HW][FM]").matches(code)) {
                if (female) "Child's mother-in-law" else "Child's father-in-law"
            } else {
                "Relative by marriage"
            }
        }
        val sibling = inner.any { it in "BZ" }
        val up = inner.count { it in "FM" } + if (sibling) 1 else 0
        val down = inner.count { it in "SD" } + if (sibling) 1 else 0
        val term = blood(up, down, female)
        val closeKin = up == 0 || down == 0 || (up == 1 && down == 1)
        return when {
            before && after -> if (up == 1 && down == 1) "$term-in-law" else "Relative by marriage"
            before -> if (closeKin || (down == 1 && up == 2)) "$term-in-law" else "$term by marriage"
            after -> if (closeKin) "$term-in-law" else "$term by marriage"
            else -> term
        }
    }

    private fun blood(up: Int, down: Int, female: Boolean): String {
        fun greats(n: Int) = "Great-".repeat(maxOf(0, n))
        fun by(f: String, m: String) = if (female) f else m
        return when {
            down == 0 -> if (up == 1) by("Mother", "Father") else greats(up - 2) + by("Grandmother", "Grandfather")
            up == 0 -> if (down == 1) by("Daughter", "Son") else greats(down - 2) + by("Granddaughter", "Grandson")
            up == 1 && down == 1 -> by("Sister", "Brother")
            down == 1 -> greats(up - 2) + by("Aunt", "Uncle")
            up == 1 -> greats(down - 2) + by("Niece", "Nephew")
            else -> {
                val degree = minOf(up, down) - 1
                val removed = kotlin.math.abs(up - down)
                val name = if (degree == 1) "Cousin" else "${ordinal(degree)} cousin"
                when (removed) {
                    0 -> name
                    1 -> "$name once removed"
                    2 -> "$name twice removed"
                    else -> "$name $removed times removed"
                }
            }
        }
    }

    private fun ordinal(n: Int) = when (n) {
        1 -> "First"
        2 -> "Second"
        3 -> "Third"
        4 -> "Fourth"
        5 -> "Fifth"
        else -> if (n % 100 in 11..13) "${n}th" else n.toString() + when (n % 10) { 1 -> "st"; 2 -> "nd"; 3 -> "rd"; else -> "th" }
    }

    // Hindi

    private val hindiWords = mapOf(
        'F' to "पिता", 'M' to "माँ", 'S' to "बेटा", 'D' to "बेटी",
        'H' to "पति", 'W' to "पत्नी", 'B' to "भाई", 'Z' to "बहन",
    )

    private fun chainHindi(code: String): String {
        val words = code.mapIndexed { i, step ->
            val last = i == code.lastIndex
            val link = when {
                step in "MDWZ" -> "की"
                last && step in "SB" -> "का"
                else -> "के"
            }
            // Every masculine word but बेटा stays the same before के.
            val word = if (step == 'S' && !last) "बेटे" else hindiWords.getValue(step)
            "$link $word"
        }
        return words.joinToString(" ") + if (code.last() in "SDBZ") " है" else " हैं"
    }

    private val hindiTerms = mapOf(
        "H" to "Pati (पति)", "W" to "Patni (पत्नी)", "F" to "Pita (पिता)", "M" to "Maa (माँ)",
        "S" to "Beta (बेटा)", "D" to "Beti (बेटी)", "B" to "Bhai (भाई)", "Z" to "Behan (बहन)",
        "FF" to "Dada (दादा)", "FM" to "Dadi (दादी)", "MF" to "Nana (नाना)", "MM" to "Nani (नानी)",
        "FFF" to "Pardada (परदादा)", "FFM" to "Pardadi (परदादी)", "MFF" to "Parnana (परनाना)", "MFM" to "Parnani (परनानी)",
        "FMF" to "Pita ke Nana (पिता के नाना)", "FMM" to "Pita ki Nani (पिता की नानी)",
        "MMF" to "Maa ke Nana (माँ के नाना)", "MMM" to "Maa ki Nani (माँ की नानी)",
        "SS" to "Pota (पोता)", "SD" to "Poti (पोती)", "DS" to "Nati (नाती)", "DD" to "Natin (नातिन)",
        "SSS" to "Parpota (परपोता)", "SSD" to "Parpoti (परपोती)",
        "SW" to "Bahu (बहू)", "DH" to "Damad (दामाद)",
        "HF" to "Sasur (ससुर)", "HM" to "Saas (सास)", "WF" to "Sasur (ससुर)", "WM" to "Saas (सास)",
        "FB" to "Chacha / Tau (चाचा / ताऊ)", "FBW" to "Chachi / Tai (चाची / ताई)",
        "FZ" to "Bua (बुआ)", "FZH" to "Phupha (फूफा)",
        "MB" to "Mama (मामा)", "MBW" to "Mami (मामी)", "MZ" to "Mausi (मौसी)", "MZH" to "Mausa (मौसा)",
        "BS" to "Bhatija (भतीजा)", "BD" to "Bhatiji (भतीजी)", "ZS" to "Bhanja (भांजा)", "ZD" to "Bhanji (भांजी)",
        "BW" to "Bhabhi (भाभी)", "ZH" to "Jija (जीजा)",
        "HB" to "Devar / Jeth (देवर / जेठ)", "HZ" to "Nanad (ननद)", "WB" to "Sala (साला)", "WZ" to "Sali (साली)",
        "HBW" to "Devrani / Jethani (देवरानी / जेठानी)", "HZH" to "Nandoi (नंदोई)",
        "WBW" to "Salhaj (सलहज)", "WZH" to "Sadhu (साढ़ू)",
        "FBS" to "Chachera Bhai (चचेरा भाई)", "FBD" to "Chacheri Behan (चचेरी बहन)",
        "FZS" to "Phuphera Bhai (फुफेरा भाई)", "FZD" to "Phupheri Behan (फुफेरी बहन)",
        "MBS" to "Mamera Bhai (ममेरा भाई)", "MBD" to "Mameri Behan (ममेरी बहन)",
        "MZS" to "Mausera Bhai (मौसेरा भाई)", "MZD" to "Mauseri Behan (मौसेरी बहन)",
    )

    private val hindiInLaw = mapOf(
        "FF" to "Dadiya Sasur (ददिया ससुर)", "FM" to "Dadiya Saas (ददिया सास)",
        "MF" to "Naniya Sasur (ननिया ससुर)", "MM" to "Naniya Saas (ननिया सास)",
        "FB" to "Chachiya Sasur (चचिया ससुर)", "FZ" to "Phuphiya Saas (फुफिया सास)",
        "MB" to "Mamiya Sasur (ममिया ससुर)", "MZ" to "Mausiya Saas (मौसिया सास)",
    )

    private val childInLawParent = Regex("(SW|DH)[FM]")

    internal fun hindi(code: String): String? = hindiTerms[code]
        ?: if (code.first() in "HW") hindiInLaw[code.drop(1)]
        else if (childInLawParent.matches(code)) if (code.last() == 'F') "Samdhi (समधी)" else "Samdhan (समधन)"
        else null

    // Marathi

    /** Word at the end of a chain, its possessive ending, and its form mid-chain. */
    private val marathiWords = mapOf(
        'F' to Triple("वडील", "चे", "वडिलां"), 'M' to Triple("आई", "ची", "आई"),
        'S' to Triple("मुलगा", "चा", "मुला"), 'D' to Triple("मुलगी", "ची", "मुली"),
        'H' to Triple("पती", "चे", "पती"), 'W' to Triple("पत्नी", "ची", "पत्नी"),
        'B' to Triple("भाऊ", "चा", "भावा"), 'Z' to Triple("बहीण", "ची", "बहिणी"),
    )

    private fun chainMarathi(code: String): String {
        val text = StringBuilder("यां")
        code.forEachIndexed { i, step ->
            val (word, ending, stem) = marathiWords.getValue(step)
            if (i == code.lastIndex) text.append("$ending $word") else text.append("च्या $stem")
        }
        return "$text " + if (code.last() in "SDBZ") "आहे" else "आहेत"
    }

    private val marathiTerms = mapOf(
        "H" to "Pati / Navra (पती / नवरा)", "W" to "Patni / Bayko (पत्नी / बायको)",
        "F" to "Vadil / Baba (वडील / बाबा)", "M" to "Aai (आई)",
        "S" to "Mulga (मुलगा)", "D" to "Mulgi (मुलगी)", "B" to "Bhau (भाऊ)", "Z" to "Bahin (बहीण)",
        "SW" to "Sun (सून)", "DH" to "Javai (जावई)",
        "HF" to "Sasre (सासरे)", "HM" to "Sasu (सासू)", "WF" to "Sasre (सासरे)", "WM" to "Sasu (सासू)",
        "FB" to "Kaka (काका)", "FBW" to "Kaku (काकू)", "FZ" to "Aatya (आत्या)", "FZH" to "Aatoba (आतोबा)",
        "MB" to "Mama (मामा)", "MBW" to "Mami (मामी)", "MZ" to "Mavshi (मावशी)", "MZH" to "Mavsa / Kaka (मावसा / काका)",
        "BW" to "Vahini (वहिनी)", "ZH" to "Bhauji / Mehuna (भाऊजी / मेहुणा)",
        "HB" to "Dir (दीर)", "HZ" to "Nanand (नणंद)", "WB" to "Mehuna (मेहुणा)", "WZ" to "Mehuni (मेहुणी)",
        "HBW" to "Jau (जाऊ)", "WZH" to "Sadu (साडू)",
        "FBS" to "Chulat Bhau (चुलत भाऊ)", "FBD" to "Chulat Bahin (चुलत बहीण)",
        "FZS" to "Aate Bhau (आते भाऊ)", "FZD" to "Aate Bahin (आते बहीण)",
        "MBS" to "Mame Bhau (मामे भाऊ)", "MBD" to "Mame Bahin (मामे बहीण)",
        "MZS" to "Mavas Bhau (मावस भाऊ)", "MZD" to "Mavas Bahin (मावस बहीण)",
    )

    private val marathiInLaw = mapOf(
        "FB" to "Chulat Sasre (चुलत सासरे)", "FZ" to "Aate Sasu (आते सासू)",
        "MB" to "Mame Sasre (मामे सासरे)", "MZ" to "Mavas Sasu (मावस सासू)",
    )

    internal fun marathi(code: String, speaker: Gender): String? {
        val female = code.last() in "MDWZ"
        fun by(f: String, m: String) = if (female) f else m
        marathiTerms[code]?.let { return it }
        // A woman calls her brother's children bhacha and bhachi; a man, putnya and putni.
        if (code == "BS" || code == "BD") {
            return if (speaker == Gender.MALE) by("Putni (पुतणी)", "Putnya (पुतण्या)") else by("Bhachi (भाची)", "Bhacha (भाचा)")
        }
        return when {
            code == "ZS" || code == "ZD" -> by("Bhachi (भाची)", "Bhacha (भाचा)")
            Regex("[FM]{2}").matches(code) -> by("Aaji (आजी)", "Aajoba (आजोबा)")
            Regex("[FM]{3}").matches(code) -> by("Panji (पणजी)", "Panjoba (पणजोबा)")
            Regex("[SD]{2}").matches(code) -> by("Naat (नात)", "Natu (नातू)")
            Regex("[SD]{3}").matches(code) -> by("Panti (पणती)", "Pantu (पणतू)")
            Regex("[HW][FM]{2}").matches(code) -> by("Aaje Sasu (आजे सासू)", "Aaje Sasre (आजे सासरे)")
            childInLawParent.matches(code) -> by("Vihin (विहीण)", "Vyahi (व्याही)")
            code.first() in "HW" -> marathiInLaw[code.drop(1)]
            else -> null
        }
    }
}
