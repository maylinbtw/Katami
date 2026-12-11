package com.katami.app.ui.logs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.katami.app.R
import com.katami.app.data.local.entity.Log
import com.katami.app.ui.components.TerminalAction
import java.text.DateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LogCard(log: Log, playing: Boolean, playbackFailed: Boolean, onPlayback: () -> Unit, narrator: String? = null) {
    val colors = MaterialTheme.colorScheme
    val locale = LocalConfiguration.current.locales[0] ?: Locale.getDefault()
    val date = remember(log.createdAt, locale) {
        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, locale)
            .format(Date(log.createdAt))
    }
    Column(
        Modifier.fillMaxWidth().border(1.dp, colors.outline).background(colors.surface).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(date, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
        narrator?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = colors.primary) }
        log.question?.let { Text(it, style = MaterialTheme.typography.titleLarge) }
        if (log.text.isNotBlank()) {
            Text(log.text, style = MaterialTheme.typography.bodyMedium, color = colors.onSurface)
        }
        if (log.voiceUri != null) {
            TerminalAction(
                stringResource(if (playing) R.string.stop_voice else R.string.play_voice),
                onPlayback,
                Modifier.fillMaxWidth(),
                primary = playing
            )
        }
        if (playbackFailed) {
            Text(
                stringResource(R.string.voice_play_error),
                style = MaterialTheme.typography.bodySmall,
                color = colors.error
            )
        }
    }
}
