package com.example.firsttest.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.example.firsttest.R
import com.example.firsttest.auth.User
import com.example.firsttest.calendar.CalendarScreen
import com.example.firsttest.focus.FocusScreen
import com.example.firsttest.habits.HabitsScreen
import com.example.firsttest.home.HomeScreen
import com.example.firsttest.notes.GroupScreen
import com.example.firsttest.notes.NoteScreen
import com.example.firsttest.notes.NotesScreen
import kotlinx.serialization.Serializable

@Serializable
sealed interface Route : NavKey {
    @Serializable data object Home : Route
    @Serializable data object Notes : Route
    @Serializable data class Group(val id: Long) : Route
    @Serializable data class Note(val id: Long) : Route
    @Serializable data class Calendar(val day: Long? = null) : Route
    @Serializable data object Habits : Route
    @Serializable data object Focus : Route
}

private enum class Tab(val start: Route, @param:StringRes val label: Int, @param:DrawableRes val icon: Int) {
    Home(Route.Home, R.string.tab_home, R.drawable.ic_home),
    Notes(Route.Notes, R.string.tab_notes, R.drawable.ic_notes),
    Calendar(Route.Calendar(), R.string.tab_calendar, R.drawable.ic_calendar),
    Habits(Route.Habits, R.string.tab_habits, R.drawable.ic_habits),
    Focus(Route.Focus, R.string.tab_focus, R.drawable.ic_focus);

    companion object {
        fun of(route: NavKey?) = when (route) {
            Route.Notes, is Route.Group, is Route.Note -> Notes
            is Route.Calendar -> Calendar
            Route.Habits -> Habits
            Route.Focus -> Focus
            else -> Home
        }
    }
}

/** «Назад» из любого модуля ведёт на главную, поэтому в стеке всегда лежит она и не больше одного модуля. */
private fun NavBackStack<NavKey>.openModule(route: Route) {
    while (size > 1) removeAt(lastIndex)
    if (route != Route.Home) add(route)
}

private fun NavBackStack<NavKey>.back() {
    if (size > 1) removeAt(lastIndex)
}

/** Нижнее меню и все экраны. [openDay] — день из нажатого уведомления. */
@Composable
fun MainScreen(user: User, onSignOut: (() -> Unit)?, openDay: Long? = null, onDayOpened: () -> Unit = {}) {
    val backStack = rememberNavBackStack(Route.Home)

    LaunchedEffect(openDay) {
        if (openDay != null) {
            backStack.openModule(Route.Calendar(openDay))
            onDayOpened()
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            NavigationBar {
                val current = Tab.of(backStack.lastOrNull())
                Tab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = tab == current,
                        onClick = { if (backStack.last() != tab.start) backStack.openModule(tab.start) },
                        icon = { Icon(painterResource(tab.icon), null) },
                        label = { Text(stringResource(tab.label), maxLines = 1, softWrap = false) },
                    )
                }
            }
        },
    ) { inner ->
        val bottom = PaddingValues(bottom = inner.calculateBottomPadding())
        Box(Modifier.padding(bottom).consumeWindowInsets(bottom)) {
            NavDisplay(
                backStack = backStack,
                onBack = { backStack.back() },
                entryProvider = entryProvider {
                    entry<Route.Home> { HomeScreen(user, onSignOut, onOpen = { backStack.openModule(it) }) }
                    entry<Route.Notes> { NotesScreen(onOpenGroup = { backStack.add(Route.Group(it)) }) }
                    entry<Route.Group> { route ->
                        GroupScreen(route.id, { backStack.add(Route.Note(it)) }, { backStack.back() })
                    }
                    entry<Route.Note> { route -> NoteScreen(route.id, onBack = { backStack.back() }) }
                    entry<Route.Calendar> { route -> CalendarScreen(route.day) }
                    entry<Route.Habits> { HabitsScreen() }
                    entry<Route.Focus> { FocusScreen() }
                },
            )
        }
    }
}
