package com.example.firsttest.notes

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickMultipleVisualMedia
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.example.firsttest.R
import com.example.firsttest.container
import com.example.firsttest.data.NotePhoto
import com.example.firsttest.data.NoteWithPhotos
import com.example.firsttest.ui.CenteredColumn
import com.example.firsttest.ui.CheckCircle
import com.example.firsttest.ui.ConfirmDeleteDialog
import java.io.IOException
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private const val MAX_PHOTOS_AT_ONCE = 10

/** Одна заметка: текст сохраняется сам по мере ввода. */
@Composable
fun NoteScreen(noteId: Long, onBack: () -> Unit) {
    val dao = LocalContext.current.container.database.notes()
    val note by remember(noteId) { dao.note(noteId) }.collectAsStateWithLifecycle(null)
    note?.let { NoteEditor(it, onBack) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NoteEditor(item: NoteWithPhotos, onBack: () -> Unit) {
    val container = LocalContext.current.container
    val dao = container.database.notes()
    val note = item.note
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var title by rememberSaveable { mutableStateOf(note.title) }
    var text by rememberSaveable { mutableStateOf(note.text) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    var openPhoto by rememberSaveable { mutableStateOf<Int?>(null) }
    val photoError = stringResource(R.string.photo_error)
    val strike = if (note.closed) TextDecoration.LineThrough else null

    // Запись идёт в scope приложения: последние буквы не потеряются, если сразу выйти с экрана
    val saveLock = remember { Mutex() }
    var saved by remember { mutableStateOf(title to text) }
    LaunchedEffect(title, text) {
        if (saved != title to text) {
            saved = title to text
            container.scope.launch { saveLock.withLock { dao.updateText(note.id, title, text) } }
        }
    }

    val picker = rememberLauncherForActivityResult(PickMultipleVisualMedia(MAX_PHOTOS_AT_ONCE)) { uris ->
        container.scope.launch {
            var failed = false
            uris.forEach { uri ->
                try {
                    dao.insert(listOf(NotePhoto(noteId = note.id, file = container.photos.import(uri))))
                } catch (_: IOException) {
                    failed = true
                }
            }
            if (failed) scope.launch { snackbar.showSnackbar(photoError) }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back))
                    }
                },
                actions = {
                    IconButton(onClick = { picker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) }) {
                        Icon(painterResource(R.drawable.ic_photo), stringResource(R.string.photo_add))
                    }
                    IconButton(onClick = { deleting = true }) {
                        Icon(painterResource(R.drawable.ic_delete), stringResource(R.string.delete))
                    }
                    CheckCircle(
                        checked = note.closed,
                        onChange = { scope.launch { dao.setClosed(note.id, !note.closed) } },
                        label = stringResource(if (note.closed) R.string.note_reopen else R.string.note_close),
                    )
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { inner ->
        CenteredColumn { modifier ->
            Column(modifier.padding(inner).imePadding().verticalScroll(rememberScrollState())) {
                TextField(
                    value = title,
                    onValueChange = { title = it },
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = MaterialTheme.typography.headlineSmall.copy(textDecoration = strike),
                    placeholder = {
                        Text(stringResource(R.string.note_title), style = MaterialTheme.typography.headlineSmall)
                    },
                    colors = plainField(),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                )
                if (item.photos.isNotEmpty()) PhotoStrip(item.photos, onOpen = { openPhoto = it })
                TextField(
                    value = text,
                    onValueChange = { text = it },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 240.dp),
                    textStyle = MaterialTheme.typography.bodyLarge.copy(textDecoration = strike),
                    placeholder = { Text(stringResource(R.string.note_text)) },
                    colors = plainField(),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                )
            }
        }
    }

    openPhoto?.let { index ->
        PhotoViewer(
            photos = item.photos,
            initial = index,
            onDelete = { scope.launch { dao.delete(it) } },
            onDismiss = { openPhoto = null },
        )
    }
    if (deleting) {
        ConfirmDeleteDialog(
            title = stringResource(R.string.note_delete_title),
            text = stringResource(R.string.note_delete_text),
            onConfirm = {
                onBack()
                container.scope.launch { dao.delete(note) }
            },
            onDismiss = { deleting = false },
        )
    }
}

@Composable
private fun PhotoStrip(photos: List<NotePhoto>, onOpen: (Int) -> Unit) {
    val storage = LocalContext.current.container.photos
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        itemsIndexed(photos, key = { _, photo -> photo.id }) { index, photo ->
            AsyncImage(
                model = storage.file(photo.file),
                contentDescription = stringResource(R.string.photo_open, index + 1),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .animateItem()
                    .size(140.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .clickable { onOpen(index) },
            )
        }
    }
}

/** Фото на весь экран; листается свайпом. */
@Composable
private fun PhotoViewer(
    photos: List<NotePhoto>,
    initial: Int,
    onDelete: (NotePhoto) -> Unit,
    onDismiss: () -> Unit,
) {
    // Удалили последнее фото: показывать больше нечего
    if (photos.isEmpty()) {
        LaunchedEffect(Unit) { onDismiss() }
        return
    }
    val storage = LocalContext.current.container.photos
    val pager = rememberPagerState(initial.coerceIn(photos.indices)) { photos.size }
    val buttons = IconButtonDefaults.iconButtonColors(
        containerColor = Color.Black.copy(alpha = 0.5f), contentColor = Color.White
    )
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            HorizontalPager(pager, key = { photos.getOrNull(it)?.id ?: it }) { page ->
                AsyncImage(
                    model = photos.getOrNull(page)?.let { storage.file(it.file) },
                    contentDescription = stringResource(R.string.photo_open, page + 1),
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Box(Modifier.fillMaxWidth().safeDrawingPadding().padding(8.dp)) {
                IconButton(onDismiss, Modifier.align(Alignment.CenterStart), colors = buttons) {
                    Icon(painterResource(R.drawable.ic_close), stringResource(R.string.back))
                }
                IconButton(
                    onClick = { photos.getOrNull(pager.currentPage)?.let(onDelete) },
                    modifier = Modifier.align(Alignment.CenterEnd),
                    colors = buttons,
                ) {
                    Icon(painterResource(R.drawable.ic_delete), stringResource(R.string.photo_delete))
                }
            }
        }
    }
}

@Composable
private fun plainField(): TextFieldColors = TextFieldDefaults.colors(
    focusedContainerColor = Color.Transparent,
    unfocusedContainerColor = Color.Transparent,
    focusedIndicatorColor = Color.Transparent,
    unfocusedIndicatorColor = Color.Transparent,
)
