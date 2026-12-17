package com.example.firsttest.habits

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.firsttest.R
import com.example.firsttest.container
import com.example.firsttest.data.Habit
import com.example.firsttest.data.HabitCheck
import com.example.firsttest.data.HabitWithDays
import com.example.firsttest.data.habitsWithDays
import com.example.firsttest.ui.CardShape
import com.example.firsttest.ui.CenteredColumn
import com.example.firsttest.ui.CheckCircle
import com.example.firsttest.ui.ConfirmDeleteDialog
import com.example.firsttest.ui.EmptyText
import com.example.firsttest.ui.QuickAddBar
import com.example.firsttest.ui.Russian
import com.example.firsttest.ui.ScreenTitle
import com.example.firsttest.ui.WavyProgress
import com.example.firsttest.ui.full
import com.example.firsttest.ui.minutes
import com.example.firsttest.ui.rememberAnimationClock
import com.example.firsttest.ui.screenPadding
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.TextStyle
import kotlinx.coroutines.launch

/** Привычки с отметками за последние семь дней и сериями. */
@Composable
fun HabitsScreen() {
    val dao = LocalContext.current.container.database.habits()
    val scope = rememberCoroutineScope()
    val clock = rememberAnimationClock()
    val habits by remember { dao.habitsWithDays() }.collectAsStateWithLifecycle(null)
    val now by remember { minutes() }.collectAsStateWithLifecycle(LocalDateTime.now())
    val today = now.toLocalDate()
    var deleting by remember { mutableStateOf<Habit?>(null) }

    val total = habits?.size ?: 0
    val done = habits.orEmpty().count { today.toEpochDay() in it.days }
    val progress = animateFloatAsState(if (total == 0) 0f else done.toFloat() / total, label = "habits")

    Scaffold(
        bottomBar = {
            QuickAddBar(stringResource(R.string.habit_hint)) { scope.launch { dao.insert(Habit(name = it)) } }
        },
    ) { inner ->
        CenteredColumn { modifier ->
            LazyColumn(
                modifier = modifier,
                contentPadding = screenPadding(inner, bottom = 8),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item(key = "title") { ScreenTitle(stringResource(R.string.tab_habits)) }
                if (total > 0) {
                    item(key = "progress") {
                        Column(Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
                            Text(
                                text = stringResource(R.string.habits_progress, done, total),
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(bottom = 12.dp),
                            )
                            WavyProgress(
                                clock = clock,
                                progress = { progress.value },
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                modifier = Modifier.fillMaxWidth().height(16.dp),
                            )
                        }
                    }
                }
                if (habits?.isEmpty() == true) {
                    item(key = "empty") { EmptyText(stringResource(R.string.habits_empty), Modifier.animateItem()) }
                }
                items(habits.orEmpty(), key = { it.habit.id }) { item ->
                    HabitCard(
                        item = item,
                        today = today,
                        onToggle = { day ->
                            val check = HabitCheck(item.habit.id, day)
                            scope.launch { if (day in item.days) dao.delete(check) else dao.insert(check) }
                        },
                        onDelete = { deleting = item.habit },
                        modifier = Modifier.animateItem(),
                    )
                }
            }
        }
    }

    deleting?.let { habit ->
        ConfirmDeleteDialog(
            title = stringResource(R.string.habit_delete_title, habit.name),
            text = stringResource(R.string.habit_delete_text),
            onConfirm = { scope.launch { dao.delete(habit) } },
            onDismiss = { deleting = null },
        )
    }
}

@Composable
private fun HabitCard(
    item: HabitWithDays,
    today: LocalDate,
    onToggle: (Long) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val streak = item.streak(today.toEpochDay())
    Surface(modifier, shape = CardShape, color = colors.surfaceContainer) {
        Column(Modifier.padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(start = 8.dp)) {
                    Text(item.habit.name, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = if (streak == 0) stringResource(R.string.habit_no_streak)
                        else pluralStringResource(R.plurals.habit_streak, streak, streak),
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (streak == 0) colors.onSurfaceVariant else colors.tertiary,
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        painterResource(R.drawable.ic_delete),
                        stringResource(R.string.delete),
                        tint = colors.onSurfaceVariant,
                    )
                }
            }
            Row(Modifier.padding(top = 8.dp)) {
                for (offset in 6 downTo 0) {
                    val date = today.minusDays(offset.toLong())
                    val day = date.toEpochDay()
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = date.dayOfWeek.getDisplayName(TextStyle.SHORT, Russian),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (offset == 0) colors.primary else colors.onSurfaceVariant,
                        )
                        CheckCircle(day in item.days, { onToggle(day) }, "${item.habit.name}, ${date.full()}")
                    }
                }
            }
        }
    }
}
