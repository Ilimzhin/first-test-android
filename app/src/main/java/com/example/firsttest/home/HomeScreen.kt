package com.example.firsttest.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.firsttest.R
import com.example.firsttest.auth.User
import com.example.firsttest.calendar.EventRow
import com.example.firsttest.container
import com.example.firsttest.data.Event
import com.example.firsttest.data.habitsWithDays
import com.example.firsttest.focus.FocusButton
import com.example.firsttest.focus.clockText
import com.example.firsttest.ui.CardShape
import com.example.firsttest.ui.CenteredColumn
import com.example.firsttest.ui.HoursMinutes
import com.example.firsttest.ui.Route
import com.example.firsttest.ui.ScreenTitle
import com.example.firsttest.ui.SectionTitle
import com.example.firsttest.ui.accentContainer
import com.example.firsttest.ui.flowingBackground
import com.example.firsttest.ui.full
import com.example.firsttest.ui.minutes
import com.example.firsttest.ui.relative
import com.example.firsttest.ui.rememberAnimationClock
import com.example.firsttest.ui.screenPadding
import java.time.LocalDateTime

/** Сводка дня: каждая карточка ведёт в свой модуль. */
@Composable
fun HomeScreen(user: User, onSignOut: (() -> Unit)?, onOpen: (Route) -> Unit) {
    val container = LocalContext.current.container
    val database = container.database
    val now by remember { minutes() }.collectAsStateWithLifecycle(LocalDateTime.now())
    val today = now.toLocalDate().toEpochDay()
    val events by remember(today) { container.events.since(today) }.collectAsStateWithLifecycle(null)
    val groups by remember { database.notes().groups() }.collectAsStateWithLifecycle(emptyList())
    val habits by remember { database.habits().habitsWithDays() }.collectAsStateWithLifecycle(emptyList())

    val next = events?.firstOrNull { !it.start.isBefore(now) }
    // Ближайший план уже показан крупно, повторять его в списке незачем
    val laterToday = events.orEmpty().filter { it.day == today && it.start.isAfter(now) && it != next }
    val openNotes = groups.sumOf { it.open }

    Scaffold { inner ->
        CenteredColumn { modifier ->
            LazyColumn(
                modifier = modifier,
                contentPadding = screenPadding(inner),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item(key = "header") { Header(now, user, onSignOut) }
                item(key = "next") {
                    // Пока база читается, не мигаем надписью «планов нет»
                    if (events != null) NextEvent(next) { onOpen(Route.Calendar(next?.day)) }
                    else Spacer(Modifier.height(200.dp))
                }
                item(key = "modules") {
                    Row(Modifier.height(IntrinsicSize.Max), Arrangement.spacedBy(8.dp)) {
                        ModuleTile(
                            icon = R.drawable.ic_notes,
                            title = stringResource(R.string.tab_notes),
                            value = "$openNotes",
                            caption = if (groups.isEmpty()) stringResource(R.string.home_notes_empty)
                            else pluralStringResource(R.plurals.home_groups, groups.size, groups.size),
                            onClick = { onOpen(Route.Notes) },
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        )
                        ModuleTile(
                            icon = R.drawable.ic_habits,
                            title = stringResource(R.string.tab_habits),
                            value = "${habits.count { today in it.days }}",
                            caption = if (habits.isEmpty()) stringResource(R.string.home_habits_empty)
                            else stringResource(R.string.home_habits_done, habits.size),
                            onClick = { onOpen(Route.Habits) },
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        )
                    }
                }
                item(key = "focus") { FocusCard(onClick = { onOpen(Route.Focus) }) }
                if (laterToday.isNotEmpty()) {
                    item(key = "today") { SectionTitle(stringResource(R.string.home_today)) }
                    items(laterToday, key = { it.id }) { event ->
                        EventRow(event, { onOpen(Route.Calendar(event.day)) }, Modifier.animateItem())
                    }
                }
            }
        }
    }
}

@Composable
private fun Header(now: LocalDateTime, user: User, onSignOut: (() -> Unit)?) {
    val greeting = when (now.hour) {
        in 5..11 -> R.string.greeting_morning
        in 12..17 -> R.string.greeting_day
        in 18..22 -> R.string.greeting_evening
        else -> R.string.greeting_night
    }
    Row(Modifier.padding(bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                text = now.toLocalDate().full(),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
            ScreenTitle(stringResource(greeting))
        }
        AccountButton(user, onSignOut, Modifier.padding(end = 8.dp))
    }
}

@Composable
private fun NextEvent(event: Event?, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val content = colors.onPrimaryContainer
    val clock = rememberAnimationClock()
    Column(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 200.dp)
            .clip(CardShape)
            .flowingBackground(clock, colors.primaryContainer, colors.accentContainer, colors.secondaryContainer)
            .clickable(onClick = onClick)
            .padding(24.dp)
    ) {
        Text(
            text = stringResource(if (event == null) R.string.tab_calendar else R.string.home_next_event),
            style = MaterialTheme.typography.titleMedium,
            color = content,
        )
        Spacer(Modifier.height(24.dp))
        if (event == null) {
            Text(
                text = stringResource(R.string.home_no_events),
                style = MaterialTheme.typography.headlineSmall,
                color = content,
            )
            Text(
                text = stringResource(R.string.home_no_events_hint),
                style = MaterialTheme.typography.bodyLarge,
                color = content,
                modifier = Modifier.padding(top = 4.dp),
            )
        } else {
            Row {
                Text(
                    text = event.time.format(HoursMinutes),
                    style = MaterialTheme.typography.displayLarge,
                    color = content,
                    modifier = Modifier.alignByBaseline(),
                )
                Text(
                    text = event.date.relative(LocalContext.current).lowercase(),
                    style = MaterialTheme.typography.titleLarge,
                    color = content,
                    modifier = Modifier.padding(start = 12.dp).alignByBaseline(),
                )
            }
            Text(
                text = event.title,
                style = MaterialTheme.typography.titleLarge,
                color = content,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ModuleTile(
    icon: Int,
    title: String,
    value: String,
    caption: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Surface(onClick, modifier, shape = CardShape, color = colors.surfaceContainerHigh) {
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(painterResource(icon), null, Modifier.size(20.dp), tint = colors.primary)
                Text(title, style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(16.dp))
            Text(value, style = MaterialTheme.typography.displaySmall)
            Text(caption, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
        }
    }
}

@Composable
private fun FocusCard(onClick: () -> Unit) {
    val state by LocalContext.current.container.focusTimer.state.collectAsStateWithLifecycle()
    val colors = MaterialTheme.colorScheme
    val content = if (state.running) colors.onPrimary else colors.onSurface
    Surface(
        onClick = onClick,
        shape = CardShape,
        color = if (state.running) colors.primary else colors.surfaceContainerHigh,
        contentColor = content,
    ) {
        Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        painterResource(R.drawable.ic_focus),
                        null,
                        Modifier.size(20.dp),
                        tint = if (state.running) content else colors.primary,
                    )
                    Text(stringResource(R.string.tab_focus), style = MaterialTheme.typography.titleMedium)
                }
                Text(
                    text = state.clockText(),
                    style = MaterialTheme.typography.displaySmall.copy(fontFeatureSettings = "tnum"),
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            FocusButton(
                state = state,
                size = 56.dp,
                colors = if (state.running) {
                    IconButtonDefaults.filledIconButtonColors(colors.onPrimary, colors.primary)
                } else {
                    IconButtonDefaults.filledIconButtonColors()
                },
            )
        }
    }
}

@Composable
private fun AccountButton(user: User, onSignOut: (() -> Unit)?, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    var expanded by remember { mutableStateOf(false) }
    val label = stringResource(R.string.account_menu)
    Box(modifier) {
        FilledIconButton(
            onClick = { expanded = true },
            modifier = Modifier.size(48.dp).semantics { contentDescription = label },
            colors = IconButtonDefaults.filledIconButtonColors(colors.primaryContainer, colors.onPrimaryContainer),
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
