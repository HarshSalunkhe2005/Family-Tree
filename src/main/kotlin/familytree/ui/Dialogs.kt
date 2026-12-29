package familytree.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import familytree.core.Details
import familytree.core.Family
import familytree.core.Gender

@Composable
fun Dialogs(state: AppState) {
    when (val ask = state.ask) {
        null -> Unit
        is Ask.New -> PersonForm(
            title = if (ask.relative == null) "Add a person" else "Add ${ask.relativeTo?.name}'s ${ask.relative.label.lowercase()}",
            start = Details("", ask.relative?.gender ?: Gender.MALE, ask.relativeTo?.place.orEmpty()),
            genderFixed = ask.relative != null, action = "Add", state = state,
        )
        is Ask.Edit -> PersonForm(
            title = "Edit ${ask.person.name}",
            start = ask.person.run { Details(name, gender, place, phone) },
            genderFixed = ask.person.spouseId != null, action = "Save", state = state,
        )
        is Ask.Delete -> Confirm(
            "Delete ${ask.person.name}?",
            if (state.family.children(ask.person).isEmpty()) "They will be removed from the tree."
            else if (ask.person.spouseId != null) "Their children stay, linked to the other parent."
            else "Their children stay, but lose the link to their parent.",
            "Delete", state,
        )
        is Ask.Clear -> Confirm(
            "Delete the whole tree?", "All ${people(state.family.size)} will be removed. A backup is saved first.", "Delete everyone", state,
        )
        is Ask.Replace -> Confirm(
            "Open ${ask.fileName}?",
            buildString {
                append("It has ${people(ask.family.size)}.")
                if (state.family.size > 0) append(" It will replace the ${people(state.family.size)} in your tree. A backup is saved first.")
                if (ask.repairs.isNotEmpty()) {
                    append("\n\nThe file had problems, which were repaired:\n")
                    append(ask.repairs.take(6).joinToString("\n"))
                    if (ask.repairs.size > 6) append("\nand ${ask.repairs.size - 6} more.")
                }
            },
            "Open it", state,
        )
    }
}

@Composable
private fun Sheet(title: String, state: AppState, content: @Composable () -> Unit) {
    Dialog(onDismissRequest = { state.ask = null }) {
        Column(
            Modifier.width(440.dp).background(Ink.Paper, RoundedCornerShape(10.dp)).padding(28.dp),
            Arrangement.spacedBy(16.dp),
        ) {
            Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge)
            content()
        }
    }
}

@Composable
private fun Confirm(title: String, text: String, action: String, state: AppState) = Sheet(title, state) {
    val cancel = remember { FocusRequester() }
    LaunchedEffect(Unit) { cancel.requestFocus() } // Enter must not destroy anything.
    Text(text, style = MaterialTheme.typography.bodyLarge)
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp, Alignment.End)) {
        Press({ state.ask = null }, Modifier.focusRequester(cancel)) { Text("Cancel") }
        Press(state::confirm, tone = Tone.Main) { Text(action) }
    }
}

@Composable
private fun PersonForm(title: String, start: Details, genderFixed: Boolean, action: String, state: AppState) = Sheet(title, state) {
    var form by remember { mutableStateOf(start) }
    var tried by remember { mutableStateOf(false) }
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { first.requestFocus() }
    val missing = tried && form.name.isBlank()
    fun save() {
        tried = true
        if (form.name.isNotBlank()) state.submit(form)
    }
    Column(
        Modifier.onPreviewKeyEvent {
            if (it.key == Key.Enter && it.type == KeyEventType.KeyDown) { save(); true } else false
        },
        Arrangement.spacedBy(12.dp),
    ) {
        Field("Name", form.name, Family.MAX_NAME, Modifier.focusRequester(first), if (missing) "Enter a name." else null) { form = form.copy(name = it) }
        Field("Place (optional)", form.place, Family.MAX_FIELD) { form = form.copy(place = it) }
        Field("Phone (optional)", form.phone, Family.MAX_FIELD) { form = form.copy(phone = it) }
    }
    if (!genderFixed) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((gender, label) in listOf(Gender.MALE to "Male", Gender.FEMALE to "Female")) {
                Press({ form = form.copy(gender = gender) }, tone = if (form.gender == gender) Tone.Main else Tone.Plain) { Text(label) }
            }
        }
    }
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp, Alignment.End)) {
        Press({ state.ask = null }) { Text("Cancel") }
        Press(::save, tone = Tone.Main) { Text(action) }
    }
}

@Composable
private fun Field(label: String, value: String, max: Int, modifier: Modifier = Modifier, error: String? = null, onChange: (String) -> Unit) =
    OutlinedTextField(
        value, { onChange(it.take(max)) }, modifier.fillMaxWidth(), label = { Text(label) }, singleLine = true,
        isError = error != null, supportingText = error?.let { { Text(it) } }, shape = RoundedCornerShape(6.dp),
    )
