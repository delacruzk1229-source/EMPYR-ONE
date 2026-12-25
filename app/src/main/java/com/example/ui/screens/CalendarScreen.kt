package com.example.ui.screens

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
    val epoch = event.startEpochMillis ?: return "${event.dateLabel} • ${event.timeLabel}"
    val tz = TimeZone.getTimeZone(viewerZoneId.ifBlank { TimeZone.getDefault().id })
    val fmt = SimpleDateFormat("MMM d, yyyy • h:mm a z", Locale.getDefault()).apply { timeZone = tz }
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
    var viewMode by remember { mutableStateOf("AGENDA") }
    var showZonePicker by remember { mutableStateOf(false) }

    val events = (eventsState as? UiState.Success)?.data.orEmpty()
    val birthdays = (birthdaysState as? UiState.Success)?.data.orEmpty().filter { !it.hidden }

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
                    Icon(Icons.Default.Public, contentDescription = "Change time zone", tint = EmpyrGoldBright)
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
                "AGENDA" to "Agenda",
                "UPCOMING" to "Upcoming",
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
                                EmpyrSurfaceCard {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Cake, contentDescription = null, tint = EmpyrGoldBright, modifier = Modifier.size(22.dp))
                                        Spacer(Modifier.width(12.dp))
                                        Column {
                                            Text(b.empyrScreenName, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = cs.onSurface)
                                            Text(birthdayLabel(b.month, b.day), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                else -> {
                    val displayed = if (viewMode == "UPCOMING") events.filter { it.status == "UPCOMING" } else events
                    if (displayed.isEmpty()) {
                        EmpyrEmptyState(
                            icon = Icons.Default.CalendarMonth,
                            title = "No Events on Calendar",
                            description = "Official EMPYR INTERNATIONAL events will appear here in your local time zone."
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(displayed, key = { it.id }) { event ->
                                EmpyrSurfaceCard(featured = event.status == "UPCOMING") {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            StatusPill(label = event.category, tone = StatusTone.GOLD)
                                            StatusPill(label = event.status, tone = if (event.status == "UPCOMING") StatusTone.SUCCESS else StatusTone.NEUTRAL)
                                        }
                                        Text(event.title, style = MaterialTheme.typography.titleMedium, color = cs.onSurface)
                                        Text(
                                            text = formatEventLocalTime(event, currentTimeZoneId),
                                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = EmpyrGoldBright
                                        )
                                        Text(
                                            text = event.onlinePlatform?.takeIf { it.isNotBlank() }?.let { "${event.location} • Online: $it" } ?: event.location,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = cs.onSurfaceVariant
                                        )
                                    }
                                }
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
