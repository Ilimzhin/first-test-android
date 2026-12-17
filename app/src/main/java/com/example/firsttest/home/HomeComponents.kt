package com.example.firsttest.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.firsttest.R
import com.example.firsttest.auth.User
import java.util.Locale

private val CardShape = RoundedCornerShape(32.dp)

/**
 * Акцентный фон под светлый текст. Сам tertiaryContainer в динамической палитре бывает светлым,
 * и текст на нём не читается, поэтому оттенок подмешивается к тёмной поверхности.
 */
val ColorScheme.accentContainer: Color
    get() = lerp(surfaceContainerHigh, tertiary, 0.3f)

@Composable
fun ProgressCard(clock: FloatState, done: Int, total: Int, progress: Float, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val content = colors.onPrimaryContainer
    val animated = animateFloatAsState(progress, spring(stiffness = Spring.StiffnessLow), label = "progress")
    val caption = when {
        total == 0 -> stringResource(R.string.progress_empty)
        done == total -> stringResource(R.string.progress_done)
        done == 0 -> stringResource(R.string.progress_start)
        else -> pluralStringResource(R.plurals.progress_left, total - done, total - done)
    }
    Column(
        modifier
            .fillMaxWidth()
            .clip(CardShape)
            .flowingBackground(clock, colors.primaryContainer, colors.accentContainer, colors.secondaryContainer)
            .padding(24.dp)
    ) {
        Row {
            AnimatedContent(
                targetState = done,
                transitionSpec = {
                    val direction = if (targetState > initialState) 1 else -1
                    (slideInVertically { it * direction } + fadeIn()) togetherWith
                        (slideOutVertically { -it * direction } + fadeOut())
                },
                label = "done",
                modifier = Modifier.alignByBaseline(),
            ) {
                Text("$it", style = MaterialTheme.typography.displayLarge, color = content)
            }
            Text(
                text = stringResource(R.string.progress_total, total),
                style = MaterialTheme.typography.headlineSmall,
                color = content,
                modifier = Modifier.padding(start = 10.dp).alignByBaseline(),
            )
        }
        Text(caption, style = MaterialTheme.typography.bodyLarge, color = content)
        Spacer(Modifier.height(20.dp))
        WavyProgress(
            clock = clock,
            progress = { animated.value },
            color = content,
            trackColor = content.copy(alpha = 0.2f),
            modifier = Modifier.fillMaxWidth().height(16.dp),
        )
    }
}

@Composable
fun FocusTile(
    millisLeft: Long,
    running: Boolean,
    onToggle: () -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val colors = MaterialTheme.colorScheme
    val container by animateColorAsState(
        if (running) colors.primary else colors.surfaceContainerHigh, label = "focus container"
    )
    val content by animateColorAsState(if (running) colors.onPrimary else colors.onSurface, label = "focus content")
    val buttonColor by animateColorAsState(if (running) colors.onPrimary else colors.primary, label = "focus button")
    val buttonIcon by animateColorAsState(if (running) colors.primary else colors.onPrimary, label = "focus icon")
    // Круглая кнопка на ходу превращается в скруглённый квадрат.
    val corner by animateDpAsState(
        if (running) 14.dp else 24.dp, spring(dampingRatio = 0.5f, stiffness = 400f), label = "focus corner"
    )
    val seconds = (millisLeft + 999) / 1000

    Surface(modifier, shape = CardShape, color = container, contentColor = content) {
        Column(Modifier.padding(20.dp)) {
            Text(stringResource(R.string.focus_title), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Text(
                text = String.format(Locale.ROOT, "%02d:%02d", seconds / 60, seconds % 60),
                style = MaterialTheme.typography.displaySmall.copy(fontFeatureSettings = "tnum"),
                maxLines = 1,
            )
            Spacer(Modifier.heightIn(min = 16.dp).weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledIconButton(
                    onClick = {
                        haptics.performHapticFeedback(
                            if (running) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn
                        )
                        onToggle()
                    },
                    modifier = Modifier.size(48.dp),
                    shape = RoundedCornerShape(corner),
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = buttonColor, contentColor = buttonIcon
                    ),
                ) {
                    Icon(
                        painterResource(if (running) R.drawable.ic_pause else R.drawable.ic_play),
                        stringResource(if (running) R.string.focus_pause else R.string.focus_start),
                    )
                }
                if (millisLeft != FOCUS_MILLIS) {
                    IconButton(onClick = onReset, modifier = Modifier.size(48.dp)) {
                        Icon(painterResource(R.drawable.ic_replay), stringResource(R.string.focus_reset))
                    }
                }
            }
        }
    }
}

@Composable
fun WaterTile(clock: FloatState, glasses: Int, onChange: (Int) -> Unit, modifier: Modifier = Modifier) {
    val haptics = LocalHapticFeedback.current
    val colors = MaterialTheme.colorScheme
    val level = animateFloatAsState(
        glasses / WATER_GOAL.toFloat(),
        spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessLow),
        label = "water",
    )
    val change = { delta: Int ->
        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
        onChange(delta)
    }
    Surface(modifier, shape = CardShape, color = colors.surfaceContainerHigh, contentColor = colors.onSurface) {
        Column(Modifier.waterFill(clock, { level.value }, colors.accentContainer).padding(20.dp)) {
            Text(stringResource(R.string.water_title), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Text("$glasses", style = MaterialTheme.typography.displaySmall)
            Text(stringResource(R.string.water_goal, WATER_GOAL), style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.heightIn(min = 16.dp).weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledIconButton(
                    onClick = { change(1) },
                    enabled = glasses < WATER_GOAL,
                    modifier = Modifier.size(48.dp),
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = colors.tertiary, contentColor = colors.onTertiary
                    ),
                ) {
                    Icon(painterResource(R.drawable.ic_add), stringResource(R.string.water_add))
                }
                if (glasses > 0) {
                    IconButton(onClick = { change(-1) }, modifier = Modifier.size(48.dp)) {
                        Icon(painterResource(R.drawable.ic_remove), stringResource(R.string.water_remove))
                    }
                }
            }
        }
    }
}

@Composable
fun TaskRow(task: Task, onToggle: () -> Unit, onDelete: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val dismissState = rememberSwipeToDismissBoxState()
    val deleteLabel = stringResource(R.string.task_delete)
    val done by animateFloatAsState(
        if (task.done) 1f else 0f, spring(dampingRatio = 0.55f, stiffness = 500f), label = "done"
    )
    // Выполненная задача «сжимается» в капсулу.
    val corner by animateDpAsState(if (task.done) 32.dp else 20.dp, label = "corner")
    val shape = RoundedCornerShape(corner)

    SwipeToDismissBox(
        state = dismissState,
        modifier = modifier,
        onDismiss = { onDelete() },
        backgroundContent = {
            val fromStart = dismissState.dismissDirection == SwipeToDismissBoxValue.StartToEnd
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(shape)
                    .background(colors.errorContainer)
                    .padding(horizontal = 24.dp),
                contentAlignment = if (fromStart) Alignment.CenterStart else Alignment.CenterEnd,
            ) {
                Icon(painterResource(R.drawable.ic_delete), null, tint = colors.onErrorContainer)
            }
        },
    ) {
        Surface(shape = shape, color = colors.surfaceContainer) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .toggleable(value = task.done, role = Role.Checkbox, onValueChange = { onToggle() })
                    .semantics {
                        customActions = listOf(CustomAccessibilityAction(deleteLabel) { onDelete(); true })
                    }
                    .heightIn(min = 64.dp)
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                CheckMark({ done }, colors.outline, colors.primary, colors.onPrimary)
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = lerp(colors.onSurface, colors.onSurfaceVariant, done.coerceIn(0f, 1f)),
                    textDecoration = if (task.done) TextDecoration.LineThrough else null,
                )
            }
        }
    }
}

@Composable
private fun CheckMark(progress: () -> Float, outline: Color, fill: Color, mark: Color) {
    Canvas(Modifier.size(26.dp)) {
        val value = progress().coerceAtLeast(0f)
        val line = 2.dp.toPx()
        drawCircle(outline, radius = (size.minDimension - line) / 2, style = Stroke(line))
        if (value > 0f) {
            drawCircle(fill, radius = size.minDimension / 2 * value)
            scale(value) {
                val path = Path().apply {
                    moveTo(size.width * 0.29f, size.height * 0.52f)
                    lineTo(size.width * 0.44f, size.height * 0.67f)
                    lineTo(size.width * 0.72f, size.height * 0.36f)
                }
                drawPath(path, mark, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
    }
}

@Composable
fun AddTaskBar(onAdd: (String) -> Unit, maxWidth: Dp, modifier: Modifier = Modifier) {
    var text by rememberSaveable { mutableStateOf("") }
    val colors = MaterialTheme.colorScheme
    val submit = {
        if (text.isNotBlank()) {
            onAdd(text)
            text = ""
        }
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.background)
            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        TextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier.widthIn(max = maxWidth).fillMaxWidth(),
            placeholder = { Text(stringResource(R.string.task_hint)) },
            singleLine = true,
            shape = CircleShape,
            colors = TextFieldDefaults.colors(
                focusedContainerColor = colors.surfaceContainerHighest,
                unfocusedContainerColor = colors.surfaceContainerHighest,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
            ),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Done,
            ),
            // Клавиатура остаётся открытой, чтобы добавить несколько задач подряд.
            keyboardActions = KeyboardActions(onDone = { submit() }),
            trailingIcon = {
                FilledIconButton(
                    onClick = submit,
                    enabled = text.isNotBlank(),
                    modifier = Modifier.padding(end = 4.dp).size(48.dp),
                ) {
                    Icon(painterResource(R.drawable.ic_add), stringResource(R.string.task_add))
                }
            },
        )
    }
}

@Composable
fun AccountButton(user: User, onSignOut: (() -> Unit)?, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    var expanded by remember { mutableStateOf(false) }
    val label = stringResource(R.string.account_menu)
    Box(modifier) {
        FilledIconButton(
            onClick = { expanded = true },
            modifier = Modifier.size(48.dp).semantics { contentDescription = label },
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = colors.primaryContainer, contentColor = colors.onPrimaryContainer
            ),
        ) {
            Text(user.name.take(1).uppercase(), style = MaterialTheme.typography.titleLarge)
        }
        DropdownMenu(expanded, onDismissRequest = { expanded = false }, shape = RoundedCornerShape(20.dp)) {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                Text(user.name, style = MaterialTheme.typography.titleMedium)
                Text(user.email, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            }
            if (onSignOut != null) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.sign_out)) },
                    onClick = {
                        expanded = false
                        onSignOut()
                    },
                )
            }
        }
    }
}
