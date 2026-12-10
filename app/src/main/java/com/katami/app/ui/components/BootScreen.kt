package com.katami.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.katami.app.R
import kotlinx.coroutines.delay

@Composable
fun BootScreen(onComplete: () -> Unit) {
    var step by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        delay(700)
        step = 1
        delay(700)
        step = 2
        delay(800)
        onComplete()
    }
    val colors = MaterialTheme.colorScheme
    Box(Modifier.fillMaxSize()) {
        TerminalBackdrop()
        AnimatedContent(
            targetState = step,
            modifier = Modifier.safeDrawingPadding().align(Alignment.Center).padding(24.dp),
            contentAlignment = Alignment.Center,
            label = "boot"
        ) { phase ->
            if (phase == 2) {
                Column(
                    Modifier.widthIn(max = 320.dp).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        stringResource(R.string.app_name),
                        Modifier.fillMaxWidth(),
                        color = colors.primary,
                        style = MaterialTheme.typography.displayLarge,
                        textAlign = TextAlign.Center
                    )
                    Box(Modifier.fillMaxWidth().height(1.dp).background(colors.secondary))
                    Text(
                        stringResource(R.string.boot_kanji),
                        Modifier.align(Alignment.End),
                        color = colors.primary,
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            } else {
                Text(
                    stringResource(if (phase == 0) R.string.boot_connect else R.string.boot_present),
                    color = colors.primary,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center
                )
            }
        }
        Scanlines()
    }
}
