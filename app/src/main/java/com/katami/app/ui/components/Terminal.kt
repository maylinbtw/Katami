package com.katami.app.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.katami.app.R
import com.katami.app.ui.theme.KatamiScanline

enum class ActionGlyph { ADD, NEXT }

@Composable
fun TerminalBackdrop(modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Canvas(modifier.fillMaxSize()) {
        val center = Offset(size.width * 0.83f, size.height * 0.06f)
        drawRect(colors.background)
        drawRect(
            Brush.radialGradient(
                listOf(colors.primaryContainer, colors.surface.copy(alpha = 0.7f), colors.background),
                center = center,
                radius = size.width * 1.08f
            )
        )
        for (ring in 1..5) {
            val radius = size.width * (0.18f + ring * 0.155f)
            drawArc(
                color = colors.primary.copy(alpha = if (ring == 3) 0.18f else 0.1f),
                startAngle = 20f + ring * 9f,
                sweepAngle = 265f,
                useCenter = false,
                topLeft = center - Offset(radius, radius),
                size = Size(radius * 2, radius * 2),
                style = Stroke(if (ring == 4) 4.dp.toPx() else 1.dp.toPx())
            )
        }
        repeat(340) { index ->
            val x = ((index * 197 + index * index * 17) % 941) / 941f * size.width
            val y = ((index * 79 + index * index * 5) % 991) / 991f * size.height
            drawCircle(colors.primary.copy(alpha = 0.09f), radius = 0.6.dp.toPx(), center = Offset(x, y))
        }
    }
}

@Composable
fun Scanlines(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().drawWithCache {
        val lines = Path()
        val spacing = 4.dp.toPx()
        var y = 0f
        while (y < size.height) {
            lines.moveTo(0f, y)
            lines.lineTo(size.width, y)
            y += spacing
        }
        onDrawBehind { drawPath(lines, KatamiScanline, style = Stroke(1.dp.toPx())) }
    })
}

@Composable
fun TerminalAction(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    primary: Boolean = false,
    glyph: ActionGlyph? = null
) {
    val colors = MaterialTheme.colorScheme
    val background = if (primary && enabled) colors.primaryContainer else colors.surface
    val foreground = if (enabled) colors.onSurface else colors.onSurfaceVariant
    Row(
        modifier
            .border(1.dp, if (primary && enabled) colors.secondary else colors.outline)
            .background(background)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = foreground,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f).padding(horizontal = 10.dp, vertical = 10.dp)
        )
        if (glyph != null) {
            Box(
                Modifier.size(44.dp).background(if (enabled) colors.primary else colors.outline),
                contentAlignment = Alignment.Center
            ) {
                Canvas(Modifier.size(16.dp)) {
                    val stroke = 1.5.dp.toPx()
                    if (glyph == ActionGlyph.ADD) {
                        drawLine(colors.onPrimary, Offset(0f, center.y), Offset(size.width, center.y), stroke)
                        drawLine(colors.onPrimary, Offset(center.x, 0f), Offset(center.x, size.height), stroke)
                    } else {
                        drawLine(colors.onPrimary, Offset(size.width * 0.3f, 0f), Offset(size.width * 0.7f, center.y), stroke)
                        drawLine(colors.onPrimary, Offset(size.width * 0.7f, center.y), Offset(size.width * 0.3f, size.height), stroke)
                    }
                }
            }
        }
    }
}

@Composable
fun TerminalWindow(
    title: String,
    modifier: Modifier = Modifier,
    collapsedContent: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit
) {
    var expanded by rememberSaveable { mutableStateOf(true) }
    val colors = MaterialTheme.colorScheme
    Column(modifier.border(1.dp, colors.outline).background(colors.surface.copy(alpha = 0.86f))) {
        TerminalWindowHeader(title, expanded, onToggle = { expanded = !expanded })
        if (expanded) content() else collapsedContent?.invoke()
    }
}

@Composable
internal fun TerminalWindowHeader(
    title: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    count: Int? = null
) {
    val colors = MaterialTheme.colorScheme
    val toggle = stringResource(if (expanded) R.string.window_collapse else R.string.window_expand)
    Row(
        modifier.fillMaxWidth()
            .background(colors.primaryContainer)
            .clickable(role = Role.Button, onClickLabel = toggle, onClick = onToggle)
            .heightIn(min = 48.dp)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(6.dp).background(colors.primary))
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, color = colors.onSurface)
        if (count != null) {
            Text(
                stringResource(R.string.timeline_item_count, count),
                style = MaterialTheme.typography.labelMedium,
                color = colors.onSurfaceVariant
            )
        }
        Canvas(Modifier.size(13.dp)) {
            drawLine(colors.primary, Offset(0f, center.y), Offset(size.width, center.y), 1.dp.toPx())
            if (!expanded) {
                drawLine(colors.primary, Offset(center.x, 0f), Offset(center.x, size.height), 1.dp.toPx())
            }
        }
    }
}

internal enum class ArchiveTab(@StringRes val title: Int, val route: String, val enabled: Boolean = true) {
    CATALOG(R.string.nav_catalog, "catalog"),
    TIMELINE(R.string.nav_timeline, "timeline"),
    FAMILY(R.string.nav_family, "family", enabled = false),
    SEARCH(R.string.nav_search, "search", enabled = false)
}

@Composable
internal fun ArchiveNavigation(selectedTab: ArchiveTab, onSelect: (ArchiveTab) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().background(colors.background)
            .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal))
            .selectableGroup()
            .padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        ArchiveTab.entries.forEachIndexed { index, tab ->
            val active = tab == selectedTab
            val tint = when {
                active -> colors.primary
                tab.enabled -> colors.onSurfaceVariant
                else -> colors.onSurfaceVariant.copy(alpha = 0.6f)
            }
            Column(
                Modifier.weight(1f)
                    .background(if (active) colors.surface else colors.background)
                    .selectable(selected = active, enabled = tab.enabled, role = Role.Tab) { onSelect(tab) }
                    .heightIn(min = 48.dp)
                    .padding(vertical = 9.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    stringResource(R.string.tab_number, index + 1),
                    color = tint,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.semantics { hideFromAccessibility() }
                )
                Text(
                    stringResource(tab.title),
                    color = tint,
                    style = MaterialTheme.typography.labelSmall,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
