package com.example.ui.screens

import com.example.ui.theme.empyrGoldTextColor
import com.example.ui.theme.empyrPrimaryTextColor
import com.example.ui.theme.empyrIvoryTextColor
import com.example.ui.theme.empyrSecondaryTextColor

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.BirthdayRecord
import com.example.data.EmpyrEvent
import com.example.data.UiState
import com.example.ui.components.EmpyrEmptyState
import com.example.ui.components.EmpyrSurfaceCard
import com.example.ui.components.EmpyrTopBar
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.theme.EmpyrGoldBright
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private val commonTimeZones = listOf(
    "Asia/Manila",
    "Asia/Singapore",
    "Asia/Tokyo",
    "Asia/Kolkata",
    "Asia/Kathmandu",
    "Australia/Sydney",
    "Europe/London",
    "Europe/Paris",
    "Europe/Zurich",
    "America/New_York",
    "America/Chicago",
    "America/Los_Angeles",
    "UTC"
)

fun formatEventLocalTime(event: EmpyrEvent, viewerZoneId: String): String {
    val epoch = event.startEpochMillis ?: return "${formatEventDateLabel(event.dateLabel)} • ${event.timeLabel}"
    val tz = TimeZone.getTimeZone(viewerZoneId.ifBlank { TimeZone.getDefault().id })
    val fmt = SimpleDateFormat("MMMM d, yyyy • h:mm a z", Locale.getDefault()).apply { timeZone = tz }
    val localText = fmt.format(Date(epoch))
    val origin = event.originTimeZoneId?.takeIf { it.isNotBlank() && it != viewerZoneId }
    return if (origin != null) "$localText (Organizer: $origin)" else localText
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarScreen(
    eventsState: UiState<List<EmpyrEvent>>,
    birthdaysState: UiState<List<BirthdayRecord>>,
    currentTimeZoneId: String,
    reminderMinutes: Long,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    onSelectTimeZone: (String) -> Unit,
    onSelectReminderMinutes: (Long) -> Unit,
    onBack: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val today = remember(currentTimeZoneId) { todayKey(currentTimeZoneId) }
    var viewMode by remember { mutableStateOf("MONTH") }
    var displayedYear by remember(today) { mutableStateOf(today.year) }
    var displayedMonth by remember(today) { mutableStateOf(today.month) }
    var selectedDay by remember(today) { mutableStateOf(today) }
    var showZonePicker by remember { mutableStateOf(false) }

    val events = (eventsState as? UiState.Success)?.data.orEmpty()
    val birthdays = (birthdaysState as? UiState.Success)?.data.orEmpty().filter { !it.hidden }

    val eventsByDay = remember(events, currentTimeZoneId) {
        events.mapNotNull { ev -> eventDayKey(ev, currentTimeZoneId)?.let { it to ev } }
            .groupBy({ it.first }, { it.second })
    }
    val birthdaysByMonthDay = remember(birthdays) {
        birthdays.groupBy { it.month.toInt() to it.day.toInt() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(cs.background)
    ) {
        EmpyrTopBar(
            title = "Calendar",
            subtitle = "Local time: $currentTimeZoneId",
            onBack = onBack,
            trailing = {
                IconButton(onClick = { showZonePicker = true }) {
                    Icon(Icons.Default.Public, contentDescription = "Change time zone", tint = empyrGoldTextColor())
                }
            }
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                "MONTH" to "Month",
                "YEAR" to "Year",
                "DAY" to "Day",
                "BIRTHDAYS" to "Birthdays",
                "REMINDERS" to "Reminders"
            ).forEach { (id, label) ->
                FilterChip(
                    selected = viewMode == id,
                    onClick = { viewMode = id },
                    label = { Text(label) }
                )
            }
        }

        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.weight(1f)
        ) {
            when (viewMode) {
                "MONTH" -> {
                    val monthEventDays = eventsByDay.keys
                        .filter { it.year == displayedYear && it.month == displayedMonth }
                        .map { it.day }.toSet()
                    val monthBirthdayDays = birthdays
                        .filter { it.month.toInt() == displayedMonth }
                        .map { it.day.toInt() }.toSet()
                    val dayEvents = eventsByDay[selectedDay].orEmpty()
                    val dayBirthdays = birthdaysByMonthDay[selectedDay.month to selectedDay.day].orEmpty()

                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            CalendarNavBar(
                                title = monthTitle(displayedYear, displayedMonth),
                                jumpLabel = "TODAY",
                                onPrev = {
                                    val (y, m) = shiftMonth(displayedYear, displayedMonth, -1)
                                    displayedYear = y; displayedMonth = m
                                },
                                onNext = {
                                    val (y, m) = shiftMonth(displayedYear, displayedMonth, 1)
                                    displayedYear = y; displayedMonth = m
                                },
                                onJumpToday = {
                                    displayedYear = today.year
                                    displayedMonth = today.month
                                    selectedDay = today
                                }
                            )
                        }
                        item {
                            MonthCalendarGrid(
                                year = displayedYear,
                                month = displayedMonth,
                                today = today,
                                selected = selectedDay,
                                eventDays = monthEventDays,
                                birthdayDays = monthBirthdayDays,
                                onSelectDay = { key ->
                                    selectedDay = key
                                    displayedYear = key.year
                                    displayedMonth = key.month
                                }
                            )
                        }
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = fullDayTitle(selectedDay),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = empyrGoldTextColor()
                                )
                                TextButton(onClick = { viewMode = "DAY" }) {
                                    Text("Open Day View", color = empyrGoldTextColor())
                                }
                            }
                        }
                        if (dayEvents.isEmpty() && dayBirthdays.isEmpty()) {
                            item {
                                EmpyrSurfaceCard {
                                    Text(
                                        text = "No events or birthdays on this date.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = cs.onSurfaceVariant
                                    )
                                }
                            }
                        } else {
                            items(dayEvents, key = { "me_${it.id}" }) { event ->
                                CalendarEventCard(event, currentTimeZoneId)
                            }
                            items(dayBirthdays, key = { "mb_${it.userId}" }) { b ->
                                CalendarBirthdayCard(b)
                            }
                        }
                    }
                }
                "YEAR" -> {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            CalendarNavBar(
                                title = displayedYear.toString(),
                                jumpLabel = "THIS YEAR",
                                onPrev = { displayedYear -= 1 },
                                onNext = { displayedYear += 1 },
                                onJumpToday = {
                                    displayedYear = today.year
                                    displayedMonth = today.month
                                    selectedDay = today
                                }
                            )
                        }
                        items((1..12).chunked(2)) { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                pair.forEach { m ->
                                    val mEventDays = eventsByDay.keys
                                        .filter { it.year == displayedYear && it.month == m }
                                        .map { it.day }.toSet()
                                    val mEventCount = eventsByDay.entries
                                        .filter { it.key.year == displayedYear && it.key.month == m }
                                        .sumOf { it.value.size }
                                    val mBirthdayDays = birthdays
                                        .filter { it.month.toInt() == m }
                                        .map { it.day.toInt() }.toSet()
                                    MiniMonthCard(
                                        year = displayedYear,
                                        month = m,
                                        today = today,
                                        eventCount = mEventCount,
                                        birthdayCount = birthdays.count { it.month.toInt() == m },
                                        eventDays = mEventDays,
                                        birthdayDays = mBirthdayDays,
                                        onClick = {
                                            displayedMonth = m
                                            selectedDay = CalendarDayKey(displayedYear, m, 1)
                                            viewMode = "MONTH"
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
                "DAY" -> {
                    val dayEvents = eventsByDay[selectedDay].orEmpty()
                    val dayBirthdays = birthdaysByMonthDay[selectedDay.month to selectedDay.day].orEmpty()
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            CalendarNavBar(
                                title = fullDayTitle(selectedDay),
                                jumpLabel = "TODAY",
                                onPrev = {
                                    selectedDay = shiftDay(selectedDay, -1)
                                    displayedYear = selectedDay.year
                                    displayedMonth = selectedDay.month
                                },
                                onNext = {
                                    selectedDay = shiftDay(selectedDay, 1)
                                    displayedYear = selectedDay.year
                                    displayedMonth = selectedDay.month
                                },
                                onJumpToday = {
                                    selectedDay = today
                                    displayedYear = today.year
                                    displayedMonth = today.month
                                }
                            )
                        }
                        if (dayEvents.isEmpty() && dayBirthdays.isEmpty()) {
                            item {
                                EmpyrEmptyState(
                                    icon = Icons.Default.CalendarMonth,
                                    title = "Nothing Scheduled",
                                    description = "No official events or birthdays fall on ${fullDayTitle(selectedDay)}."
                                )
                            }
                        } else {
                            items(dayEvents, key = { "de_${it.id}" }) { event ->
                                CalendarEventCard(event, currentTimeZoneId)
                            }
                            items(dayBirthdays, key = { "db_${it.userId}" }) { b ->
                                CalendarBirthdayCard(b)
                            }
                        }
                    }
                }
                "REMINDERS" -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        EmpyrSurfaceCard {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Default Calendar Reminder", style = MaterialTheme.typography.titleMedium, color = cs.onSurface)
                                Text(
                                    "Choose when you prefer to be reminded before events.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSurfaceVariant
                                )
                                listOf(
                                    5L to "5 minutes before",
                                    15L to "15 minutes before",
                                    30L to "30 minutes before",
                                    60L to "1 hour before",
                                    1440L to "1 day before"
                                ).forEach { (mins, label) ->
                                    FilterChip(
                                        selected = reminderMinutes == mins,
                                        onClick = { onSelectReminderMinutes(mins) },
                                        label = { Text(label) },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }
                }
                "BIRTHDAYS" -> {
                    if (birthdays.isEmpty()) {
                        EmpyrEmptyState(
                            icon = Icons.Default.Cake,
                            title = "No Birthdays Scheduled",
                            description = "Member birthdays appear here respecting privacy settings."
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(birthdays.sortedBy { daysUntilBirthday(it.month, it.day, currentTimeZoneId) }, key = { it.userId }) { b ->
                                CalendarBirthdayCard(b)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showZonePicker) {
        val deviceZone = TimeZone.getDefault().id
        val zones = (listOf(deviceZone) + commonTimeZones).distinct()
        AlertDialog(
            onDismissRequest = { showZonePicker = false },
            title = { Text("Select Time Zone") },
            text = {
                LazyColumn(modifier = Modifier.height(320.dp)) {
                    items(zones) { zone ->
                        TextButton(
                            onClick = {
                                onSelectTimeZone(zone)
                                showZonePicker = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (zone == deviceZone) "$zone (Device Default)" else zone,
                                color = if (zone == currentTimeZoneId) EmpyrGoldBright else cs.onSurface
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showZonePicker = false }) { Text("Close") }
            }
        )
    }
}
