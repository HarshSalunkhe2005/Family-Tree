package familytree.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import familytree.core.Family
import familytree.core.Gender
import familytree.core.Person

private class Column(val title: String, val weight: Float, val value: (Family, Person) -> String)

private val columns = listOf(
    Column("Name", 2f) { _, p -> p.name },
    Column("Gender", 0.8f) { _, p -> if (p.gender == Gender.MALE) "Male" else "Female" },
    Column("Place", 1.3f) { _, p -> p.place },
    Column("Phone", 1.3f) { _, p -> p.phone },
    Column("Married to", 1.6f) { f, p -> f.spouse(p)?.name.orEmpty() },
    Column("Parents", 2.2f) { f, p -> f.parents(p).joinToString(" and ") { it.name } },
)

@Composable
fun PeopleTable(state: AppState, modifier: Modifier = Modifier) {
    val f = state.family
    var filter by remember { mutableStateOf("") }
    var sortBy by remember { mutableStateOf(0) }
    var descending by remember { mutableStateOf(false) }
    val rows = remember(f, filter, sortBy, descending) {
        val words = filter.lowercase().split(' ').filter { it.isNotEmpty() }
        val found = f.people.map { p -> p to columns.map { it.value(f, p) } }
            .filter { (_, cells) -> cells.joinToString(" ").lowercase().let { text -> words.all { it in text } } }
        // Blank cells go last, whichever way the column is sorted.
        val order = compareBy<Pair<Person, List<String>>, String>(String.CASE_INSENSITIVE_ORDER) { it.second[sortBy] }
        found.sortedWith(compareBy<Pair<Person, List<String>>> { it.second[sortBy].isEmpty() }.then(if (descending) order.reversed() else order))
    }
    Column(modifier.background(Ink.Paper).padding(start = 28.dp, end = 28.dp, top = 20.dp)) {
        OutlinedTextField(
            filter, { filter = it }, Modifier.fillMaxWidth(0.5f), label = { Text("Filter by name, place, phone or family") },
            singleLine = true, shape = RoundedCornerShape(6.dp),
        )
        Text(
            if (rows.size == f.size) people(f.size) else "${rows.size} of ${people(f.size)}",
            Modifier.padding(vertical = 10.dp), Ink.Muted,
        )
        Row(Modifier.fillMaxWidth().height(44.dp)) {
            columns.forEachIndexed { i, column ->
                val active = i == sortBy
                Box(
                    Modifier.weight(column.weight).fillMaxHeight().clickable(role = Role.Button) {
                        descending = active && !descending
                        sortBy = i
                    }.semantics { if (active) stateDescription = if (descending) "Sorted Z to A" else "Sorted A to Z" },
                    Alignment.CenterStart,
                ) {
                    Text(
                        column.title + if (!active) "" else if (descending) "  ↓" else "  ↑",
                        color = if (active) Ink.Cloth else Ink.Muted, style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
        HorizontalDivider(color = Ink.Text)
        Box(Modifier.fillMaxSize()) {
            val list = rememberLazyListState()
            LazyColumn(state = list) {
                items(rows, { it.first.id }) { (person, cells) ->
                    Row(
                        Modifier.fillMaxWidth().background(if (person.id == state.selectedId) Ink.Turmeric else Ink.Paper)
                            .clickable { state.select(person.id) }.height(44.dp),
                        Arrangement.Start, Alignment.CenterVertically,
                    ) {
                        cells.forEachIndexed { i, cell ->
                            Text(
                                cell, Modifier.weight(columns[i].weight).padding(end = 12.dp), maxLines = 1, overflow = TextOverflow.Ellipsis,
                                style = if (i == 0) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                    HorizontalDivider(color = Ink.Line)
                }
            }
            VerticalScrollbar(rememberScrollbarAdapter(list), Modifier.align(Alignment.CenterEnd).fillMaxHeight())
        }
        if (rows.isEmpty()) Text("No one matches that filter.")
    }
}
