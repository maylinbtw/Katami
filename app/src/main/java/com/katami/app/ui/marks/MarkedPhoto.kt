package com.katami.app.ui.marks

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.katami.app.R
import com.katami.app.data.local.entity.Node
import com.katami.app.data.local.entity.PhotoMark
import com.katami.app.ui.catalog.LoadState
import com.katami.app.ui.catalog.StatusText
import com.katami.app.ui.components.ActionGlyph
import com.katami.app.ui.components.ItemPhoto
import com.katami.app.ui.components.TerminalAction

@Composable
internal fun MarkedPhoto(node: Node, model: PhotoMarksViewModel, onAdd: (Float, Float) -> Unit) {
    val state by model.marks.collectAsStateWithLifecycle()
    val playing by model.playing.collectAsStateWithLifecycle()
    val error by model.error.collectAsStateWithLifecycle()
    var placing by rememberSaveable { mutableStateOf(false) }
    var removing by rememberSaveable { mutableStateOf<Long?>(null) }
    val marks = (state as? LoadState.Data)?.value.orEmpty()
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { model.stop() }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ItemPhoto(node.photoUri, Modifier.fillMaxWidth().aspectRatio(1.45f)) { width, height ->
            MarkOverlay(width, height, marks, playing, placing, model::toggle) { x, y ->
                placing = false
                onAdd(x, y)
            }
        }
        if (node.photoUri != null) {
            TerminalAction(
                stringResource(if (placing) R.string.archive_cancel else R.string.mark_add),
                { placing = !placing }, Modifier.fillMaxWidth(), glyph = if (placing) null else ActionGlyph.ADD
            )
            if (placing) StatusText(R.string.mark_point)
        }
        if (state == LoadState.Failed) StatusText(R.string.mark_error)
        if (marks.isNotEmpty()) {
            Text(stringResource(R.string.mark_title), style = MaterialTheme.typography.titleLarge)
            for (mark in marks) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    TerminalAction(mark.label, { model.toggle(mark) }, Modifier.weight(1f), primary = playing == mark.id)
                    TextButton(onClick = { removing = mark.id }) { Text(stringResource(R.string.archive_delete)) }
                }
            }
        }
        error?.let { StatusText(it) }
    }
    val selected = marks.firstOrNull { it.id == removing }
    if (selected != null) AlertDialog(
        onDismissRequest = { removing = null },
        title = { Text(stringResource(R.string.mark_remove)) },
        confirmButton = {
            TextButton(onClick = { model.delete(selected); removing = null }) { Text(stringResource(R.string.archive_delete)) }
        },
        dismissButton = { TextButton(onClick = { removing = null }) { Text(stringResource(R.string.archive_cancel)) } }
    )
}

@Composable
private fun MarkOverlay(
    imageWidth: Int,
    imageHeight: Int,
    marks: List<PhotoMark>,
    playing: Long?,
    placing: Boolean,
    onPlay: (PhotoMark) -> Unit,
    onPlace: (Float, Float) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val scale = minOf(maxWidth.value / imageWidth, maxHeight.value / imageHeight)
        val width = (imageWidth * scale).dp
        val height = (imageHeight * scale).dp
        val left = (maxWidth - width) / 2
        val top = (maxHeight - height) / 2
        if (placing) {
            Box(
                Modifier.absoluteOffset(left, top).size(width, height).border(1.dp, colors.primary)
                    .pointerInput(onPlace) {
                        detectTapGestures { point ->
                            onPlace((point.x / size.width).coerceIn(0f, 1f), (point.y / size.height).coerceIn(0f, 1f))
                        }
                    }
            )
        } else {
            for (mark in marks) {
                val x = (left + width * mark.x - 20.dp).coerceIn(0.dp, (maxWidth - 40.dp).coerceAtLeast(0.dp))
                val y = (top + height * mark.y - 20.dp).coerceIn(0.dp, (maxHeight - 40.dp).coerceAtLeast(0.dp))
                val active = playing == mark.id
                Box(
                    Modifier.absoluteOffset(x, y).size(40.dp)
                        .background(colors.surface.copy(alpha = 0.8f))
                        .border(if (active) 2.dp else 1.dp, colors.primary)
                        .clickable(role = Role.Button) { onPlay(mark) }
                        .semantics { contentDescription = mark.label },
                    contentAlignment = Alignment.Center
                ) { Text(stringResource(R.string.family_plus), color = colors.primary) }
            }
        }
    }
}
