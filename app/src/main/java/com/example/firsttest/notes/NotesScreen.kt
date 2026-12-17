package com.example.firsttest.notes

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.firsttest.R
import com.example.firsttest.container
import com.example.firsttest.data.GroupSummary
import com.example.firsttest.data.NoteGroup
import com.example.firsttest.ui.CardShape
import com.example.firsttest.ui.CenteredColumn
import com.example.firsttest.ui.EmptyText
import com.example.firsttest.ui.ScreenTitle
import com.example.firsttest.ui.screenPadding
import kotlinx.coroutines.launch

/** Тёмные тона, на которых одинаково хорошо читается [OnGroupColor]. */
private val GroupColors = listOf(
    Color(0xFF3B4A7A), Color(0xFF5B3F6B), Color(0xFF6B3F4A), Color(0xFF6A4F2C), Color(0xFF2F5D4A), Color(0xFF2C5A66),
)
val OnGroupColor = Color(0xFFF1EEF7)

fun groupColor(index: Int): Color = GroupColors[index.mod(GroupColors.size)]

/** Все группы заметок. */
@Composable
fun NotesScreen(onOpenGroup: (Long) -> Unit) {
    val dao = LocalContext.current.container.database.notes()
    val scope = rememberCoroutineScope()
    val groups by remember { dao.groups() }.collectAsStateWithLifecycle(null)
    var creating by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { creating = true },
                icon = { Icon(painterResource(R.drawable.ic_add), null) },
                text = { Text(stringResource(R.string.group_new)) },
            )
        },
    ) { inner ->
        CenteredColumn { modifier ->
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 150.dp),
                modifier = modifier,
                contentPadding = screenPadding(inner, bottom = 96),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    ScreenTitle(stringResource(R.string.tab_notes), Modifier.padding(bottom = 8.dp))
                }
                if (groups?.isEmpty() == true) {
                    item(span = { GridItemSpan(maxLineSpan) }) { EmptyText(stringResource(R.string.notes_empty)) }
                }
                items(groups.orEmpty(), key = { it.group.id }) { summary ->
                    GroupCard(summary, onClick = { onOpenGroup(summary.group.id) }, Modifier.animateItem())
                }
            }
        }
    }

    if (creating) {
        GroupDialog(
            group = NoteGroup(name = "", color = groups?.size ?: 0),
            title = stringResource(R.string.group_new),
            onSave = { scope.launch { onOpenGroup(dao.insert(it)) } },
            onDismiss = { creating = false },
        )
    }
}

@Composable
private fun GroupCard(summary: GroupSummary, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val total = summary.open + summary.closed
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = CardShape,
        color = groupColor(summary.group.color),
        contentColor = OnGroupColor,
    ) {
        Column(Modifier.heightIn(min = 150.dp).padding(20.dp)) {
            Text(
                text = summary.group.name,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.weight(1f).heightIn(min = 16.dp))
            Text(
                text = when {
                    total == 0 -> stringResource(R.string.group_no_notes)
                    summary.open == 0 -> stringResource(R.string.group_all_closed)
                    else -> pluralStringResource(R.plurals.group_open, summary.open, summary.open)
                },
                style = MaterialTheme.typography.bodyMedium,
            )
            if (total > 0) {
                LinearProgressIndicator(
                    progress = { summary.closed.toFloat() / total },
                    modifier = Modifier.padding(top = 10.dp).fillMaxWidth(),
                    color = OnGroupColor,
                    trackColor = OnGroupColor.copy(alpha = 0.25f),
                    drawStopIndicator = {},
                )
            }
        }
    }
}

/** Создание и изменение группы. */
@Composable
fun GroupDialog(group: NoteGroup, title: String, onSave: (NoteGroup) -> Unit, onDismiss: () -> Unit) {
    var name by rememberSaveable { mutableStateOf(group.name) }
    var color by rememberSaveable { mutableIntStateOf(group.color.mod(GroupColors.size)) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.group_name)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                )
                Row(Modifier.fillMaxWidth().selectableGroup(), Arrangement.SpaceBetween) {
                    GroupColors.forEachIndexed { index, value ->
                        val label = stringResource(R.string.group_color, index + 1)
                        val selected = index == color
                        Spacer(
                            Modifier
                                .size(40.dp)
                                .background(value, CircleShape)
                                .border(
                                    width = if (selected) 3.dp else 0.dp,
                                    color = if (selected) OnGroupColor else Color.Transparent,
                                    shape = CircleShape,
                                )
                                .selectable(selected) { color = index }
                                .semantics { contentDescription = label }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onDismiss()
                    onSave(group.copy(name = name.trim(), color = color))
                },
                enabled = name.isNotBlank(),
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
