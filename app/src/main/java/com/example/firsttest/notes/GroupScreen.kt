package com.example.firsttest.notes

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.example.firsttest.R
import com.example.firsttest.container
import com.example.firsttest.data.Note
import com.example.firsttest.data.NoteWithPhotos
import com.example.firsttest.ui.CenteredColumn
import com.example.firsttest.ui.CheckCircle
import com.example.firsttest.ui.ConfirmDeleteDialog
import com.example.firsttest.ui.EmptyText
import com.example.firsttest.ui.QuickAddBar
import com.example.firsttest.ui.SwipeToDelete
import com.example.firsttest.ui.rowShape
import com.example.firsttest.ui.screenPadding
import com.example.firsttest.ui.showUndo
import kotlinx.coroutines.launch

/** Заметки одной группы: сверху открытые, под ними закрытые. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupScreen(groupId: Long, onOpenNote: (Long) -> Unit, onBack: () -> Unit) {
    val container = LocalContext.current.container
    val dao = container.database.notes()
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val group by remember(groupId) { dao.group(groupId) }.collectAsStateWithLifecycle(null)
    val notes by remember(groupId) { dao.notes(groupId) }.collectAsStateWithLifecycle(null)
    val (closed, open) = notes.orEmpty().partition { it.note.closed }

    var showClosed by rememberSaveable { mutableStateOf(true) }
    var menu by remember { mutableStateOf(false) }
    var editing by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    val deletedMessage = stringResource(R.string.note_deleted)
    val undo = stringResource(R.string.undo)

    fun delete(item: NoteWithPhotos) {
        scope.launch {
            dao.delete(item.note)
            if (snackbar.showUndo(deletedMessage, undo)) dao.restore(item)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(group?.name.orEmpty(), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back))
                    }
                },
                actions = {
                    IconButton(onClick = { menu = true }) {
                        Icon(painterResource(R.drawable.ic_more), stringResource(R.string.more))
                    }
                    DropdownMenu(menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.edit)) },
                            onClick = {
                                menu = false
                                editing = true
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.delete)) },
                            onClick = {
                                menu = false
                                deleting = true
                            },
                        )
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            QuickAddBar(stringResource(R.string.note_hint)) {
                scope.launch { dao.insert(Note(groupId = groupId, title = it)) }
            }
        },
    ) { inner ->
        CenteredColumn { modifier ->
            LazyColumn(
                modifier = modifier,
                contentPadding = screenPadding(inner, bottom = 8),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (notes?.isEmpty() == true) {
                    item(key = "empty") { EmptyText(stringResource(R.string.group_empty), Modifier.animateItem()) }
                }
                val row: @Composable (NoteWithPhotos, Modifier) -> Unit = { item, itemModifier ->
                    NoteRow(
                        item = item,
                        onClick = { onOpenNote(item.note.id) },
                        onToggle = { scope.launch { dao.setClosed(item.note.id, !item.note.closed) } },
                        onDelete = { delete(item) },
                        modifier = itemModifier,
                    )
                }
                items(open, key = { it.note.id }) { row(it, Modifier.animateItem()) }
                if (closed.isNotEmpty()) {
                    item(key = "closed") {
                        ClosedHeader(closed.size, showClosed, { showClosed = !showClosed }, Modifier.animateItem())
                    }
                    if (showClosed) items(closed, key = { it.note.id }) { row(it, Modifier.animateItem()) }
                }
            }
        }
    }

    val current = group ?: return
    if (editing) {
        GroupDialog(
            group = current,
            title = stringResource(R.string.group_edit),
            onSave = { scope.launch { dao.update(it) } },
            onDismiss = { editing = false },
        )
    }
    if (deleting) {
        ConfirmDeleteDialog(
            title = stringResource(R.string.group_delete_title, current.name),
            text = stringResource(R.string.group_delete_text),
            onConfirm = {
                onBack()
                // Не в scope экрана: он закрывается сразу же
                container.scope.launch { dao.delete(current) }
            },
            onDismiss = { deleting = false },
        )
    }
}

@Composable
private fun ClosedHeader(count: Int, expanded: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val rotation by animateFloatAsState(if (expanded) 180f else 0f, label = "arrow")
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(stringResource(R.string.note_closed_section, count), style = MaterialTheme.typography.titleMedium)
        Icon(painterResource(R.drawable.ic_expand), null, Modifier.rotate(rotation))
    }
}

@Composable
private fun NoteRow(
    item: NoteWithPhotos,
    onClick: () -> Unit,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val photos = LocalContext.current.container.photos
    val note = item.note
    val shape = rowShape(note.closed)
    val deleteLabel = stringResource(R.string.delete)
    val strike = if (note.closed) TextDecoration.LineThrough else null

    SwipeToDelete(shape, onDelete, modifier) {
        Surface(
            onClick = onClick,
            shape = shape,
            color = colors.surfaceContainer,
            modifier = Modifier.semantics {
                customActions = listOf(CustomAccessibilityAction(deleteLabel) { onDelete(); true })
            },
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CheckCircle(
                    checked = note.closed,
                    onChange = onToggle,
                    label = stringResource(if (note.closed) R.string.note_reopen else R.string.note_close),
                )
                Column(Modifier.weight(1f).padding(start = 4.dp, end = 8.dp)) {
                    Text(
                        text = note.title.ifBlank { stringResource(R.string.note_untitled) },
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (note.closed) colors.onSurfaceVariant else colors.onSurface,
                        textDecoration = strike,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (note.text.isNotBlank()) {
                        Text(
                            text = note.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant,
                            textDecoration = strike,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (item.photos.size > 1) {
                        Text(
                            text = pluralStringResource(R.plurals.photo_count, item.photos.size, item.photos.size),
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.onSurfaceVariant,
                        )
                    }
                }
                item.photos.firstOrNull()?.let { photo ->
                    Box(Modifier.padding(end = 4.dp)) {
                        AsyncImage(
                            model = photos.file(photo.file),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(56.dp).clip(RoundedCornerShape(14.dp)),
                        )
                    }
                }
            }
        }
    }
}
