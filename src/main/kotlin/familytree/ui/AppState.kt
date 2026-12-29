package familytree.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import familytree.core.Details
import familytree.core.Family
import familytree.core.FamilyError
import familytree.core.Kinship
import familytree.core.Language
import familytree.core.Person
import familytree.core.Relation
import familytree.core.Relative
import familytree.core.Storage
import familytree.core.TreeLayout
import java.io.IOException
import java.nio.file.Path

sealed interface Ask {
    data class New(val relativeTo: Person?, val relative: Relative?) : Ask
    data class Edit(val person: Person) : Ask
    data class Delete(val person: Person) : Ask
    data class Replace(val family: Family, val repairs: List<String>, val fileName: String) : Ask
    data object Clear : Ask
}

enum class Screen { TREE, PEOPLE }

/** Everything on screen. Each change is saved at once and can be undone. */
class AppState(private val storage: Storage) {
    var family by mutableStateOf(Family.EMPTY)
        private set
    var selectedId by mutableStateOf<String?>(null)
        private set
    var collapsed by mutableStateOf(emptySet<String>())
    var screen by mutableStateOf(Screen.TREE)
    var ask by mutableStateOf<Ask?>(null)
    var message by mutableStateOf<String?>(null)

    /** Set to bring someone into view; the counter lets the same person be asked for twice. */
    var focus by mutableStateOf<Pair<String?, Int>>(null to 0)
        private set

    var comparing by mutableStateOf(false)
    var firstId by mutableStateOf<String?>(null)
    var secondId by mutableStateOf<String?>(null)
    var language by mutableStateOf(Language.ENGLISH)

    private var past by mutableStateOf(emptyList<Family>())
    private var future by mutableStateOf(emptyList<Family>())
    val canUndo get() = past.isNotEmpty()
    val canRedo get() = future.isNotEmpty()

    val selected: Person? get() = family[selectedId]

    init {
        val (loaded, notes) = storage.load()
        family = loaded
        collapsed = TreeLayout.startCollapsed(loaded)
        if (notes.isNotEmpty()) message = notes.joinToString(" ")
    }

    fun relation(): Relation? {
        if (!comparing) return null
        return Kinship.between(family, family[firstId] ?: return null, family[secondId] ?: return null, language)
    }

    fun select(id: String?) {
        if (comparing && id != null) {
            if (firstId == null || secondId != null) {
                firstId = id
                secondId = null
            } else {
                secondId = id
            }
        } else {
            selectedId = id
        }
    }

    fun show(id: String) {
        screen = Screen.TREE
        if (!comparing) selectedId = id
        // Unfold whatever hides this person.
        while (collapsed.isNotEmpty() && id !in TreeLayout.of(family, collapsed).cards) {
            val hiding = collapsed.firstOrNull { id !in TreeLayout.of(family, setOf(it)).cards }
            collapsed = if (hiding == null) emptySet() else collapsed - hiding
        }
        focus = id to focus.second + 1
    }

    fun showAll() {
        focus = null to focus.second + 1
    }

    fun toggleFold(unit: String) {
        collapsed = if (unit in collapsed) collapsed - unit else collapsed + unit
    }

    fun foldAll() {
        collapsed = TreeLayout.foldAll(family)
        showAll()
    }

    fun compare(person: Person?) {
        firstId = person?.id
        secondId = null
        comparing = true
    }

    fun submit(details: Details) = attempt {
        when (val a = ask) {
            is Ask.New -> {
                val (next, person) = if (a.relativeTo != null && a.relative != null) {
                    family.addRelative(a.relativeTo.id, a.relative, details)
                } else {
                    family.addPerson(details)
                }
                change(next)
                comparing = false
                show(person.id)
            }
            is Ask.Edit -> change(family.update(a.person.id, details))
            else -> Unit
        }
    }

    fun confirm() = attempt {
        when (val a = ask) {
            is Ask.Delete -> {
                change(family.delete(a.person.id))
                message = "${a.person.name} was deleted. Ctrl+Z brings them back."
            }
            is Ask.Clear -> {
                storage.backup()
                change(Family.EMPTY)
                message = "The tree is empty. Ctrl+Z brings it back, and a backup was saved."
            }
            is Ask.Replace -> {
                storage.backup()
                change(a.family)
                collapsed = TreeLayout.startCollapsed(a.family)
                showAll()
                message = "Imported ${people(a.family.size)}."
            }
            else -> Unit
        }
    }

    fun import(path: Path) = attempt {
        val (next, repairs) = Storage.readFrom(path)
        if (family.size == 0 && repairs.isEmpty()) {
            change(next)
            collapsed = TreeLayout.startCollapsed(next)
            showAll()
            message = "Imported ${people(next.size)}."
        } else {
            ask = Ask.Replace(next, repairs, path.fileName.toString())
            return@attempt false
        }
        true
    }

    fun export(path: Path) = attempt {
        Storage.writeTo(path, family)
        message = "Saved a copy as ${path.fileName}."
        true
    }

    fun undo() {
        val previous = past.lastOrNull() ?: return
        past = past.dropLast(1)
        future = future + family
        put(previous)
    }

    fun redo() {
        val next = future.lastOrNull() ?: return
        future = future.dropLast(1)
        past = past + family
        put(next)
    }

    private fun change(next: Family) {
        past = (past + family).takeLast(100)
        future = emptyList()
        put(next)
    }

    private fun put(next: Family) {
        family = next
        if (next[selectedId] == null) selectedId = null
        if (next[firstId] == null) firstId = null
        if (next[secondId] == null) secondId = null
        try {
            storage.save(next)
        } catch (e: IOException) {
            message = "Could not save to ${storage.folder}: ${e.message}. Your changes are only on screen."
        }
    }

    /** Closes the dialog on success; explains and keeps it open on failure. */
    private fun attempt(work: () -> Any) {
        try {
            if (work() != false) ask = null
        } catch (e: FamilyError) {
            message = e.message
        } catch (e: IOException) {
            message = "The file could not be used: ${e.message}"
        }
    }
}

fun people(n: Int) = if (n == 1) "1 person" else "$n people"
