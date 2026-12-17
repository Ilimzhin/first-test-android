package com.example.firsttest.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.firsttest.R
import com.example.firsttest.auth.User
import com.example.firsttest.ui.theme.FirstTestTheme
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val ContentMaxWidth = 600.dp

@Composable
fun HomeScreen(
    user: User,
    onSignOut: (() -> Unit)?,
    modifier: Modifier = Modifier,
    state: HomeState = rememberHomeState(),
) {
    val clock = rememberAnimationClock()
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val deletedMessage = stringResource(R.string.task_deleted)
    val undoLabel = stringResource(R.string.task_undo)

    LaunchedEffect(state.focusRunning) {
        while (state.focusRunning) {
            if (state.tickFocus()) haptics.performHapticFeedback(HapticFeedbackType.Confirm)
            delay(200)
        }
    }

    fun delete(task: Task) {
        val index = state.removeTask(task.id)
        if (index < 0) return
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val result = snackbar.showSnackbar(deletedMessage, undoLabel, duration = SnackbarDuration.Short)
            if (result == SnackbarResult.ActionPerformed) state.restoreTask(task, index)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            AddTaskBar(
                onAdd = {
                    state.addTask(it)
                    haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                },
                maxWidth = ContentMaxWidth,
            )
        },
    ) { innerPadding ->
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                modifier = Modifier.widthIn(max = ContentMaxWidth).fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = innerPadding.calculateTopPadding() + 16.dp,
                    bottom = innerPadding.calculateBottomPadding() + 8.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item(key = "header") {
                    Header(user, onSignOut, Modifier.padding(start = 8.dp, end = 8.dp, bottom = 12.dp))
                }
                item(key = "progress") {
                    ProgressCard(clock, state.doneCount, state.tasks.size, state.progress)
                }
                item(key = "tiles") {
                    Row(
                        modifier = Modifier.height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FocusTile(
                            millisLeft = state.focusLeft,
                            running = state.focusRunning,
                            onToggle = state::toggleFocus,
                            onReset = state::resetFocus,
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        )
                        WaterTile(
                            clock = clock,
                            glasses = state.water,
                            onChange = state::changeWater,
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        )
                    }
                }
                item(key = "tasks-title") {
                    Text(
                        text = stringResource(R.string.tasks_title),
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier
                            .padding(start = 8.dp, top = 20.dp, bottom = 4.dp)
                            .semantics { heading() },
                    )
                }
                if (state.tasks.isEmpty()) {
                    item(key = "tasks-empty") {
                        Text(
                            text = stringResource(R.string.tasks_empty),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp).animateItem(),
                        )
                    }
                }
                items(state.tasks, key = { it.id }) { task ->
                    TaskRow(
                        task = task,
                        onToggle = {
                            haptics.performHapticFeedback(
                                if (task.done) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn
                            )
                            state.toggleTask(task.id)
                        },
                        onDelete = { delete(task) },
                        modifier = Modifier.animateItem(),
                    )
                }
            }
        }
    }
}

@Composable
private fun Header(user: User, onSignOut: (() -> Unit)?, modifier: Modifier = Modifier) {
    val now by produceState(LocalDateTime.now()) {
        while (true) {
            delay(30_000)
            value = LocalDateTime.now()
        }
    }
    val greeting = when (now.hour) {
        in 5..11 -> R.string.greeting_morning
        in 12..17 -> R.string.greeting_day
        in 18..22 -> R.string.greeting_evening
        else -> R.string.greeting_night
    }
    // Тексты экрана на русском, поэтому и дата тоже, независимо от языка системы.
    val formatter = remember { DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.forLanguageTag("ru")) }
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                text = now.format(formatter).replaceFirstChar { it.uppercase() },
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(greeting),
                style = MaterialTheme.typography.displaySmall,
                modifier = Modifier.semantics { heading() },
            )
        }
        AccountButton(user, onSignOut)
    }
}

@Preview
@Composable
private fun HomeScreenPreview() {
    FirstTestTheme {
        HomeScreen(
            user = User(1, "anna@example.com", "Анна"),
            onSignOut = {},
            state = remember {
                HomeState(
                    tasks = listOf(
                        Task(1, "Прогулка 30 минут"),
                        Task(2, "Прочитать 20 страниц"),
                        Task(3, "Разобрать почту", done = true),
                    ),
                    water = 3,
                )
            },
        )
    }
}
