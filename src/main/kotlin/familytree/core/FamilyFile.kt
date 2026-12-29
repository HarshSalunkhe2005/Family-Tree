package familytree.core

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

data class Loaded(val family: Family, val repairs: List<String>)

/** Reads and writes the JSON format. Files are untrusted: anyone may have made them. */
object FamilyFile {
    const val MAX_BYTES = 10 * 1024 * 1024
    private const val MAX_ID = 100
    private val json = Json { prettyPrint = true; encodeDefaults = true }

    fun write(family: Family): String = json.encodeToString(family.people)

    fun read(text: String): Loaded {
        if (text.length > MAX_BYTES) throw FamilyError("This file is too large to be a family tree.")
        // Real files nest two levels. A deep one could exhaust the parser's stack.
        if (depth(text) > 20) throw FamilyError(NOT_A_TREE)
        val root = try {
            json.parseToJsonElement(text.removePrefix("\uFEFF"))
        } catch (_: SerializationException) {
            throw FamilyError(NOT_A_TREE)
        }
        val rows = root as? JsonArray ?: throw FamilyError(NOT_A_TREE)
        if (rows.size > Family.MAX_PEOPLE) throw FamilyError("A tree can hold up to ${Family.MAX_PEOPLE} people.")

        val repairs = mutableListOf<String>()
        val people = rows.mapIndexed { i, row -> person(row as? JsonObject ?: throw FamilyError(NOT_A_TREE), i + 1, repairs) }
        if (people.distinctBy { it.id }.size != people.size) {
            throw FamilyError("Two people in this file share one ID, so their links cannot be trusted.")
        }
        val linked = repairLinks(people, repairs)
        if (hasLoop(linked)) throw FamilyError("Someone in this file is their own ancestor. Fix the parents and try again.")
        return Loaded(linked, repairs)
    }

    private fun person(row: JsonObject, number: Int, repairs: MutableList<String>): Person {
        fun text(key: String): String? = when (val value = row[key]) {
            null, is JsonNull -> null
            is JsonPrimitive -> value.content
            else -> throw FamilyError("Entry $number has an unreadable \"$key\".")
        }
        val id = text("id")?.takeIf { it.isNotBlank() && it.length <= MAX_ID }
            ?: throw FamilyError("Entry $number has no usable ID.")
        val name = Family.tidy(text("name").orEmpty(), Family.MAX_NAME).ifEmpty {
            repairs += "Entry $number had no name."
            "Unnamed"
        }
        val gender = when (text("gender")?.lowercase()) {
            "male" -> Gender.MALE
            "female" -> Gender.FEMALE
            else -> Gender.MALE.also { repairs += "$name had no gender, so was set to male." }
        }
        return Person(
            id, name, gender,
            Family.tidy(text("place").orEmpty(), Family.MAX_FIELD),
            Family.tidy(text("phone").orEmpty(), Family.MAX_FIELD),
            text("parentId")?.ifBlank { null },
            text("spouseId")?.ifBlank { null },
            Family.tidy(text("relationType") ?: "independent", 30),
        )
    }

    private fun repairLinks(people: List<Person>, repairs: MutableList<String>): Family {
        val byId = people.associateBy { it.id }.toMutableMap()
        for (p in people) {
            if (p.parentId != null && (p.parentId !in byId || p.parentId == p.id)) {
                byId[p.id] = byId.getValue(p.id).copy(parentId = null)
                repairs += "${p.name}'s parent was missing from the file."
            }
        }
        for (p in people) {
            val me = byId.getValue(p.id)
            val spouse = byId[me.spouseId ?: continue]
            when {
                spouse == null || spouse.id == p.id || spouse.gender == me.gender ||
                    (spouse.spouseId != null && spouse.spouseId != p.id) -> {
                    byId[p.id] = me.copy(spouseId = null)
                    repairs += "${p.name}'s marriage did not match and was removed."
                }
                spouse.spouseId == null -> {
                    byId[spouse.id] = spouse.copy(spouseId = p.id)
                    repairs += "${spouse.name} was linked back to ${p.name}."
                }
            }
        }
        return Family(people.map { byId.getValue(it.id) })
    }

    private fun hasLoop(family: Family): Boolean {
        val state = HashMap<String, Int>() // 1 = on the current line of ancestors, 2 = done
        for (start in family.people) {
            val stack = ArrayDeque(listOf(start to false))
            while (stack.isNotEmpty()) {
                val (p, leaving) = stack.removeLast()
                if (leaving) {
                    state[p.id] = 2
                    continue
                }
                when (state[p.id]) {
                    2 -> continue
                    1 -> return true
                }
                state[p.id] = 1
                stack.addLast(p to true)
                for (parent in family.parents(p)) {
                    if (state[parent.id] == 1) return true
                    if (state[parent.id] != 2) stack.addLast(parent to false)
                }
            }
        }
        return false
    }

    private fun depth(text: String): Int {
        var depth = 0
        var deepest = 0
        var quoted = false
        var i = 0
        while (i < text.length) {
            when (text[i]) {
                '\\' -> if (quoted) i++
                '"' -> quoted = !quoted
                '[', '{' -> if (!quoted) deepest = maxOf(deepest, ++depth)
                ']', '}' -> if (!quoted) depth--
            }
            i++
        }
        return deepest
    }

    private const val NOT_A_TREE = "This is not a family tree file."
}
