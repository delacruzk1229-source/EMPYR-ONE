package com.example.ui.screens

import com.example.ui.theme.empyrGoldTextColor
import com.example.ui.theme.empyrPrimaryTextColor
import com.example.ui.theme.empyrIvoryTextColor
import com.example.ui.theme.empyrSecondaryTextColor
import com.example.ui.theme.empyrBaseGoldTextColor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.BirthdayRecord
import com.example.data.EmpyrEvent
import com.example.ui.components.EmpyrSurfaceCard
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.theme.CinzelFontFamily
import com.example.ui.theme.EmpyrSuccess
import com.example.ui.theme.EmpyrGold
import com.example.ui.theme.EmpyrGoldBright
import com.example.ui.theme.EmpyrObsidian
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class CalendarDayKey(val year: Int, val month: Int, val day: Int) // month is 1..12

fun todayKey(zoneId: String): CalendarDayKey {
    val cal = Calendar.getInstance(TimeZone.getTimeZone(zoneId.ifBlank { TimeZone.getDefault().id }))
    return CalendarDayKey(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH))
}

fun daysInMonth(year: Int, month1To12: Int): Int {
    val cal = Calendar.getInstance().apply {
        clear()
        set(Calendar.YEAR, year)
        set(Calendar.MONTH, month1To12 - 1)
        set(Calendar.DAY_OF_MONTH, 1)
    }
    return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
}

fun firstDayOfWeekOffset(year: Int, month1To12: Int): Int {
    val cal = Calendar.getInstance().apply {
        clear()
        set(Calendar.YEAR, year)
        set(Calendar.MONTH, month1To12 - 1)
        set(Calendar.DAY_OF_MONTH, 1)
    }
    return cal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY // 0 = Sun .. 6 = Sat
}

fun monthTitle(year: Int, month1To12: Int): String {
    val cal = Calendar.getInstance().apply {
        clear()
        set(Calendar.YEAR, year)
        set(Calendar.MONTH, month1To12 - 1)
        set(Calendar.DAY_OF_MONTH, 1)
    }
    return SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(cal.time)
}

fun shortMonthName(month1To12: Int): String {
    val cal = Calendar.getInstance().apply {
        clear()
        set(Calendar.MONTH, month1To12 - 1)
        set(Calendar.DAY_OF_MONTH, 1)
    }
    return SimpleDateFormat("MMMM", Locale.getDefault()).format(cal.time)
}

fun fullDayTitle(key: CalendarDayKey): String {
    val cal = Calendar.getInstance().apply {
        clear()
        set(Calendar.YEAR, key.year)
        set(Calendar.MONTH, key.month - 1)
        set(Calendar.DAY_OF_MONTH, key.day)
    }
    return SimpleDateFormat("EEEE, MMM d, yyyy", Locale.getDefault()).format(cal.time)
}

fun shiftDay(key: CalendarDayKey, deltaDays: Int): CalendarDayKey {
    val cal = Calendar.getInstance().apply {
        clear()
        set(Calendar.YEAR, key.year)
        set(Calendar.MONTH, key.month - 1)
        set(Calendar.DAY_OF_MONTH, key.day)
        add(Calendar.DAY_OF_MONTH, deltaDays)
    }
    return CalendarDayKey(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH))
}

fun shiftMonth(year: Int, month1To12: Int, deltaMonths: Int): Pair<Int, Int> {
    val cal = Calendar.getInstance().apply {
        clear()
        set(Calendar.YEAR, year)
        set(Calendar.MONTH, month1To12 - 1)
        set(Calendar.DAY_OF_MONTH, 1)
        add(Calendar.MONTH, deltaMonths)
    }
    return cal.get(Calendar.YEAR) to (cal.get(Calendar.MONTH) + 1)
}

private val eventDatePatterns = listOf(
    "yyyy-MM-dd",
    "MMMM d, yyyy",
    "MMMM dd, yyyy",
    "MMM d, yyyy",
    "MMM dd, yyyy",
    "EEEE, MMMM d, yyyy",
    "EEEE, MMM d, yyyy",
    "MM/dd/yyyy",
    "M/d/yyyy",
    "dd/MM/yyyy",
    "d/M/yyyy",
    "dd MMM yyyy",
    "d MMM yyyy"
)

private fun parseEventDateLabel(rawValue: String, timeZone: TimeZone): Date? {
    val raw = rawValue.trim()
    if (raw.isEmpty()) return null
    for (pattern in eventDatePatterns) {
        val formatter = SimpleDateFormat(pattern, Locale.US).apply {
            isLenient = false
            this.timeZone = timeZone
        }
        val position = java.text.ParsePosition(0)
        val parsed = formatter.parse(raw, position)
        if (parsed != null && position.index == raw.length) return parsed
    }
    return null
}

fun formatEventDateLabel(rawValue: String): String {
    val parsed = parseEventDateLabel(rawValue, TimeZone.getTimeZone("UTC")) ?: return rawValue.trim()
    return SimpleDateFormat("MMMM d, yyyy", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }.format(parsed)
}

fun eventDayKey(event: EmpyrEvent, zoneId: String): CalendarDayKey? {
    val tz = TimeZone.getTimeZone(zoneId.ifBlank { TimeZone.getDefault().id })
    val parsedLabel = parseEventDateLabel(event.dateLabel, tz)
    if (parsedLabel != null) {
        val cal = Calendar.getInstance(tz).apply { time = parsedLabel }
        return CalendarDayKey(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH))
    }
    event.startEpochMillis?.let { epoch ->
        val cal = Calendar.getInstance(tz).apply { timeInMillis = epoch }
        return CalendarDayKey(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH))
    }
    return null
}

@Composable
fun CalendarNavBar(
    title: String,
    jumpLabel: String,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onJumpToday: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onPrev, modifier = Modifier.testTag("calendar_prev_button")) {
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                contentDescription = "Previous",
                tint = empyrGoldTextColor()
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = CinzelFontFamily,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                ),
                color = cs.onSurface,
                textAlign = TextAlign.Center
            )
            TextButton(onClick = onJumpToday, modifier = Modifier.height(32.dp)) {
                Text(
                    jumpLabel,
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
                    color = empyrGoldTextColor()
                )
            }
        }
        IconButton(onClick = onNext, modifier = Modifier.testTag("calendar_next_button")) {
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Next",
                tint = empyrGoldTextColor()
            )
        }
    }
}

@Composable
fun MonthCalendarGrid(
    year: Int,
    month: Int,
    today: CalendarDayKey,
    selected: CalendarDayKey,
    eventDays: Set<Int>,
    birthdayDays: Set<Int>,
    onSelectDay: (CalendarDayKey) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val dayHeaders = listOf("S", "M", "T", "W", "T", "F", "S")
    val totalDays = daysInMonth(year, month)
    val startOffset = firstDayOfWeekOffset(year, month)
    val cellCount = ((startOffset + totalDays + 6) / 7) * 7

    EmpyrSurfaceCard {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(modifier = Modifier.fillMaxWidth()) {
                dayHeaders.forEach { d ->
                    Text(
                        text = d,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = empyrGoldTextColor()
                    )
                }
            }
            for (row in 0 until (cellCount / 7)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    for (col in 0 until 7) {
                        val idx = row * 7 + col
                        val dayNum = idx - startOffset + 1
                        if (dayNum < 1 || dayNum > totalDays) {
                            Spacer(modifier = Modifier.weight(1f).aspectRatio(1f))
                        } else {
                            val key = CalendarDayKey(year, month, dayNum)
                            val isToday = key == today
                            val isSelected = key == selected
                            val hasEvent = dayNum in eventDays
                            val hasBirthday = dayNum in birthdayDays
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSelected) EmpyrGoldBright else cs.surface.copy(alpha = 0.0f))
                                    .then(
                                        if (isToday && !isSelected) {
                                            Modifier.border(1.5.dp, EmpyrGold, RoundedCornerShape(10.dp))
                                        } else Modifier
                                    )
                                    .clickable { onSelectDay(key) }
                                    .testTag("calendar_day_${year}_${month}_$dayNum"),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = dayNum.toString(),
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Normal
                                        ),
                                        color = if (isSelected) EmpyrObsidian else if (isToday) EmpyrGoldBright else cs.onSurface
                                    )
                                    if (hasEvent || hasBirthday) {
                                        Spacer(Modifier.height(2.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                            if (hasEvent) {
                                                Box(
                                                    Modifier
                                                        .size(5.dp)
                                                        .clip(CircleShape)
                                                        .background(if (isSelected) EmpyrObsidian else EmpyrGoldBright)
                                                )
                                            }
                                            if (hasBirthday) {
                                                Box(
                                                    Modifier
                                                        .size(5.dp)
                                                        .clip(CircleShape)
                                                        .background(if (isSelected) EmpyrObsidian else EmpyrSuccess)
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
            Spacer(Modifier.height(2.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(7.dp).clip(CircleShape).background(EmpyrGoldBright))
                    Spacer(Modifier.width(5.dp))
                    Text("Event", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(7.dp).clip(CircleShape).background(EmpyrSuccess))
                    Spacer(Modifier.width(5.dp))
                    Text("Birthday", style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
fun MiniMonthCard(
    year: Int,
    month: Int,
    today: CalendarDayKey,
    eventCount: Int,
    birthdayCount: Int,
    eventDays: Set<Int>,
    birthdayDays: Set<Int>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val totalDays = daysInMonth(year, month)
    val startOffset = firstDayOfWeekOffset(year, month)
    val rows = (startOffset + totalDays + 6) / 7
    val isCurrentMonth = today.year == year && today.month == month

    EmpyrSurfaceCard(
        modifier = modifier.clickable(onClick = onClick).testTag("calendar_year_month_${year}_$month"),
        featured = isCurrentMonth
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = shortMonthName(month),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = CinzelFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = if (isCurrentMonth) EmpyrGoldBright else cs.onSurface
                )
                if (eventCount + birthdayCount > 0) {
                    Text(
                        text = "${eventCount + birthdayCount}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = empyrGoldTextColor()
                    )
                }
            }
            for (r in 0 until rows) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    for (c in 0 until 7) {
                        val d = r * 7 + c - startOffset + 1
                        if (d < 1 || d > totalDays) {
                            Spacer(Modifier.weight(1f).height(14.dp))
                        } else {
                            val isTodayCell = isCurrentMonth && today.day == d
                            val marked = d in eventDays || d in birthdayDays
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(14.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            isTodayCell -> EmpyrGoldBright
                                            marked -> EmpyrGold.copy(alpha = 0.25f)
                                            else -> cs.surface.copy(alpha = 0f)
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = d.toString(),
                                    fontSize = 8.sp,
                                    lineHeight = 9.sp,
                                    fontWeight = if (isTodayCell || marked) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isTodayCell) EmpyrObsidian else cs.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CalendarEventCard(event: EmpyrEvent, currentTimeZoneId: String) {
    val cs = MaterialTheme.colorScheme
    EmpyrSurfaceCard(featured = event.status == "UPCOMING") {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusPill(label = event.category, tone = StatusTone.GOLD)
                StatusPill(
                    label = event.status,
                    tone = if (event.status == "UPCOMING") StatusTone.SUCCESS else StatusTone.NEUTRAL
                )
            }
            Text(event.title, style = MaterialTheme.typography.titleMedium, color = cs.onSurface)
            Text(
                text = formatEventLocalTime(event, currentTimeZoneId),
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                color = empyrGoldTextColor()
            )
            Text(
                text = event.onlinePlatform?.takeIf { it.isNotBlank() }?.let { "${event.location} • Online: $it" } ?: event.location,
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant
            )
        }
    }
}

@Composable
fun CalendarBirthdayCard(birthday: BirthdayRecord) {
    val cs = MaterialTheme.colorScheme
    EmpyrSurfaceCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Cake, contentDescription = null, tint = EmpyrSuccess, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(12.dp))
            Column {
                Text(birthday.empyrScreenName, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = cs.onSurface)
                Text(birthdayLabel(birthday.month, birthday.day), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            }
        }
    }
}
