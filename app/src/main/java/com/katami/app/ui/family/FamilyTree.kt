package com.katami.app.ui.family

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.katami.app.R
import com.katami.app.data.local.entity.Person
import com.katami.app.data.local.entity.PersonLink
import kotlin.math.roundToInt

internal fun familyPositions(people: List<Person>, links: List<PersonLink>): Map<Long, Pair<Float, Int>> {
    val root = people.firstOrNull { it.isMe } ?: return emptyMap()
    val generations = mutableMapOf<Long, Int>()
    val available = people.map(Person::id).toSet()
    val adjacency = mutableMapOf<Long, MutableList<Pair<Long, Int>>>()
    for (link in links) {
        if (link.personId !in available || link.relatedPersonId !in available) continue
        val step = if (link.type == PersonLink.PARENT) 1 else 0
        adjacency.getOrPut(link.personId) { mutableListOf() }.add(link.relatedPersonId to step)
        adjacency.getOrPut(link.relatedPersonId) { mutableListOf() }.add(link.personId to -step)
    }
    for (start in listOf(root) + people) {
        if (start.id in generations) continue
        generations[start.id] = 0
        val pending = ArrayDeque(listOf(start.id))
        while (pending.isNotEmpty()) {
            val current = pending.removeFirst()
            for ((neighbor, step) in adjacency[current].orEmpty()) {
                if (neighbor in generations) continue
                generations[neighbor] = generations.getValue(current) + step
                pending.addLast(neighbor)
            }
        }
    }

    val parents = links.filter { it.type == PersonLink.PARENT }.groupBy({ it.relatedPersonId }, { it.personId })
    val spouses = links.filter { it.type == PersonLink.SPOUSE }
        .flatMap { listOf(it.personId to it.relatedPersonId, it.relatedPersonId to it.personId) }.toMap()
    val positions = mutableMapOf<Long, Pair<Float, Int>>()
    for ((generation, row) in people.groupBy { generations.getValue(it.id) }.toSortedMap()) {
        val peopleById = row.associateBy(Person::id)
        val sorted = row.sortedWith(compareBy<Person> {
            parents[it.id].orEmpty().mapNotNull { parent -> positions[parent]?.first }.average().let { x ->
                if (x.isNaN()) 0.0 else x
            }
        }.thenBy {
            when (it.gender) { MALE -> 0; FEMALE -> 2; else -> 1 }
        })
        val placed = mutableSetOf<Long>()
        val families = linkedMapOf<Float, MutableList<Person>>()
        for (person in sorted) {
            if (!placed.add(person.id)) continue
            val partner = spouses[person.id]?.let(peopleById::get)
            val pair = listOfNotNull(person, partner)
            if (partner != null) placed.add(partner.id)
            val parentPositions = pair.flatMap { parents[it.id].orEmpty() }.distinct()
                .mapNotNull { positions[it]?.first }
            val center = if (parentPositions.isEmpty()) 0f else parentPositions.average().toFloat()
            families.getOrPut(center) { mutableListOf() }.addAll(pair)
        }
        val columns = mutableMapOf<Long, Float>()
        var next = Float.NEGATIVE_INFINITY
        for ((center, group) in families.toSortedMap()) {
            val start = maxOf(next, center - (group.size - 1) / 2f)
            group.forEachIndexed { index, person -> columns[person.id] = start + index }
            next = start + group.size
        }
        val rootOffset = columns[root.id] ?: 0f
        for ((id, column) in columns) {
            positions[id] = column - rootOffset to generation
        }
    }
    return positions
}

@Composable
internal fun FamilyTree(
    archive: FamilyArchive,
    selected: Long?,
    onSelect: (Long) -> Unit,
    onMenu: (Long) -> Unit,
    onAddParent: (Long, String?) -> Unit
) {
    val positions = remember(archive.people, archive.links) { familyPositions(archive.people, archive.links) }
    val root = archive.people.firstOrNull { it.isMe }
    var viewport by remember { mutableStateOf(IntSize.Zero) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    var zoom by remember { mutableFloatStateOf(1f) }
    val colors = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val columnStep = with(density) { 106.dp.toPx() }
    val rowStep = with(density) { 106.dp.toPx() }
    val halfCell = with(density) { 23.dp.toPx() }
    val center = Offset(viewport.width / 2f, viewport.height * 0.56f)
    fun anchor(column: Float, row: Int) = center + pan + Offset(column * columnStep, row * rowStep) * zoom
    val parentCount = archive.links.count { it.type == PersonLink.PARENT && it.relatedPersonId == root?.id }
    val knownGenders = archive.links.filter { it.type == PersonLink.PARENT && it.relatedPersonId == root?.id }
        .mapNotNull { link -> archive.people.firstOrNull { it.id == link.personId }?.gender }
    val slots = when {
        root == null -> listOf(MALE, FEMALE)
        parentCount >= 2 -> emptyList()
        parentCount == 0 -> listOf(MALE, FEMALE)
        MALE in knownGenders -> listOf(FEMALE)
        else -> listOf(MALE)
    }
    val generations = positions.values.map { it.second }.distinct().sorted().ifEmpty { listOf(-1, 0) }
    Box(
        Modifier.fillMaxWidth().height(350.dp).background(colors.surface.copy(alpha = 0.7f))
            .border(1.dp, colors.outline).clipToBounds()
            .onSizeChanged { viewport = it }
            .pointerInput(Unit) {
                detectTransformGestures { centroid, drag, scale, _ ->
                    val updated = (zoom * scale).coerceIn(0.55f, 2.4f)
                    val pivot = Offset(size.width / 2f, size.height * 0.56f) + pan
                    pan += drag + (centroid - pivot) * (1f - updated / zoom)
                    zoom = updated
                }
            }
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 1.dp.toPx()
            val join = halfCell * zoom
            val partners = archive.links.filter { it.type == PersonLink.SPOUSE }
            for (link in partners) {
                val (firstColumn, firstRow) = positions[link.personId] ?: continue
                val (secondColumn, secondRow) = positions[link.relatedPersonId] ?: continue
                val first = anchor(firstColumn, firstRow)
                val second = anchor(secondColumn, secondRow)
                val left = if (first.x <= second.x) first else second
                val right = if (first.x <= second.x) second else first
                val wire = Path().apply {
                    moveTo(left.x + join, left.y)
                    quadraticTo((left.x + right.x) / 2, left.y - join, right.x - join, right.y)
                }
                drawPath(wire, colors.secondary, style = Stroke(stroke))
            }
            val incoming = archive.links.filter { it.type == PersonLink.PARENT }.groupBy { it.relatedPersonId }
            for ((childId, parents) in incoming) {
                val (childColumn, childRow) = positions[childId] ?: continue
                val locations = parents.mapNotNull { positions[it.personId] }.map { (x, y) -> anchor(x, y) }
                if (locations.isEmpty()) continue
                val child = anchor(childColumn, childRow)
                val start = Offset(locations.map { it.x }.average().toFloat(), locations.first().y + join)
                val middle = (start.y + child.y - join) / 2f
                val wire = Path().apply {
                    locations.forEach {
                        moveTo(it.x, it.y + join)
                        lineTo(it.x, start.y + join * 0.25f)
                        lineTo(start.x, start.y + join * 0.25f)
                    }
                    moveTo(start.x, start.y + join * 0.25f)
                    lineTo(start.x, middle)
                    lineTo(child.x, middle)
                    lineTo(child.x, child.y - join)
                }
                drawPath(wire, colors.secondary, style = Stroke(stroke))
            }
            for (gender in slots) {
                val parent = anchor(if (gender == MALE) -0.5f else 0.5f, -1)
                val child = anchor(0f, 0)
                drawLine(colors.outline, parent + Offset(0f, join), child - Offset(0f, join), stroke)
            }
        }
        generations.forEachIndexed { index, generation ->
            val rowCenter = anchor(0f, generation).y
            Text(
                romanGeneration(index + 1),
                Modifier.absoluteOffset { IntOffset(8.dp.roundToPx(), (rowCenter - 8.dp.toPx()).roundToInt()) },
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant
            )
        }
        val counts = remember(archive.ownerships) {
            archive.ownerships.groupBy { it.personId }.mapValues { (_, rows) -> rows.map { it.nodeId }.distinct().size }
        }
        val hasParents = remember(archive.links) {
            archive.links.filter { it.type == PersonLink.PARENT }.map(PersonLink::relatedPersonId).toSet()
        }
        for (person in archive.people) {
            val (column, row) = positions[person.id] ?: continue
            val label = kinship(person, archive.people, archive.links)?.label()
            TreeCell(anchor(column, row), zoom, person.name.take(1).uppercase(), person.name, label, counts[person.id] ?: 0,
                selected == person.id || selected == null && person.isMe,
                onClick = { onSelect(person.id) }, onMenu = { onMenu(person.id) },
                onAddParent = if (!person.isMe && person.id !in hasParents) {
                    { onAddParent(person.id, null) }
                } else null)
        }
        if (root == null) {
            val me = stringResource(R.string.family_me)
            TreeCell(anchor(0f, 0), zoom, me.take(1).uppercase(), me, null, null, true)
        }
        for (gender in slots) {
            val label = stringResource(if (gender == MALE) R.string.family_father else R.string.family_mother)
            TreeCell(anchor(if (gender == MALE) -0.5f else 0.5f, -1), zoom, stringResource(R.string.family_plus),
                label, null, null, false, onClick = root?.let { { onAddParent(it.id, gender) } })
        }
    }
}

private val romanDigits = listOf(
    1000 to "M", 900 to "CM", 500 to "D", 400 to "CD", 100 to "C", 90 to "XC",
    50 to "L", 40 to "XL", 10 to "X", 9 to "IX", 5 to "V", 4 to "IV", 1 to "I"
)

private fun romanGeneration(number: Int): String = buildString {
    var remaining = number
    for ((value, digit) in romanDigits) {
        repeat(remaining / value) { append(digit) }
        remaining %= value
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TreeCell(
    anchor: Offset,
    zoom: Float,
    initial: String,
    name: String,
    relation: String?,
    count: Int?,
    selected: Boolean,
    onClick: (() -> Unit)? = null,
    onMenu: (() -> Unit)? = null,
    onAddParent: (() -> Unit)? = null
) {
    val density = LocalDensity.current
    val colors = MaterialTheme.colorScheme
    val halfWidth = with(density) { 50.dp.toPx() }
    val halfSquare = with(density) { 23.dp.toPx() }
    Column(
        Modifier.absoluteOffset {
            IntOffset((anchor.x - halfWidth * zoom).roundToInt(), (anchor.y - halfSquare * zoom).roundToInt())
        }.width(100.dp).graphicsLayer {
            scaleX = zoom
            scaleY = zoom
            transformOrigin = TransformOrigin(0f, 0f)
        },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        val touch = if (onClick == null) Modifier else Modifier.combinedClickable(onClick = onClick, onLongClick = onMenu)
        Box(Modifier.fillMaxWidth().height(46.dp)) {
            Box(
                Modifier.align(Alignment.Center).size(46.dp)
                    .background(if (selected) colors.primaryContainer else colors.surface)
                    .border(if (selected) 2.dp else 1.dp, if (selected) colors.primary else colors.outline)
                    .then(touch).semantics { contentDescription = name },
                contentAlignment = Alignment.Center
            ) {
                Text(initial, style = MaterialTheme.typography.bodyLarge, color = colors.primary)
            }
            if (onAddParent != null) {
                val description = stringResource(R.string.family_add_parent)
                Box(
                    Modifier.align(Alignment.TopEnd).padding(end = 3.dp).size(24.dp)
                        .background(colors.surface).border(1.dp, colors.outline).clickable(onClick = onAddParent)
                        .semantics { contentDescription = description },
                    contentAlignment = Alignment.Center
                ) {
                    Text(stringResource(R.string.family_plus), color = colors.primary)
                }
            }
        }
        Text(name, Modifier.fillMaxWidth().padding(top = 3.dp), textAlign = TextAlign.Center,
            maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium)
        relation?.let {
            Text(it, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
        }
        if (count != null) {
            Text(stringResource(R.string.family_item_count, count), style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant)
        }
    }
}
