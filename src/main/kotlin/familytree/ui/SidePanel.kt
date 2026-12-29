package familytree.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import familytree.core.Family
import familytree.core.Gender
import familytree.core.Language
import familytree.core.Person

@Composable
fun SidePanel(state: AppState) {
    val person = state.selected
    if (!state.comparing && person == null) return
    Column(
        Modifier.width(348.dp).fillMaxHeight().background(Ink.Paper).verticalScroll(rememberScrollState()).padding(24.dp),
        Arrangement.spacedBy(20.dp),
    ) {
        if (state.comparing) Compare(state) else if (person != null) About(state, person)
    }
}

@Composable
private fun About(state: AppState, p: Person) {
    val f = state.family
    Column {
        SelectionContainer {
            Column {
                Text(p.name, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineMedium)
                Text(
                    listOf(if (p.gender == Gender.MALE) "Male" else "Female", p.place, p.phone).filter { it.isNotEmpty() }.joinToString("\n"),
                    color = Ink.Muted, style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Press({ state.compare(p) }, tone = Tone.Main) { Text("Find a relation") }
        Press({ state.ask = Ask.Edit(p) }) { Text("Edit") }
        Press({ state.ask = Ask.Delete(p) }) { Text("Delete") }
    }
    Group("Parents", f.parents(p), state)
    Group(if (p.gender == Gender.MALE) "Wife" else "Husband", listOfNotNull(f.spouse(p)), state)
    Group("Children", f.children(p), state)
    Group("Brothers and sisters", f.siblings(p), state)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Heading("Add to the family")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            for (relative in f.canAdd(p)) Press({ state.ask = Ask.New(p, relative) }) { Text(relative.label) }
        }
    }
}

@Composable
private fun Heading(text: String) = Text(text, Modifier.semantics { heading() }, Ink.Muted, style = MaterialTheme.typography.labelLarge)

@Composable
private fun Group(title: String, people: List<Person>, state: AppState) {
    if (people.isEmpty()) return
    Column {
        Heading(title)
        for (person in people) PersonRow(person) { state.show(person.id) }
    }
}

@Composable
private fun PersonRow(person: Person, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).clickable(role = Role.Button, onClick = onClick).heightIn(min = 40.dp).padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(person.name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        Text(person.place, color = Ink.Muted, style = MaterialTheme.typography.bodySmall, maxLines = 1)
    }
}

@Composable
private fun Compare(state: AppState) {
    val f = state.family
    Text("How are they related?", Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineMedium)
    Text("Click two people in the tree, or type their names.", color = Ink.Muted)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Picker("Who is", f, state.firstId) { state.firstId = it }
        Picker("to", f, state.secondId) { state.secondId = it }
        Press({ state.firstId = state.secondId.also { state.secondId = state.firstId } }, enabled = state.firstId != null && state.secondId != null) {
            Text("Swap them")
        }
    }
    Row(Modifier.clip(RoundedCornerShape(6.dp)).background(Ink.PaperShade)) {
        for (language in Language.entries) {
            Press({ state.language = language }, Modifier.weight(1f), if (state.language == language) Tone.Main else Tone.Plain) {
                Text(language.label, maxLines = 1)
            }
        }
    }
    state.relation()?.let { relation ->
        SelectionContainer {
            Column(
                Modifier.fillMaxWidth().background(Ink.Turmeric, RoundedCornerShape(6.dp)).padding(18.dp),
                Arrangement.spacedBy(6.dp),
            ) {
                Text(relation.term, style = MaterialTheme.typography.displaySmall)
                if (relation.sentence.isNotEmpty()) Text(relation.sentence, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
    Press({ state.comparing = false }) { Text("Done") }
}

@Composable
private fun Picker(label: String, family: Family, chosen: String?, onChoose: (String?) -> Unit) {
    var typed by remember(chosen) { mutableStateOf<String?>(null) }
    OutlinedTextField(
        typed ?: family[chosen]?.name.orEmpty(),
        { typed = it },
        Modifier.fillMaxWidth(), label = { Text(label) }, singleLine = true, shape = RoundedCornerShape(6.dp),
    )
    val matches = typed?.let { find(family, it).take(6) } ?: return
    if (matches.isEmpty()) Text("No one by that name.", color = Ink.Muted)
    Column { for (person in matches) PersonRow(person) { typed = null; onChoose(person.id) } }
}

fun find(family: Family, text: String): List<Person> {
    val words = text.trim().lowercase().split(' ').filter { it.isNotEmpty() }
    if (words.isEmpty()) return emptyList()
    return family.people.filter { p -> words.all { it in "${p.name} ${p.place}".lowercase() } }.sortedBy { it.name }
}
