package com.example.firsttest.calendar

import android.Manifest
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.firsttest.R
import com.example.firsttest.container
import com.example.firsttest.data.Event
import com.example.firsttest.ui.CardShape
import com.example.firsttest.ui.CenteredColumn
import com.example.firsttest.ui.EmptyText
import com.example.firsttest.ui.HoursMinutes
import com.example.firsttest.ui.Russian
import com.example.firsttest.ui.ScreenTitle
import com.example.firsttest.ui.SectionTitle
import com.example.firsttest.ui.SwipeToDelete
import com.example.firsttest.ui.full
import com.example.firsttest.ui.screenPadding
import com.example.firsttest.ui.showUndo
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.launch

private val FirstMonth: YearMonth = YearMonth.of(2000, 1)
private const val MONTH_COUNT = 1200
private val DayHeight = 48.dp

private fun pageOf(date: LocalDate) = ChronoUnit.MONTHS.between(FirstMonth, YearMonth.from(date)).toInt()

/** Месяц с отметками и планы выбранного дня. [initialDay] приходит из уведомления или с главной. */
@Composable
fun CalendarScreen(initialDay: Long?) {
    val context = LocalContext.current
    val container = context.container
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val events by remember { container.events.all }.collectAsStateWithLifecycle(emptyList())
    val byDay = remember(events) { events.groupBy { it.day } }

    var selectedDay by rememberSaveable { mutableLongStateOf(initialDay ?: LocalDate.now().toEpochDay()) }
    val selected = LocalDate.ofEpochDay(selectedDay)
    val pager = rememberPagerState(pageOf(selected)) { MONTH_COUNT }
    var editing by remember { mutableStateOf<Event?>(null) }
    val deletedMessage = stringResource(R.string.event_deleted)
    val undo = stringResource(R.string.undo)

    // Уведомления могли включить или выключить в настройках, поэтому проверяем при каждом возвращении
    var notificationsOn by remember { mutableStateOf(true) }
    LifecycleResumeEffect(Unit) {
        notificationsOn = container.notifications.eventsEnabled()
        onPauseOrDispose {}
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        notificationsOn = container.notifications.eventsEnabled()
    }

    fun show(date: LocalDate) {
        selectedDay = date.toEpochDay()
        scope.launch { pager.animateScrollToPage(pageOf(date)) }
    }

    fun delete(event: Event) {
        scope.launch {
            container.events.delete(event)
            if (snackbar.showUndo(deletedMessage, undo)) container.events.save(event.copy(id = 0))
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            FloatingActionButton(onClick = { editing = newEvent(selected) }) {
                Icon(painterResource(R.drawable.ic_add), stringResource(R.string.event_new))
            }
        },
    ) { inner ->
        CenteredColumn { modifier ->
            LazyColumn(
                modifier = modifier,
                contentPadding = screenPadding(inner, bottom = 96),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item(key = "title") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ScreenTitle(stringResource(R.string.tab_calendar), Modifier.weight(1f))
                        TextButton(onClick = { show(LocalDate.now()) }) { Text(stringResource(R.string.today)) }
                    }
                }
                if (!notificationsOn && events.any { it.remindBefore != null && !it.reminded }) {
                    item(key = "notifications") {
                        NotificationsOff(
                            onEnable = {
                                context.startActivity(
                                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                )
                            },
                            modifier = Modifier.animateItem(),
                        )
                    }
                }
                item(key = "month") {
                    MonthCard(pager, selected, byDay, onSelect = { selectedDay = it.toEpochDay() })
                }
                item(key = "day") { SectionTitle(selected.full()) }
                val dayEvents = byDay[selectedDay].orEmpty()
                if (dayEvents.isEmpty()) {
                    item(key = "empty") { EmptyText(stringResource(R.string.day_empty), Modifier.animateItem()) }
                }
                items(dayEvents, key = { it.id }) { event ->
                    EventRow(event, { editing = event }, Modifier.animateItem(), onDelete = { delete(event) })
                }
            }
        }
    }

    editing?.let { event ->
        EventSheet(
            event = event,
            onSave = { changed ->
                editing = null
                show(changed.date)
                scope.launch { container.events.save(changed) }
                if (changed.remindBefore != null && !notificationsOn) {
                    permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            },
            onDelete = {
                editing = null
                delete(event)
            },
            onDismiss = { editing = null },
        )
    }
}

@Composable
private fun NotificationsOff(onEnable: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = colors.errorContainer,
        contentColor = colors.onErrorContainer,
    ) {
        Row(Modifier.padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.notifications_off),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onEnable) {
                Text(stringResource(R.string.notifications_enable), color = colors.onErrorContainer)
            }
        }
    }
}

@Composable
private fun MonthCard(
    pager: PagerState,
    selected: LocalDate,
    events: Map<Long, List<Event>>,
    onSelect: (LocalDate) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val month = FirstMonth.plusMonths(pager.currentPage.toLong())
    Surface(shape = CardShape, color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { scope.launch { pager.animateScrollToPage(pager.currentPage - 1) } }) {
                    Icon(
                        painterResource(R.drawable.ic_expand),
                        stringResource(R.string.month_previous),
                        Modifier.rotate(90f),
                    )
                }
                val name = month.month.getDisplayName(TextStyle.FULL_STANDALONE, Russian)
                Text(
                    text = "${name.replaceFirstChar { it.uppercase() }} ${month.year}",
                    style = MaterialTheme.typography.titleMedium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } }) {
                    Icon(
                        painterResource(R.drawable.ic_expand),
                        stringResource(R.string.month_next),
                        Modifier.rotate(-90f),
                    )
                }
            }
            Row(Modifier.padding(vertical = 4.dp).clearAndSetSemantics {}) {
                DayOfWeek.entries.forEach {
                    Text(
                        text = it.getDisplayName(TextStyle.SHORT, Russian),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            HorizontalPager(pager) { page ->
                MonthGrid(FirstMonth.plusMonths(page.toLong()), selected, events, onSelect)
            }
        }
    }
}

@Composable
private fun MonthGrid(
    month: YearMonth,
    selected: LocalDate,
    events: Map<Long, List<Event>>,
    onSelect: (LocalDate) -> Unit,
) {
    val today = LocalDate.now()
    val blanks = month.atDay(1).dayOfWeek.ordinal
    // Всегда шесть недель, чтобы высота не прыгала при листании
    Column(Modifier.height(DayHeight * 6)) {
        for (week in 0 until 6) {
            Row {
                for (weekday in 0 until 7) {
                    val number = week * 7 + weekday - blanks + 1
                    if (number in 1..month.lengthOfMonth()) {
                        val date = month.atDay(number)
                        DayCell(
                            date = date,
                            selected = date == selected,
                            today = date == today,
                            events = events[date.toEpochDay()]?.size ?: 0,
                            onClick = { onSelect(date) },
                            modifier = Modifier.weight(1f),
                        )
                    } else {
                        Spacer(Modifier.weight(1f).height(DayHeight))
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(
    date: LocalDate,
    selected: Boolean,
    today: Boolean,
    events: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val content = if (selected) colors.onPrimary else colors.onSurface
    val description = buildString {
        append(date.full())
        if (events > 0) append(", ").append(pluralStringResource(R.plurals.day_events, events, events))
    }
    Box(modifier.height(DayHeight), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(if (selected) colors.primary else Color.Transparent)
                .border(1.5.dp, if (today && !selected) colors.primary else Color.Transparent, CircleShape)
                .selectable(selected, onClick = onClick)
                .clearAndSetSemantics { contentDescription = description },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "${date.dayOfMonth}",
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (today) FontWeight.Bold else null,
                color = content,
            )
            Row(
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                repeat(events.coerceAtMost(3)) {
                    Spacer(Modifier.size(4.dp).background(if (selected) content else colors.tertiary, CircleShape))
                }
            }
        }
    }
}

/** Строка плана. Без [onDelete] смахнуть её нельзя. */
@Composable
fun EventRow(event: Event, onClick: () -> Unit, modifier: Modifier = Modifier, onDelete: (() -> Unit)? = null) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(20.dp)
    val deleteLabel = stringResource(R.string.delete)
    val remind = Reminder.entries.find { it.minutes == event.remindBefore && it != Reminder.None }
    val content = @Composable { contentModifier: Modifier ->
        Surface(
            onClick = onClick,
            shape = shape,
            color = colors.surfaceContainer,
            modifier = contentModifier.semantics {
                if (onDelete != null) {
                    customActions = listOf(CustomAccessibilityAction(deleteLabel) { onDelete(); true })
                }
            },
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    text = event.time.format(HoursMinutes),
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.primary,
                )
                Column(Modifier.weight(1f)) {
                    Text(event.title, style = MaterialTheme.typography.bodyLarge)
                    if (remind != null) {
                        Text(
                            text = stringResource(remind.label),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
    if (onDelete == null) content(modifier) else SwipeToDelete(shape, onDelete, modifier) { content(Modifier) }
}
