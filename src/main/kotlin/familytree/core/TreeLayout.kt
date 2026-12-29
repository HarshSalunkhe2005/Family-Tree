package familytree.core

import kotlin.math.abs

/** Where everyone goes. Units are dp at 100% zoom. */
class TreeLayout(
    val cards: Map<String, Spot>,
    val knots: List<Knot>,
    val threads: List<Thread>,
    val width: Float,
    val height: Float,
) {
    data class Spot(val x: Float, val y: Float)

    /** Where a couple or single parent joins their children. */
    data class Knot(val unit: String, val x: Float, val y: Float, val married: Boolean, val children: Int, val hidden: Int)

    /** From a parent knot down to one child's card, turning sideways at [bend]. */
    data class Thread(
        val unit: String, val childId: String,
        val fromX: Float, val fromY: Float, val bend: Float, val toX: Float, val toY: Float,
    )

    companion object {
        const val CARD_W = 184f
        const val CARD_H = 64f
        const val COUPLE_GAP = 32f
        const val GAP = 28f
        const val ROW = 168f
        const val MARGIN = 48f
        private const val LANE = 13f
        private const val LANES = 5

        /** The unit id: couples share one, taken from whoever comes first in the file. */
        fun unitOf(family: Family, p: Person): String {
            val spouse = family.spouse(p) ?: return p.id
            return minOf(p.id, spouse.id)
        }

        fun of(family: Family, collapsed: Set<String> = emptySet()): TreeLayout =
            if (family.size == 0) TreeLayout(emptyMap(), emptyList(), emptyList(), 0f, 0f) else Builder(family, collapsed).build()

        /** The fewest folds that leave only the oldest couples. */
        fun foldAll(family: Family): Set<String> = Builder(family, emptySet()).founders()

        /** Big trees open with later generations folded away. */
        fun startCollapsed(family: Family): Set<String> =
            if (family.size <= 60) emptySet() else Builder(family, emptySet()).unitsFromGeneration(2)
    }

    private class Unit(val id: String, val members: List<Person>) {
        val children = mutableListOf<Unit>()
        val parents = mutableListOf<Unit>()
        var generation = 0
        var x = 0f
        val width get() = if (members.size == 2) CARD_W * 2 + COUPLE_GAP else CARD_W
    }

    private class Builder(private val family: Family, private val collapsed: Set<String>) {
        private val units = LinkedHashMap<String, Unit>()
        private val unitByPerson = HashMap<String, Unit>()

        init {
            for (p in family.people) {
                if (p.id in unitByPerson) continue
                val spouse = family.spouse(p)
                val couple = listOfNotNull(p, spouse).sortedBy { it.gender }
                val unit = Unit(unitOf(family, p), couple)
                units[unit.id] = unit
                couple.forEach { unitByPerson[it.id] = unit }
            }
            for (p in family.people) {
                val parent = unitByPerson[p.parentId] ?: continue
                val child = unitByPerson.getValue(p.id)
                if (child !in parent.children) {
                    parent.children += child
                    child.parents += parent
                }
            }
            assignGenerations()
        }

        private fun assignGenerations() {
            val done = HashSet<Unit>()
            for (start in units.values) {
                if (start in done) continue
                // Walk outwards: children one row down, parents one row up.
                val group = mutableListOf(start)
                done += start
                var fits = true
                var i = 0
                while (i < group.size) {
                    val unit = group[i++]
                    for ((next, row) in unit.children.map { it to unit.generation + 1 } + unit.parents.map { it to unit.generation - 1 }) {
                        if (done.add(next)) {
                            next.generation = row
                            group += next
                        } else if (next.generation != row) {
                            fits = false
                        }
                    }
                }
                val top = group.minOf { it.generation }
                group.forEach { it.generation -= top }
                if (!fits) stretch(group)
            }
        }

        /** When cousins of different generations marry, some rows must be skipped. */
        private fun stretch(group: List<Unit>) {
            group.forEach { it.generation = 0 }
            for (round in group.indices) {
                var changed = false
                for (unit in group) for (child in unit.children) {
                    if (child.generation <= unit.generation) {
                        child.generation = unit.generation + 1
                        changed = true
                    }
                }
                if (!changed) break
            }
            for (unit in group) {
                if (unit.parents.isEmpty() && unit.children.isNotEmpty()) unit.generation = unit.children.minOf { it.generation } - 1
            }
        }

        fun founders(): Set<String> {
            val covered = HashSet<Unit>()
            val roots = units.values.filter { it.parents.isEmpty() && it.children.isNotEmpty() }
                .map { it to below(it) }.sortedByDescending { it.second.size }
            return buildSet {
                for ((root, below) in roots) {
                    if (covered.containsAll(root.children)) continue
                    add(root.id)
                    covered += below
                }
            }
        }

        fun unitsFromGeneration(from: Int) =
            units.values.filter { it.generation >= from && it.children.isNotEmpty() }.map { it.id }.toSet()

        private fun hiddenUnits(): Set<Unit> {
            val hidden = HashSet<Unit>()
            val queue = ArrayDeque(units.values.filter { it.id in collapsed }.flatMap { it.children })
            while (queue.isNotEmpty()) {
                val unit = queue.removeLast()
                if (hidden.add(unit)) queue += unit.children
            }
            // In-laws whose only link to the tree is folded away go with it.
            do {
                val more = units.values.filter { unit ->
                    unit !in hidden && unit.id !in collapsed && unit.children.isNotEmpty() && hidden.containsAll(unit.children) &&
                        unit.parents.all { it in hidden }
                }
            } while (hidden.addAll(more))
            return hidden
        }

        fun build(): TreeLayout {
            val hidden = hiddenUnits()
            val shown = units.values.filter { it !in hidden }
            place(shown)

            val left = shown.minOf { it.x - it.width / 2 }
            shown.forEach { it.x += MARGIN - left }
            val top = shown.minOf { it.generation }

            val cards = HashMap<String, Spot>()
            for (unit in shown) unit.members.forEachIndexed { i, p ->
                cards[p.id] = Spot(unit.x - unit.width / 2 + i * (CARD_W + COUPLE_GAP), MARGIN + (unit.generation - top) * ROW)
            }
            val knots = mutableListOf<Knot>()
            val threads = mutableListOf<Thread>()
            for (unit in shown) {
                val married = unit.members.size == 2
                if (!married && unit.children.isEmpty()) continue
                val y = MARGIN + (unit.generation - top) * ROW + if (married) CARD_H / 2 else CARD_H
                val people = unit.members.flatMap { family.children(it) }.distinctBy { it.id }
                val folded = unit.id in collapsed && unit.children.isNotEmpty()
                knots += Knot(unit.id, unit.x, y, married, people.size, if (folded) below(unit).sumOf { it.members.size } else 0)
                if (folded) continue
                for (child in people) {
                    val spot = cards[child.id] ?: continue
                    threads += Thread(unit.id, child.id, unit.x, y, 0f, spot.x + CARD_W / 2, spot.y)
                }
            }
            separate(threads)
            return TreeLayout(
                cards, knots, threads,
                shown.maxOf { it.x + it.width / 2 } + MARGIN,
                MARGIN * 2 + (shown.maxOf { it.generation } - top) * ROW + CARD_H,
            )
        }

        private fun below(unit: Unit): Set<Unit> {
            val seen = HashSet<Unit>()
            val queue = ArrayDeque(unit.children)
            while (queue.isNotEmpty()) queue.removeLast().let { if (seen.add(it)) queue += it.children }
            return seen
        }

        /** Families whose sideways threads would run over each other get their own height. */
        private fun separate(threads: MutableList<Thread>) {
            class Run(val row: Float, val unit: String, val from: Float, val to: Float)

            val runs = threads.groupBy { it.toY to it.unit }.map { (key, group) ->
                val xs = group.map { it.toX } + group.first().fromX
                Run(key.first, key.second, xs.min(), xs.max())
            }
            val lanes = HashMap<Pair<Float, String>, Int>()
            for ((_, row) in runs.groupBy { it.row }) {
                val ends = mutableListOf<Float>()
                for (run in row.sortedBy { it.from }) {
                    val lane = ends.indexOfFirst { it + GAP / 2 < run.from }.let { if (it < 0) ends.size.also { ends += 0f } else it }
                    ends[lane] = run.to
                    lanes[run.row to run.unit] = lane
                }
            }
            threads.replaceAll { it.copy(bend = it.toY - 24f - LANE * (lanes.getValue(it.toY to it.unit) % LANES)) }
        }

        /**
         * Each unit hangs from one parent unit, which makes a forest. The largest
         * tree is laid out first; the others slide in as near as they fit to the
         * person who joins them.
         */
        private fun place(shown: List<Unit>) {
            val visible = shown.toSet()
            val main = HashMap<Unit, Unit>()
            for (unit in shown) {
                // Follow the husband's line when both families are known.
                val parent = unit.members.firstNotNullOfOrNull { p -> unitByPerson[p.parentId]?.takeIf { it in visible } }
                if (parent != null) main[unit] = parent
            }
            val branches = shown.filter { it in main }.groupBy { main.getValue(it) }
            val trees = shown.filter { it !in main }.map { root ->
                val order = mutableListOf(root)
                var i = 0
                while (i < order.size) order += branches[order[i++]].orEmpty()
                tidy(order, branches)
                order
            }.sortedByDescending { it.size }.toMutableList()

            val taken = HashMap<Int, MutableList<ClosedFloatingPointRange<Float>>>()
            val placed = HashSet<Unit>()
            while (trees.isNotEmpty()) {
                // Next, whichever tree is linked to something already on the page.
                val index = trees.indexOfFirst { tree -> links(tree, placed).isNotEmpty() }.coerceAtLeast(0)
                val tree = trees.removeAt(index)
                val wanted = links(tree, placed).map { (mine, theirs) -> theirs.x - mine.x }
                val shift = when {
                    placed.isEmpty() -> 0f
                    wanted.isNotEmpty() -> nearestFit(tree, taken, wanted.average().toFloat())
                    else -> nearestFit(tree, taken, placed.maxOf { it.x + it.width / 2 } + GAP * 3 - tree.minOf { it.x - it.width / 2 })
                }
                for (unit in tree) {
                    unit.x += shift
                    taken.getOrPut(unit.generation) { mutableListOf() } += (unit.x - unit.width / 2)..(unit.x + unit.width / 2)
                }
                placed += tree
            }
        }

        private fun links(tree: List<Unit>, placed: Set<Unit>) = tree.flatMap { unit ->
            (unit.children + unit.parents).filter { it in placed }.map { unit to it }
        }

        private fun nearestFit(tree: List<Unit>, taken: Map<Int, List<ClosedFloatingPointRange<Float>>>, wanted: Float): Float {
            // Every shift that would touch a neighbour is a blocked interval.
            val blocked = tree.flatMap { unit ->
                val half = unit.width / 2 + GAP
                taken[unit.generation].orEmpty().map { (it.start - half - unit.x) to (it.endInclusive + half - unit.x) }
            }.sortedBy { it.first }
            var best = Float.NaN
            fun offer(x: Float) {
                if (best.isNaN() || abs(x - wanted) < abs(best - wanted)) best = x
            }
            var end = Float.NEGATIVE_INFINITY
            for ((from, to) in blocked) {
                if (from >= end) offer(wanted.coerceIn(end, from))
                end = maxOf(end, to)
            }
            offer(maxOf(wanted, end))
            return best
        }

        /** Children in a row, parent centred above, subtrees as close as they fit. */
        private fun tidy(order: List<Unit>, branches: Map<Unit, List<Unit>>) {
            class Edge(var left: Float, var right: Float)

            val outline = HashMap<Unit, MutableMap<Int, Edge>>()
            val shift = HashMap<Unit, Float>() // relative to the parent
            for (unit in order.asReversed()) {
                val mine = HashMap<Int, Edge>()
                val kids = branches[unit].orEmpty()
                val offsets = mutableListOf<Float>()
                for (kid in kids) {
                    val theirs = outline.remove(kid)!!
                    var x = if (offsets.isEmpty()) 0f else Float.NEGATIVE_INFINITY
                    for ((row, edge) in theirs) mine[row]?.let { x = maxOf(x, it.right + GAP - edge.left) }
                    if (x == Float.NEGATIVE_INFINITY) x = offsets.last() + CARD_W + GAP
                    offsets += x
                    for ((row, edge) in theirs) {
                        val row0 = mine.getOrPut(row) { Edge(edge.left + x, edge.right + x) }
                        row0.left = minOf(row0.left, edge.left + x)
                        row0.right = maxOf(row0.right, edge.right + x)
                    }
                }
                val centre = if (offsets.isEmpty()) 0f else (offsets.first() + offsets.last()) / 2
                kids.forEachIndexed { i, kid -> shift[kid] = offsets[i] - centre }
                mine.values.forEach { it.left -= centre; it.right -= centre }
                mine[unit.generation] = Edge(-unit.width / 2, unit.width / 2)
                outline[unit] = mine
            }
            for (unit in order) for (kid in branches[unit].orEmpty()) kid.x = unit.x + shift.getValue(kid)
        }
    }
}
