package familytree.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
import familytree.core.Family
import familytree.core.Gender
import familytree.core.Person
import familytree.core.TreeLayout
import familytree.core.TreeLayout.Companion.CARD_H
import familytree.core.TreeLayout.Companion.CARD_W
import kotlin.math.pow
import kotlinx.coroutines.launch

private const val KNOT = 32f

/** Pan and zoom. The offset is in pixels, the scale is relative to 100%. */
private class Camera {
    var scale by mutableStateOf(1f)
    var offset by mutableStateOf(Offset.Zero)

    fun zoomAt(point: Offset, factor: Float) {
        val next = (scale * factor).coerceIn(MIN, MAX)
        offset = point - (point - offset) * (next / scale)
        scale = next
    }

    suspend fun moveTo(scale: Float, offset: Offset, animated: Boolean) {
        if (!animated) {
            this.scale = scale
            this.offset = offset
            return
        }
        val fromScale = this.scale
        val fromOffset = this.offset
        Animatable(0f).animateTo(1f, tween(320, easing = FastOutSlowInEasing)) {
            this@Camera.scale = fromScale + (scale - fromScale) * value
            this@Camera.offset = fromOffset + (offset - fromOffset) * value
        }
    }

    companion object {
        const val MIN = 0.08f
        const val MAX = 2.5f
    }
}

@Composable
fun TreeView(state: AppState, modifier: Modifier = Modifier) {
    val density = LocalDensity.current.density
    val camera = remember { Camera() }
    val scope = rememberCoroutineScope()
    var size by remember { mutableStateOf(IntSize.Zero) }
    val layout = remember(state.family, state.collapsed) { TreeLayout.of(state.family, state.collapsed) }
    val path = state.relation()?.path.orEmpty()
    var shownBefore by remember { mutableStateOf(false) }
    // Until someone moves the tree themselves, it stays fitted as the window changes.
    var fitted by remember { mutableStateOf(false) }

    // Big trees open large enough to read. The Fit button shows all of it.
    var smallest by remember { mutableStateOf(0.45f) }

    suspend fun fit(animated: Boolean) {
        val scale = minOf(size.width / (layout.width * density), size.height / (layout.height * density), 1f).coerceAtLeast(smallest)
        val spare = Offset(size.width - layout.width * density * scale, size.height - layout.height * density * scale)
        fitted = true
        camera.moveTo(scale, spare / 2f, animated)
    }

    LaunchedEffect(state.focus, size != IntSize.Zero) {
        if (size == IntSize.Zero || state.family.size == 0) return@LaunchedEffect
        val spot = layout.cards[state.focus.first]
        if (spot == null) {
            fit(shownBefore)
        } else {
            fitted = false
            val scale = maxOf(camera.scale, 0.8f)
            val middle = Offset(spot.x + CARD_W / 2, spot.y + CARD_H / 2) * density * scale
            camera.moveTo(scale, Offset(size.width / 2f, size.height / 2f) - middle, shownBefore)
        }
        shownBefore = true
    }
    // Opening the side panel narrows the tree. Keep the chosen card in sight.
    LaunchedEffect(size, state.selectedId) {
        if (fitted && state.selectedId == null && size != IntSize.Zero) fit(false)
        val spot = layout.cards[state.selectedId] ?: return@LaunchedEffect
        if (!shownBefore) return@LaunchedEffect
        val over = camera.offset.x + (spot.x + CARD_W + 24) * density * camera.scale - size.width
        if (over > 0) camera.moveTo(camera.scale, camera.offset - Offset(over, 0f), true)
    }

    Box(
        modifier.clipToBounds().background(Ink.Cloth).onSizeChanged { size = it }
            .pointerInput(Unit) { detectTapGestures { if (!state.comparing) state.select(null) } }
            .pointerInput(Unit) { detectDragGestures { change, drag -> change.consume(); fitted = false; camera.offset += drag } }
            .onPointerEvent(PointerEventType.Scroll) {
                val change = it.changes.first()
                fitted = false
                camera.zoomAt(change.position, 1.12f.pow(-change.scrollDelta.y))
            },
    ) {
        // Only what is on screen is composed, so thousands of people stay smooth.
        val visible by remember(layout) {
            derivedStateOf {
                val unit = density * camera.scale
                val view = androidx.compose.ui.geometry.Rect(-camera.offset / unit, size.toSize() / unit).inflate(CARD_W)
                Visible(
                    layout.cards.filterValues { it.x + CARD_W > view.left && it.x < view.right && it.y + CARD_H > view.top && it.y < view.bottom }.keys,
                    layout.knots.filter { it.x > view.left && it.x < view.right && it.y > view.top && it.y < view.bottom },
                )
            }
        }
        val far by remember { derivedStateOf { camera.scale < 0.6f } }
        TreeSheet(
            state.family, layout, visible.cards, visible.knots, path,
            selected = if (state.comparing) listOfNotNull(state.firstId, state.secondId).toSet() else setOfNotNull(state.selectedId),
            onPerson = { state.select(it) },
            onFold = state::toggleFold,
            far = far,
            modifier = Modifier.graphicsLayer {
                transformOrigin = TransformOrigin(0f, 0f)
                scaleX = camera.scale
                scaleY = camera.scale
                translationX = camera.offset.x
                translationY = camera.offset.y
            },
        )
        val centre = Offset(size.width / 2f, size.height / 2f)
        Row(Modifier.align(Alignment.BottomStart).padding(20.dp), Arrangement.spacedBy(6.dp)) {
            Press({ fitted = false; camera.zoomAt(centre, 1 / 1.25f) }, tone = Tone.OnCloth) { Text("Zoom out") }
            Press({ fitted = false; camera.zoomAt(centre, 1.25f) }, tone = Tone.OnCloth) { Text("Zoom in") }
            Press({ smallest = Camera.MIN; scope.launch { fit(true) } }, tone = Tone.OnCloth) { Text("Fit") }
            if (layout.knots.any { it.children > 0 }) {
                val anyFolded = state.collapsed.isNotEmpty()
                Press({ if (anyFolded) state.collapsed = emptySet() else state.foldAll() }, tone = Tone.OnCloth) {
                    Text(if (anyFolded) "Unfold all" else "Fold all")
                }
            }
        }
    }
}

private data class Visible(val cards: Set<String>, val knots: List<TreeLayout.Knot>)

/** The tree itself, without pan and zoom. Also used to save a picture. */
@Composable
fun TreeSheet(
    family: Family,
    layout: TreeLayout,
    cards: Set<String>,
    knots: List<TreeLayout.Knot>,
    path: List<String>,
    selected: Set<String>,
    onPerson: (String) -> Unit,
    onFold: (String) -> Unit,
    modifier: Modifier = Modifier,
    far: Boolean = false,
) {
    val pairs = remember(path) { path.zipWithNext().flatMap { (a, b) -> listOf(a to b, b to a) }.toSet() }
    // A route through two siblings runs over both of their threads.
    fun lit(child: String): Boolean {
        val p = family[child] ?: return false
        return child in path && (family.parents(p).any { (it.id to child) in pairs } || family.siblings(p).any { (it.id to child) in pairs })
    }
    val spots = cards.mapNotNull { id -> family[id]?.let { p -> layout.cards[id]?.let { p to it } } }
    Layout(
        content = {
            for ((person, _) in spots) key(person.id) {
                Slip(person, person.id in selected, person.id in path, far) { onPerson(person.id) }
            }
            for (knot in knots) key(knot.unit) { KnotMark(knot) { onFold(knot.unit) } }
        },
        modifier = modifier.drawBehind {
            layout.threads.filter { !lit(it.childId) }.forEach { thread(it, false) }
            layout.knots.filter { it.married }.forEach { marriage(it) }
            layout.threads.filter { lit(it.childId) }.forEach { thread(it, true) }
        },
    ) { items, _ ->
        val slips = items.take(spots.size).map { it.measure(Constraints.fixed(CARD_W.dp.roundToPx(), CARD_H.dp.roundToPx())) }
        val marks = items.drop(spots.size).map { it.measure(Constraints.fixed(KNOT.dp.roundToPx(), KNOT.dp.roundToPx())) }
        // The sheet reports no size of its own: a wide family is wider than Compose allows.
        layout(0, 0) {
            slips.forEachIndexed { i, slip -> slip.place(spots[i].second.x.dp.roundToPx(), spots[i].second.y.dp.roundToPx()) }
            marks.forEachIndexed { i, mark ->
                mark.place((knots[i].x - KNOT / 2).dp.roundToPx(), (knots[i].y - KNOT / 2).dp.roundToPx())
            }
        }
    }
}

private fun DrawScope.thread(t: TreeLayout.Thread, lit: Boolean) {
    val bend = t.bend
    val round = minOf(10f, kotlin.math.abs(t.toX - t.fromX) / 2)
    val side = if (t.toX > t.fromX) 1 else -1
    val line = Path().apply {
        moveTo(t.fromX.dp.toPx(), t.fromY.dp.toPx())
        lineTo(t.fromX.dp.toPx(), (bend - round).dp.toPx())
        quadraticTo(t.fromX.dp.toPx(), bend.dp.toPx(), (t.fromX + side * round).dp.toPx(), bend.dp.toPx())
        lineTo((t.toX - side * round).dp.toPx(), bend.dp.toPx())
        quadraticTo(t.toX.dp.toPx(), bend.dp.toPx(), t.toX.dp.toPx(), (bend + round).dp.toPx())
        lineTo(t.toX.dp.toPx(), t.toY.dp.toPx())
    }
    drawPath(line, if (lit) Ink.Turmeric else Ink.Thread, style = Stroke((if (lit) 5 else 2).dp.toPx(), cap = StrokeCap.Round))
}

private fun DrawScope.marriage(k: TreeLayout.Knot) {
    val half = TreeLayout.COUPLE_GAP / 2
    drawLine(Ink.Thread, Offset((k.x - half).dp.toPx(), k.y.dp.toPx()), Offset((k.x + half).dp.toPx(), k.y.dp.toPx()), 2.dp.toPx())
}

/** A slip of paper with a name on it. From [far] away the name fills the slip. */
@Composable
private fun Slip(person: Person, selected: Boolean, onPath: Boolean, far: Boolean, onClick: () -> Unit) {
    val back by animateColorAsState(if (selected) Ink.Turmeric else Ink.Paper)
    val shape = RoundedCornerShape(4.dp)
    Column(
        Modifier.clip(shape).background(back)
            .then(if (onPath) Modifier.border(4.dp, Ink.Turmeric, shape) else Modifier)
            .clickable(onClickLabel = "Select", onClick = onClick)
            .semantics(mergeDescendants = true) { this.selected = selected }
            .padding(horizontal = if (far) 8.dp else 14.dp),
        Arrangement.Center,
    ) {
        if (far) {
            Text(
                person.name, color = Ink.Text, maxLines = 2, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 23.sp, lineHeight = 27.sp),
            )
            return@Column
        }
        Text(person.name, style = MaterialTheme.typography.titleMedium, color = Ink.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            person.place.ifEmpty { if (person.gender == Gender.MALE) "Male" else "Female" },
            style = MaterialTheme.typography.bodySmall, color = if (selected) Ink.Text else Ink.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

/** A marriage knot. With children it is also the button that folds them away. */
@Composable
private fun KnotMark(knot: TreeLayout.Knot, onFold: () -> Unit) {
    val folded = knot.hidden > 0
    Box(Modifier.size(KNOT.dp), Alignment.Center) {
        if (knot.children == 0) {
            Box(Modifier.size(12.dp).background(Ink.Turmeric, CircleShape))
        } else {
            Box(
                Modifier.size(if (folded) 32.dp else 22.dp).clip(CircleShape)
                    .background(if (folded || knot.married) Ink.Turmeric else Ink.Thread)
                    .clickable(onClick = onFold)
                    .semantics { contentDescription = if (folded) "Unfold ${people(knot.hidden)}" else "Fold children" },
                Alignment.Center,
            ) {
                Text(if (folded) "+${knot.hidden}" else "–", style = MaterialTheme.typography.labelSmall, color = Ink.Text, maxLines = 1)
            }
        }
    }
}
