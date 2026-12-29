package com.example.ui.screens

import com.example.ui.theme.empyrGoldTextColor
import com.example.ui.theme.empyrPrimaryTextColor
import com.example.ui.theme.empyrIvoryTextColor
import com.example.ui.theme.empyrSecondaryTextColor

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.BirthdayRecord
import com.example.data.OFFICIAL_STARSHIP_NAME
import com.example.data.UiState
import com.example.ui.components.EmpyrEmptyState
import com.example.ui.components.EmpyrSurfaceCard
import com.example.ui.components.EmpyrTopBar
import com.example.ui.components.MemberAvatarBadge
import com.example.ui.components.MetallicGoldButton
import com.example.ui.components.OutlinedGoldButton
import com.example.ui.theme.EmpyrGoldBright
import com.example.ui.theme.InterFontFamily
import java.util.Calendar
import java.util.TimeZone

private val monthNames = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

fun birthdayLabel(month: Long, day: Long): String {
    val m = month.toInt().coerceIn(1, 12)
    return "${monthNames[m - 1]} $day"
}

fun daysUntilBirthday(month: Long, day: Long, timeZoneId: String): Int {
    val tz = TimeZone.getTimeZone(timeZoneId.ifBlank { TimeZone.getDefault().id })
    val now = Calendar.getInstance(tz)
    val todayYear = now.get(Calendar.YEAR)
    val todayStart = Calendar.getInstance(tz).apply {
        set(todayYear, now.get(Calendar.MONTH), now.get(Calendar.DAY_OF_MONTH), 0, 0, 0)
        set(Calendar.MILLISECOND, 0)
    }
    fun buildTarget(year: Int): Calendar {
        val m = (month.toInt() - 1).coerceIn(0, 11)
        val cal = Calendar.getInstance(tz).apply {
            set(year, m, 1, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        cal.set(Calendar.DAY_OF_MONTH, day.toInt().coerceIn(1, maxDay))
        return cal
    }
    var target = buildTarget(todayYear)
    if (target.before(todayStart)) {
        target = buildTarget(todayYear + 1)
    }
    val diffMs = target.timeInMillis - todayStart.timeInMillis
    return ((diffMs + 43_200_000L) / 86_400_000L).toInt()
}

@Composable
fun BirthdayPopupOverlay(
    celebrants: List<BirthdayRecord>,
    allPublicBirthdays: List<BirthdayRecord>,
    timeZoneId: String,
    onSendWish: (BirthdayRecord, String) -> Unit,
    onViewAllBirthdays: () -> Unit,
    onContinue: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    var wishTarget by remember { mutableStateOf<BirthdayRecord?>(null) }
    var showAllBirthdays by remember { mutableStateOf(false) }
    var wishDrafts by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    val defaultWish = "Wishing you a wonderful birthday from EMPYR INTERNATIONAL!"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(cs.background)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(Icons.Default.Cake, contentDescription = "Birthday celebration", tint = empyrGoldTextColor(), modifier = Modifier.size(48.dp))
        Spacer(Modifier.height(12.dp))
        Text(
            text = if (celebrants.size == 1) "Happy Birthday!" else "Today's Birthdays!",
            style = MaterialTheme.typography.headlineLarge.copy(fontFamily = InterFontFamily, fontWeight = FontWeight.Bold),
            color = empyrGoldTextColor(),
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Celebrate our EMPYR INTERNATIONAL member${if (celebrants.size > 1) "s" else ""} today.",
            style = MaterialTheme.typography.bodyMedium,
            color = cs.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(20.dp))

        celebrants.take(3).forEach { person ->
            EmpyrSurfaceCard(featured = true, modifier = Modifier.padding(vertical = 6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        MemberAvatarBadge(initials = person.avatarInitials, size = 46.dp, highlightGold = true, photoData = person.photoData)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = person.empyrScreenName,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = cs.onSurface
                            )
                            Text(
                                text = OFFICIAL_STARSHIP_NAME,
                                style = MaterialTheme.typography.labelSmall,
                                color = empyrGoldTextColor()
                            )
                        }
                    }
                    TextButton(onClick = { wishTarget = person }) {
                        Icon(Icons.Default.Send, contentDescription = "Send wishes", tint = empyrGoldTextColor(), modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Send Wish", color = empyrGoldTextColor())
                    }
                }
            }
        }

        Spacer(Modifier.height(20.dp))
        MetallicGoldButton(text = "Continue", onClick = onContinue, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(10.dp))
        OutlinedGoldButton(
            text = "View All Birthdays",
            onClick = {
                showAllBirthdays = true
                onViewAllBirthdays()
            },
            modifier = Modifier.fillMaxWidth()
        )
    }


    if (showAllBirthdays) {
        val publicList = remember(allPublicBirthdays, timeZoneId) {
            allPublicBirthdays
                .filter { !it.hidden }
                .sortedBy { daysUntilBirthday(it.month, it.day, timeZoneId) }
        }
        AlertDialog(
            onDismissRequest = { showAllBirthdays = false },
            title = {
                Text(
                    "All Public Birthdays",
                    color = empyrGoldTextColor(),
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                if (publicList.isEmpty()) {
                    Text("No public birthdays are available yet.")
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 520.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(publicList, key = { it.id.ifBlank { "${it.empyrScreenName}-${it.month}-${it.day}" } }) { person ->
                            EmpyrSurfaceCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    MemberAvatarBadge(
                                        initials = person.avatarInitials,
                                        size = 42.dp,
                                        photoData = person.photoData
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            person.empyrScreenName,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            birthdayLabel(person.month, person.day),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = when (val days = daysUntilBirthday(person.month, person.day, timeZoneId)) {
                                            0 -> "Today"
                                            1 -> "Tomorrow"
                                            else -> "In $days days"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = empyrGoldTextColor()
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAllBirthdays = false }) {
                    Text("Close", color = empyrGoldTextColor())
                }
            }
        )
    }

    wishTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { wishTarget = null },
            title = { Text("Send Birthday Wishes to ${target.empyrScreenName}") },
            text = {
                OutlinedTextField(
                    value = wishDrafts[target.userId] ?: defaultWish,
                    onValueChange = { wishDrafts = wishDrafts + (target.userId to it) },
                    label = { Text("Message") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onSendWish(target, wishDrafts[target.userId] ?: defaultWish)
                    wishTarget = null
                }) { Text("Send", color = empyrGoldTextColor()) }
            },
            dismissButton = {
                TextButton(onClick = { wishTarget = null }) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BirthdayCenterScreen(
    birthdaysState: UiState<List<BirthdayRecord>>,
    timeZoneId: String,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    onSendWish: (BirthdayRecord, String) -> Unit,
    onBack: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    var tab by remember { mutableStateOf("UPCOMING") }
    var wishTarget by remember { mutableStateOf<BirthdayRecord?>(null) }
    var wishDrafts by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    val defaultWish = "Happy Birthday from EMPYR INTERNATIONAL!"

    val all = (birthdaysState as? UiState.Success)?.data.orEmpty()
        .filter { !it.hidden }
        .sortedBy { daysUntilBirthday(it.month, it.day, timeZoneId) }

    val filtered = when (tab) {
        "TODAY" -> all.filter { daysUntilBirthday(it.month, it.day, timeZoneId) == 0 }
        "TOMORROW" -> all.filter { daysUntilBirthday(it.month, it.day, timeZoneId) == 1 }
        "WEEK" -> all.filter { daysUntilBirthday(it.month, it.day, timeZoneId) in 0..7 }
        else -> all
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(cs.background)
    ) {
        EmpyrTopBar(
            title = "Birthday Center",
            subtitle = "Time zone: $timeZoneId",
            onBack = onBack
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("TODAY" to "Today", "TOMORROW" to "Tomorrow", "WEEK" to "This Week", "UPCOMING" to "Upcoming").forEach { (id, label) ->
                FilterChip(
                    selected = tab == id,
                    onClick = { tab = id },
                    label = { Text(label) }
                )
            }
        }

        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.weight(1f)
        ) {
            if (filtered.isEmpty()) {
                EmpyrEmptyState(
                    icon = Icons.Default.Cake,
                    title = "No Birthdays Listed",
                    description = "Members who share their birthday appear here without their birth year."
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(filtered, key = { it.userId }) { b ->
                        val days = daysUntilBirthday(b.month, b.day, timeZoneId)
                        val whenLabel = when (days) {
                            0 -> "Today"
                            1 -> "Tomorrow"
                            else -> "In $days days"
                        }
                        EmpyrSurfaceCard(featured = days == 0) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    MemberAvatarBadge(initials = b.avatarInitials, size = 44.dp, highlightGold = days == 0, photoData = b.photoData)
                                    Spacer(Modifier.width(12.dp))
                                    Column {
                                        Text(b.empyrScreenName, style = MaterialTheme.typography.titleMedium, color = cs.onSurface)
                                        Text(
                                            text = "${birthdayLabel(b.month, b.day)} • $whenLabel",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (days == 0) EmpyrGoldBright else cs.onSurfaceVariant
                                        )
                                    }
                                }
                                TextButton(onClick = { wishTarget = b }) {
                                    Text("Send Wish", color = empyrGoldTextColor())
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    wishTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { wishTarget = null },
            title = { Text("Send Birthday Wishes") },
            text = {
                OutlinedTextField(
                    value = wishDrafts[target.userId] ?: defaultWish,
                    onValueChange = { wishDrafts = wishDrafts + (target.userId to it) },
                    label = { Text("Message for ${target.empyrScreenName}") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onSendWish(target, wishDrafts[target.userId] ?: defaultWish)
                    wishTarget = null
                }) { Text("Send", color = empyrGoldTextColor()) }
            },
            dismissButton = {
                TextButton(onClick = { wishTarget = null }) { Text("Cancel") }
            }
        )
    }
}
