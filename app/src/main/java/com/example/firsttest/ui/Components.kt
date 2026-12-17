package com.example.firsttest.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.example.firsttest.R

val ContentMaxWidth = 600.dp
val CardShape = RoundedCornerShape(32.dp)

/**
 * Акцентный фон под светлый текст. Сам tertiaryContainer в динамической палитре бывает светлым,
 * и текст на нём не читается, поэтому оттенок подмешивается к тёмной поверхности.
 */
val ColorScheme.accentContainer: Color
    get() = lerp(surfaceContainerHigh, tertiary, 0.3f)

/** Отступы списка на экране: 16 dp по краям плюс системные панели из [inner]. */
fun screenPadding(inner: PaddingValues, bottom: Int = 16) = PaddingValues(
    start = 16.dp,
    end = 16.dp,
    top = inner.calculateTopPadding() + 16.dp,
    bottom = inner.calculateBottomPadding() + bottom.dp,
)

/** Держит содержимое по центру и не даёт ему растянуться на широких экранах. */
@Composable
fun CenteredColumn(content: @Composable (Modifier) -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        content(Modifier.widthIn(max = ContentMaxWidth).fillMaxSize())
    }
}

@Composable
fun ScreenTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.displaySmall,
        modifier = modifier.padding(horizontal = 8.dp).semantics { heading() },
    )
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleLarge,
        modifier = modifier.padding(start = 8.dp, top = 16.dp, bottom = 4.dp).semantics { heading() },
    )
}

@Composable
fun EmptyText(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(horizontal = 8.dp, vertical = 8.dp),
    )
}

/** Круглая галочка с пружинной анимацией. */
@Composable
fun CheckCircle(checked: Boolean, onChange: () -> Unit, label: String, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val progress by animateFloatAsState(
        if (checked) 1f else 0f, spring(dampingRatio = 0.55f, stiffness = 500f), label = "check"
    )
    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .toggleable(value = checked, role = Role.Checkbox) {
                haptics.performHapticFeedback(
                    if (checked) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn
                )
                onChange()
            }
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(26.dp)) {
            val value = progress.coerceAtLeast(0f)
            val line = 2.dp.toPx()
            drawCircle(colors.outline, radius = (size.minDimension - line) / 2, style = Stroke(line))
            if (value > 0f) {
                drawCircle(colors.primary, radius = size.minDimension / 2 * value)
                scale(value) {
                    val mark = Path().apply {
                        moveTo(size.width * 0.29f, size.height * 0.52f)
                        lineTo(size.width * 0.44f, size.height * 0.67f)
                        lineTo(size.width * 0.72f, size.height * 0.36f)
                    }
                    drawPath(
                        mark,
                        colors.onPrimary,
                        style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                }
            }
        }
    }
}

/** Вычеркнутая строка «сжимается» в капсулу. */
@Composable
fun rowShape(closed: Boolean): Shape {
    val corner by animateDpAsState(if (closed) 32.dp else 20.dp, label = "corner")
    return RoundedCornerShape(corner)
}

@Composable
fun SwipeToDelete(shape: Shape, onDelete: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val state = rememberSwipeToDismissBoxState()
    SwipeToDismissBox(
        state = state,
        modifier = modifier,
        onDismiss = { onDelete() },
        backgroundContent = {
            // В покое подложки нет, иначе по скруглённым краям строки просвечивает красный кант
            if (state.dismissDirection == SwipeToDismissBoxValue.Settled) return@SwipeToDismissBox
            val fromStart = state.dismissDirection == SwipeToDismissBoxValue.StartToEnd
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
    ) { content() }
}

/** Поле внизу экрана для быстрого добавления. */
@Composable
fun QuickAddBar(hint: String, onAdd: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val colors = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val submit = {
        if (text.isNotBlank()) {
            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
            onAdd(text.trim())
            text = ""
        }
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.background)
            .imePadding()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        TextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier.widthIn(max = ContentMaxWidth).fillMaxWidth(),
            placeholder = { Text(hint) },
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
            // Клавиатура остаётся открытой, чтобы добавить несколько записей подряд.
            keyboardActions = KeyboardActions(onDone = { submit() }),
            trailingIcon = {
                FilledIconButton(
                    onClick = submit,
                    enabled = text.isNotBlank(),
                    modifier = Modifier.padding(end = 4.dp).size(48.dp),
                ) {
                    Icon(painterResource(R.drawable.ic_add), stringResource(R.string.add))
                }
            },
        )
    }
}

@Composable
fun ConfirmDeleteDialog(title: String, text: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = {
            TextButton(onClick = {
                onDismiss()
                onConfirm()
            }) { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Показывает «удалено» и возвращает true, если нажали «Вернуть». */
suspend fun SnackbarHostState.showUndo(message: String, undo: String): Boolean {
    currentSnackbarData?.dismiss()
    return showSnackbar(message, undo, duration = SnackbarDuration.Short) == SnackbarResult.ActionPerformed
}
