package com.katami.app.ui.family

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.katami.app.R
import com.katami.app.data.local.entity.PersonLink
import kotlin.math.roundToInt

private val ColumnStep = 106.dp
private val RowStep = 88.dp
private val CellWidth = 80.dp
private val CellHeight = 46.dp
private val AddButtonSize = 24.dp

@Composable
internal fun FamilyTree(
    archive: FamilyArchive,
    selected: Long?,
    onSelect: (Long) -> Unit,
    onMenu: (Long) -> Unit,
    onAddParent: (Long, String?) -> Unit
) {
    val positions = remember(archive.people, archive.links) { familyPositions(archive.people, archive.links) }
    val parentLinks = remember(archive.links) { archive.links.filter { it.type == PersonLink.PARENT } }
    val parentsByChild = remember(parentLinks) {
        parentLinks.groupBy(PersonLink::relatedPersonId) { it.personId }
    }
    val branches = remember(positions, parentsByChild) {
        parentBranches(positions, parentsByChild)
    }
    val root = archive.people.firstOrNull { it.isMe }
    val rootParents = root?.let { parentsByChild[it.id] }.orEmpty()
    val showParentSlots = rootParents.isEmpty()
    val colors = MaterialTheme.colorScheme
    val density = LocalDensity.current
    var pan by remember { mutableStateOf(Offset.Zero) }
    var zoomMultiplier by remember { mutableFloatStateOf(1f) }

    BoxWithConstraints(
        Modifier.fillMaxWidth().height(350.dp).background(colors.surface.copy(alpha = 0.7f))
            .border(1.dp, colors.outline).clipToBounds()
    ) {
        val columnStep = with(density) { ColumnStep.toPx() }
        val rowStep = with(density) { RowStep.toPx() }
        val halfHeight = with(density) { CellHeight.toPx() / 2f }
        val halfWidth = with(density) { CellWidth.toPx() / 2f }
        val addButton = with(density) { AddButtonSize.toPx() }
        val padding = with(density) { 12.dp.toPx() }
        val width = with(density) { maxWidth.toPx() }
        val height = with(density) { maxHeight.toPx() }
        val bounds = positions.values.toMutableList()
        if (showParentSlots) bounds.addAll(listOf(-0.5f to -1, 0.5f to -1))
        if (root == null) bounds.add(0f to 0)
        val leftEdge = bounds.minOf { it.first } * columnStep - halfWidth
        val rightEdge = bounds.maxOf { it.first } * columnStep + halfWidth + addButton
        val topEdge = bounds.minOf { it.second } * rowStep - halfHeight
        val bottomEdge = bounds.maxOf { it.second } * rowStep + halfHeight
        val fit = minOf(
            (width - 2 * padding) / (rightEdge - leftEdge),
            (height - 2 * padding) / (bottomEdge - topEdge),
            1f
        ).coerceAtLeast(0.55f)
        val center = Offset(
            (width - (leftEdge + rightEdge) * fit) / 2f,
            (height - (topEdge + bottomEdge) * fit) / 2f
        )
        val zoom = fit * zoomMultiplier
        fun anchor(column: Float, row: Int) = center + pan + Offset(column * columnStep, row * rowStep) * zoom
        fun anchor(position: Pair<Float, Int>) = anchor(position.first, position.second)
        Box(
            Modifier.fillMaxSize().pointerInput(center, fit) {
                detectTransformGestures { centroid, drag, scale, _ ->
                    val oldZoom = fit * zoomMultiplier
                    val newZoom = (oldZoom * scale).coerceIn(0.55f, 2.4f)
                    pan += drag + (centroid - center - pan) * (1f - newZoom / oldZoom)
                    zoomMultiplier = newZoom / fit
                }
            }
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val stroke = 1.dp.toPx()
                val join = halfHeight * zoom
                for (link in archive.links) {
                    if (link.type != PersonLink.SPOUSE) continue
                    val first = positions[link.personId]?.let { anchor(it) } ?: continue
                    val second = positions[link.relatedPersonId]?.let { anchor(it) } ?: continue
                    val (left, right) = if (first.x <= second.x) first to second else second to first
                    val wire = Path().apply {
                        moveTo(left.x + halfWidth * zoom, left.y)
                        quadraticTo((left.x + right.x) / 2, left.y - join, right.x - halfWidth * zoom, right.y)
                    }
                    drawPath(wire, colors.secondary, style = Stroke(stroke))
                }
                for (branch in branches) {
                    val parents = branch.parents.map { anchor(it) }
                    val children = branch.children.map { anchor(it) }
                    val bottom = parents.first().y + join
                    val top = children.first().y - join
                    val rail = bottom + (top - bottom) * branch.height
                    val ends = parents + children
                    drawLine(colors.secondary, Offset(ends.minOf { it.x }, rail), Offset(ends.maxOf { it.x }, rail), stroke)
                    for (parent in parents) drawLine(colors.secondary, Offset(parent.x, bottom), Offset(parent.x, rail), stroke)
                    for (child in children) drawLine(colors.secondary, Offset(child.x, rail), Offset(child.x, top), stroke)
                }
                if (showParentSlots) {
                    val child = anchor(0f, 0)
                    for (column in listOf(-0.5f, 0.5f)) {
                        val parent = anchor(column, -1)
                        drawLine(colors.outline, parent + Offset(0f, join), child - Offset(0f, join), stroke)
                    }
                }
            }
            for (person in archive.people) {
                val position = positions[person.id] ?: continue
                val parents = parentsByChild[person.id].orEmpty()
                val addParent = if (parents.size < 2 && !(person.isMe && showParentSlots)) {
                    {
                        val gender = if (person.isMe) {
                            when (archive.people.firstOrNull { it.id in parents }?.gender) {
                                MALE -> FEMALE
                                FEMALE -> MALE
                                else -> null
                            }
                        } else null
                        onAddParent(person.id, gender)
                    }
                } else null
                TreeCell(
                    anchor(position), zoom, person.name, selected == person.id || selected == null && person.isMe,
                    onClick = { onSelect(person.id) },
                    onMenu = { onMenu(person.id) },
                    onAddParent = addParent
                )
            }
            if (root == null) TreeCell(anchor(0f, 0), zoom, stringResource(R.string.family_me), selected = true)
            if (showParentSlots) {
                for (gender in listOf(MALE, FEMALE)) {
                    val description = stringResource(if (gender == MALE) R.string.family_father else R.string.family_mother)
                    TreeCell(
                        anchor(if (gender == MALE) -0.5f else 0.5f, -1), zoom,
                        stringResource(R.string.family_plus), selected = false,
                        description = description,
                        onClick = root?.let { { onAddParent(it.id, gender) } }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TreeCell(
    anchor: Offset,
    zoom: Float,
    name: String,
    selected: Boolean,
    description: String? = null,
    onClick: (() -> Unit)? = null,
    onMenu: (() -> Unit)? = null,
    onAddParent: (() -> Unit)? = null
) {
    val colors = MaterialTheme.colorScheme
    val touch = if (onClick == null) Modifier else Modifier.combinedClickable(onClick = onClick, onLongClick = onMenu)
    Box(
        Modifier.absoluteOffset {
            IntOffset(
                (anchor.x - CellWidth.toPx() * zoom / 2f).roundToInt(),
                (anchor.y - CellHeight.toPx() * zoom / 2f).roundToInt()
            )
        }.size(if (onAddParent == null) CellWidth else ColumnStep, CellHeight)
            .graphicsLayer {
                scaleX = zoom
                scaleY = zoom
                transformOrigin = TransformOrigin(0f, 0f)
            }
    ) {
        Box(
            Modifier.size(CellWidth, CellHeight)
                .background(if (selected) colors.primaryContainer else colors.surface)
                .border(if (selected) 2.dp else 1.dp, if (selected) colors.primary else colors.outline)
                .then(touch).then(if (description == null) Modifier else Modifier.semantics { contentDescription = description }),
            contentAlignment = Alignment.Center
        ) {
            Text(name, Modifier.padding(horizontal = 5.dp), color = colors.primary,
                textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelMedium)
        }
        if (onAddParent != null) {
            val addLabel = stringResource(R.string.family_add_parent)
            Box(
                Modifier.align(Alignment.TopEnd).size(AddButtonSize)
                    .background(colors.surface).border(1.dp, colors.outline).clickable(onClick = onAddParent)
                    .semantics { contentDescription = addLabel },
                contentAlignment = Alignment.Center
            ) {
                Text(stringResource(R.string.family_plus), color = colors.primary)
            }
        }
    }
}
