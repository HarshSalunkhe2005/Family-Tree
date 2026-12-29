package familytree.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.maxLengthTrim
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import kotlinx.coroutines.delay

/** What the window provides: anything that talks to Windows. */
class FileActions(val import: () -> Unit, val export: () -> Unit, val picture: () -> Unit, val openFolder: () -> Unit)

@Composable
fun App(state: AppState, files: FileActions) = FamilyTheme {
    val search = remember { FocusRequester() }
    Column(
        Modifier.fillMaxSize().background(Ink.Cloth).onPreviewKeyEvent {
            if (it.type != KeyEventType.KeyDown || !it.isCtrlPressed) return@onPreviewKeyEvent false
            when (it.key) {
                Key.Z -> if (it.isShiftPressed) state.redo() else state.undo()
                Key.Y -> state.redo()
                Key.N -> state.ask = Ask.New(null, null)
                Key.F -> search.requestFocus()
                else -> return@onPreviewKeyEvent false
            }
            true
        },
    ) {
        TopBar(state, files, search)
        Box(Modifier.weight(1f).fillMaxWidth()) {
            Row(Modifier.fillMaxSize()) {
                when {
                    state.family.size == 0 -> Welcome(state, files, Modifier.weight(1f))
                    state.screen == Screen.TREE -> TreeView(state, Modifier.weight(1f).fillMaxSize())
                    else -> PeopleTable(state, Modifier.weight(1f).fillMaxSize())
                }
                SidePanel(state)
            }
            Message(state, Modifier.align(Alignment.BottomCenter))
        }
    }
    Dialogs(state)
}

@Composable
private fun TopBar(state: AppState, files: FileActions, search: FocusRequester) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
        Arrangement.spacedBy(8.dp), Alignment.CenterVertically,
    ) {
        val surname = state.family.surname()
        Text(
            if (surname == null) "Family Tree" else "The ${surname}s",
            Modifier.semantics { heading() }.weight(1f), Ink.Paper,
            style = MaterialTheme.typography.displaySmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        if (state.family.size > 0) {
            for ((screen, label) in listOf(Screen.TREE to "Tree", Screen.PEOPLE to "People")) {
                Press({ state.screen = screen }, tone = if (state.screen == screen) Tone.Bright else Tone.OnCloth) { Text(label) }
            }
            Search(state, search)
        }
        Press(state::undo, tone = Tone.OnCloth, enabled = state.canUndo) { Text("Undo") }
        Press(state::redo, tone = Tone.OnCloth, enabled = state.canRedo) { Text("Redo") }
        var open by remember { mutableStateOf(false) }
        Box {
            Press({ open = true }, tone = Tone.OnCloth) { Text("File") }
            DropdownMenu(open, { open = false }) {
                val full = state.family.size > 0
                @Composable fun item(label: String, enabled: Boolean = true, action: () -> Unit) =
                    DropdownMenuItem({ Text(label) }, { open = false; action() }, enabled = enabled)
                item("Import a tree…", action = files.import)
                item("Export a copy…", full, files.export)
                item("Save as a picture…", full, files.picture)
                item("Open the data folder", action = files.openFolder)
                item("Delete the whole tree…", full) { state.ask = Ask.Clear }
            }
        }
        if (state.family.size > 1) Press({ state.compare(state.selected) }, tone = Tone.OnCloth) { Text("Find a relation") }
        if (state.family.size > 0) Press({ state.ask = Ask.New(null, null) }, tone = Tone.Bright) { Text("Add a person") }
    }
}

@Composable
private fun Search(state: AppState, focus: FocusRequester) {
    val field = rememberTextFieldState()
    val text = field.text.toString()
    val keyboard = LocalFocusManager.current
    val matches = remember(text, state.family) { find(state.family, text).take(8) }
    fun go(id: String) {
        field.clearText()
        keyboard.clearFocus()
        state.show(id)
    }
    Box {
        BasicTextField(
            field,
            Modifier.width(180.dp).focusRequester(focus).semantics { contentDescription = "Search for a person" }.onPreviewKeyEvent {
                if (it.type != KeyEventType.KeyDown) false
                else when (it.key) {
                    Key.Enter -> { matches.firstOrNull()?.let { p -> go(p.id) }; true }
                    Key.Escape -> { field.clearText(); keyboard.clearFocus(); true }
                    else -> false
                }
            },
            inputTransformation = InputTransformation.maxLengthTrim(80), lineLimits = TextFieldLineLimits.SingleLine, textStyle = MaterialTheme.typography.bodyLarge.copy(color = Ink.Text), cursorBrush = SolidColor(Ink.Cloth),
            decorator = { inner ->
                Box(Modifier.heightIn(min = 40.dp).background(Ink.Paper, RoundedCornerShape(6.dp)).padding(horizontal = 12.dp), Alignment.CenterStart) {
                    if (text.isEmpty()) Text("Search", color = Ink.Muted)
                    inner()
                }
            },
        )
        if (text.isNotBlank()) {
            val below = remember {
                object : PopupPositionProvider {
                    override fun calculatePosition(
                        anchorBounds: androidx.compose.ui.unit.IntRect, windowSize: androidx.compose.ui.unit.IntSize,
                        layoutDirection: androidx.compose.ui.unit.LayoutDirection, popupContentSize: androidx.compose.ui.unit.IntSize,
                    ) = androidx.compose.ui.unit.IntOffset(anchorBounds.left, anchorBounds.bottom + 6)
                }
            }
            Popup(below) {
                Column(Modifier.width(320.dp).background(Ink.Paper, RoundedCornerShape(6.dp)).padding(6.dp)) {
                    if (matches.isEmpty()) Text("No one by that name.", Modifier.padding(10.dp), Ink.Muted)
                    for (person in matches) Row(
                        Modifier.fillMaxWidth().clickable { go(person.id) }.padding(10.dp), Arrangement.spacedBy(10.dp),
                    ) {
                        Text(person.name, Modifier.weight(1f), Ink.Text, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(person.place, color = Ink.Muted, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun Welcome(state: AppState, files: FileActions, modifier: Modifier) {
    Column(modifier.fillMaxSize().padding(48.dp), Arrangement.Center) {
        Text("Start with one name.", color = Ink.Paper, style = MaterialTheme.typography.displaySmall.copy(fontSize = MaterialTheme.typography.displaySmall.fontSize * 2, lineHeight = MaterialTheme.typography.displaySmall.lineHeight * 2))
        Text(
            "Add yourself, then your parents, and keep going. Everything stays on this computer.",
            Modifier.padding(top = 8.dp, bottom = 28.dp).widthIn(max = 520.dp), Ink.Thread, style = MaterialTheme.typography.bodyLarge,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Press({ state.ask = Ask.New(null, null) }, tone = Tone.Bright) { Text("Add the first person") }
            Press(files.import, tone = Tone.OnCloth) { Text("Import a tree") }
        }
    }
}

@Composable
private fun Message(state: AppState, modifier: Modifier) {
    val message = state.message
    LaunchedEffect(message) {
        if (message == null) return@LaunchedEffect
        delay(4000L + message.length * 60L)
        state.message = null
    }
    AnimatedVisibility(message != null, modifier.padding(24.dp), fadeIn(), fadeOut()) {
        var last by remember { mutableStateOf("") }
        if (message != null) last = message
        Row(
            Modifier.widthIn(max = 640.dp).background(Ink.Text, RoundedCornerShape(6.dp)).padding(start = 18.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
            Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
        ) {
            Text(last, Modifier.weight(1f, fill = false).padding(vertical = 8.dp), Ink.Paper)
            Press({ state.message = null }, tone = Tone.Plain) { Text("Close") }
        }
    }
}
