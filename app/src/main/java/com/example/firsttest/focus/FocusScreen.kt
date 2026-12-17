package com.example.firsttest.focus

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonColors
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.firsttest.R
import com.example.firsttest.container
import com.example.firsttest.ui.CenteredColumn
import com.example.firsttest.ui.ScreenTitle
import com.example.firsttest.ui.minutes
import com.example.firsttest.ui.screenPadding
import java.time.LocalDateTime
import java.util.Locale

private val Lengths = listOf(15, 25, 45, 60)

fun FocusState.clockText(): String {
    val seconds = (left + 999) / 1000
    return String.format(Locale.ROOT, "%02d:%02d", seconds / 60, seconds % 60)
}

@Composable
fun FocusScreen() {
    val container = LocalContext.current.container
    val timer = container.focusTimer
    val state by timer.state.collectAsStateWithLifecycle()
    val now by remember { minutes() }.collectAsStateWithLifecycle(LocalDateTime.now())
    val today = now.toLocalDate().toEpochDay()
    val dao = container.database.focus()
    val todayMinutes by remember(today) { dao.minutes(today, today) }.collectAsStateWithLifecycle(0)
    val weekMinutes by remember(today) { dao.minutes(today - 6, today) }.collectAsStateWithLifecycle(0)
    val colors = MaterialTheme.colorScheme

    Scaffold { inner ->
        CenteredColumn { modifier ->
            Column(
                modifier = modifier.verticalScroll(rememberScrollState()).padding(screenPadding(inner)),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                ScreenTitle(stringResource(R.string.tab_focus), Modifier.fillMaxWidth())
                Box(
                    modifier = Modifier.padding(32.dp).widthIn(max = 300.dp).fillMaxWidth().aspectRatio(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(Modifier.fillMaxSize()) {
                        val line = 14.dp.toPx()
                        val area = Size(size.width - line, size.height - line)
                        val corner = Offset(line / 2, line / 2)
                        val part = state.left.toFloat() / (state.minutes * FocusState.MINUTE)
                        drawArc(colors.surfaceContainerHighest, 0f, 360f, false, corner, area, style = Stroke(line))
                        drawArc(
                            colors.primary, -90f, 360f * part, false, corner, area,
                            style = Stroke(line, cap = StrokeCap.Round),
                        )
                    }
                    Text(
                        text = state.clockText(),
                        style = MaterialTheme.typography.displayLarge.copy(fontFeatureSettings = "tnum"),
                        maxLines = 1,
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FocusButton(state, size = 80.dp)
                    if (state.started) {
                        FilledTonalIconButton(onClick = timer::reset, modifier = Modifier.size(56.dp)) {
                            Icon(painterResource(R.drawable.ic_replay), stringResource(R.string.focus_reset))
                        }
                    }
                }
                Row(
                    modifier = Modifier.padding(top = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Lengths.forEach { length ->
                        FilterChip(
                            selected = state.minutes == length,
                            // Начатую сессию нельзя случайно сбросить сменой длительности
                            enabled = !state.started && !state.running,
                            onClick = { timer.setMinutes(length) },
                            label = { Text(stringResource(R.string.focus_minutes, length)) },
                        )
                    }
                }
                Row(Modifier.padding(top = 24.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Total(stringResource(R.string.focus_today), todayMinutes, Modifier.weight(1f))
                    Total(stringResource(R.string.focus_week), weekMinutes, Modifier.weight(1f))
                }
            }
        }
    }
}

/** Старт и пауза; на ходу круг превращается в скруглённый квадрат. */
@Composable
fun FocusButton(
    state: FocusState,
    size: Dp,
    colors: IconButtonColors = IconButtonDefaults.filledIconButtonColors(),
) {
    val container = LocalContext.current.container
    val haptics = LocalHapticFeedback.current
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    val corner by animateDpAsState(
        if (state.running) size * 0.3f else size / 2, spring(dampingRatio = 0.5f, stiffness = 400f), label = "corner"
    )
    FilledIconButton(
        onClick = {
            haptics.performHapticFeedback(
                if (state.running) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn
            )
            // Без уведомления не узнать, что время вышло, если приложение свёрнуто
            if (!state.running && !container.notifications.eventsEnabled()) {
                permission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            container.focusTimer.toggle()
        },
        modifier = Modifier.size(size),
        shape = RoundedCornerShape(corner),
        colors = colors,
    ) {
        Icon(
            painterResource(if (state.running) R.drawable.ic_pause else R.drawable.ic_play),
            stringResource(if (state.running) R.string.focus_pause else R.string.focus_start),
            Modifier.size(size * 0.45f),
        )
    }
}

@Composable
private fun Total(label: String, minutes: Int, modifier: Modifier = Modifier) {
    Surface(modifier, shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(20.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.size(4.dp))
            Text(
                text = if (minutes < 60) stringResource(R.string.focus_minutes, minutes)
                else stringResource(R.string.focus_hours_minutes, minutes / 60, minutes % 60),
                style = MaterialTheme.typography.titleLarge,
            )
        }
    }
}
