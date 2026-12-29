package familytree.core

import java.util.UUID

/** An immutable family. Every change returns a new one, which makes undo trivial. */
class Family(val people: List<Person>) {
    private val byId = people.associateBy { it.id }
    private val children = people.filter { it.parentId != null }.groupBy { it.parentId!! }

    val size get() = people.size

    operator fun get(id: String?): Person? = byId[id]

    fun spouse(p: Person): Person? = byId[p.spouseId]

    fun parents(p: Person): List<Person> {
        val parent = byId[p.parentId] ?: return emptyList()
        return listOfNotNull(parent, spouse(parent))
    }

    fun children(p: Person): List<Person> =
        children[p.id].orEmpty() + children[p.spouseId].orEmpty()

    fun siblings(p: Person): List<Person> =
        byId[p.parentId]?.let { children(it) }.orEmpty().filter { it.id != p.id }

    /** The surname most people share, for the title. */
    fun surname(): String? = people
        .mapNotNull { it.name.trim().split(Regex("\\s+")).takeIf { words -> words.size > 1 }?.last() }
        .groupingBy { it }.eachCount()
        .maxByOrNull { it.value }?.takeIf { it.value > 1 }?.key

    /** Relatives that can still be added to [p]: one of each parent, one spouse. */
    fun canAdd(p: Person): Set<Relative> = buildSet {
        val parentGenders = parents(p).map { it.gender }
        if (Gender.MALE !in parentGenders) add(Relative.FATHER)
        if (Gender.FEMALE !in parentGenders) add(Relative.MOTHER)
        if (p.spouseId == null) add(if (p.gender == Gender.MALE) Relative.WIFE else Relative.HUSBAND)
        if (parentGenders.isNotEmpty()) {
            add(Relative.BROTHER)
            add(Relative.SISTER)
        }
        add(Relative.SON)
        add(Relative.DAUGHTER)
    }

    fun addPerson(details: Details): Pair<Family, Person> {
        val person = clean(details).toPerson("independent")
        return checked(people + person) to person
    }

    fun addRelative(toId: String, relative: Relative, details: Details): Pair<Family, Person> {
        val to = byId[toId] ?: throw FamilyError("That person is no longer in the tree.")
        if (relative !in canAdd(to)) {
            throw FamilyError("${to.name} cannot have another ${relative.label.lowercase()} added.")
        }
        val draft = clean(details.copy(gender = relative.gender)).toPerson(relative.label)
        return when (relative) {
            Relative.SON, Relative.DAUGHTER -> draft.copy(parentId = to.id).let { checked(people + it) to it }
            Relative.BROTHER, Relative.SISTER -> draft.copy(parentId = to.parentId).let { checked(people + it) to it }
            Relative.HUSBAND, Relative.WIFE -> marry(to, draft.copy(relationType = "Spouse"))
            Relative.FATHER, Relative.MOTHER -> {
                val known = byId[to.parentId]
                if (known != null) {
                    marry(known, draft.copy(relationType = "Spouse"))
                } else {
                    val parent = draft.copy(relationType = "independent")
                    checked(replace(to.copy(parentId = parent.id)) + parent) to parent
                }
            }
        }
    }

    fun update(id: String, details: Details): Family {
        val old = byId[id] ?: throw FamilyError("That person is no longer in the tree.")
        val new = clean(details)
        if (new.gender != old.gender && old.spouseId != null) {
            throw FamilyError("${old.name} is married in this tree, so the gender cannot be changed.")
        }
        return Family(replace(old.copy(name = new.name, gender = new.gender, place = new.place, phone = new.phone)))
    }

    /** Children stay with the surviving parent. */
    fun delete(id: String): Family {
        val gone = byId[id] ?: return this
        return Family(
            people.filter { it.id != id }.map {
                it.copy(
                    parentId = if (it.parentId == id) gone.spouseId else it.parentId,
                    spouseId = if (it.spouseId == id) null else it.spouseId,
                )
            },
        )
    }

    private fun marry(existing: Person, new: Person): Pair<Family, Person> {
        val spouse = new.copy(spouseId = existing.id)
        return checked(replace(existing.copy(spouseId = spouse.id)) + spouse) to spouse
    }

    private fun replace(person: Person) = people.map { if (it.id == person.id) person else it }

    private fun checked(list: List<Person>): Family {
        if (list.size > MAX_PEOPLE) throw FamilyError("A tree can hold up to $MAX_PEOPLE people.")
        return Family(list)
    }

    private fun Details.toPerson(type: String) =
        Person(UUID.randomUUID().toString(), name, gender, place, phone, relationType = type)

    companion object {
        const val MAX_PEOPLE = 5000
        const val MAX_NAME = 80
        const val MAX_FIELD = 120
        val EMPTY = Family(emptyList())

        fun clean(d: Details): Details {
            val name = tidy(d.name, MAX_NAME)
            if (name.isEmpty()) throw FamilyError("Enter a name.")
            return d.copy(name = name, place = tidy(d.place, MAX_FIELD), phone = tidy(d.phone, MAX_FIELD))
        }

        /** One line, no control or text-direction characters, limited length. */
        fun tidy(text: String, max: Int): String = text
            .map { if (it.isWhitespace()) ' ' else it }.joinToString("")
            .filterNot { it.isISOControl() || it in '\u202a'..'\u202e' || it in '\u2066'..'\u2069' }
            .replace(Regex(" +"), " ")
            .trim().take(max).trimEnd { it.isHighSurrogate() || it.isWhitespace() }
    }
}
