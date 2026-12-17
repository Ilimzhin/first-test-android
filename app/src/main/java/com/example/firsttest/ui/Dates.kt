package com.example.firsttest.ui

import android.content.Context
import com.example.firsttest.R
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/** Тексты приложения на русском, поэтому и даты тоже, независимо от языка системы. */
val Russian: Locale = Locale.forLanguageTag("ru")

private val DayMonth = DateTimeFormatter.ofPattern("d MMMM", Russian)
private val DayMonthYear = DateTimeFormatter.ofPattern("d MMMM yyyy", Russian)
private val WeekdayDayMonth = DateTimeFormatter.ofPattern("EEEE, d MMMM", Russian)
val HoursMinutes: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Russian)

/** «Четверг, 17 декабря» */
fun LocalDate.full(): String = format(WeekdayDayMonth).replaceFirstChar { it.uppercase() }

/** «17 декабря», а для другого года — «17 декабря 2027» */
fun LocalDate.short(): String = format(if (year == LocalDate.now().year) DayMonth else DayMonthYear)

/** «Сегодня», «Завтра» или дата */
fun LocalDate.relative(context: Context): String = when (this) {
    LocalDate.now() -> context.getString(R.string.today)
    LocalDate.now().plusDays(1) -> context.getString(R.string.tomorrow)
    else -> short()
}

/** «Завтра, 18 декабря, в 15:00» */
fun LocalDateTime.describe(context: Context): String {
    val date = toLocalDate()
    val relative = date.relative(context)
    val day = if (relative == date.short()) relative else "$relative, ${date.short()}"
    return context.getString(R.string.date_at_time, day, format(HoursMinutes))
}

/** Текущее время, обновляется в начале каждой минуты. */
fun minutes(): Flow<LocalDateTime> = flow {
    while (true) {
        val now = LocalDateTime.now()
        emit(now.truncatedTo(ChronoUnit.MINUTES))
        delay(Duration.between(now, now.truncatedTo(ChronoUnit.MINUTES).plusMinutes(1)).toMillis() + 1)
    }
}
