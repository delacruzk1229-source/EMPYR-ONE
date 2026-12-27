package com.example.ui.screens

import com.example.ui.theme.empyrBaseGoldTextColor

import com.example.ui.theme.empyrGoldTextColor
import com.example.ui.theme.empyrPrimaryTextColor
import com.example.ui.theme.empyrIvoryTextColor
import com.example.ui.theme.empyrSecondaryTextColor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.EmpyrEvent
import com.example.data.EventRegistration
import com.example.data.UiState
import coil.compose.AsyncImage
import com.example.ui.components.AsyncBannerImage
import com.example.ui.components.EmpyrEmptyState
import com.example.ui.components.EmpyrErrorBanner
import com.example.ui.components.EmpyrLoadingBox
import com.example.ui.components.EmpyrSurfaceCard
import com.example.ui.components.EmpyrTopBar
import com.example.ui.components.GoldHairlineDivider
import com.example.ui.components.MetallicGoldButton
import com.example.ui.components.OutlinedGoldButton
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.components.statusToneFor
import com.example.ui.theme.EmpyrCard
import com.example.ui.theme.EmpyrDivider
import com.example.ui.theme.EmpyrGold
import com.example.ui.theme.EmpyrGoldBright
import com.example.ui.theme.EmpyrGoldContainer
import com.example.ui.theme.EmpyrGraySecondary
import com.example.ui.theme.EmpyrIvory
import com.example.ui.theme.EmpyrObsidian
import com.example.ui.theme.EmpyrSuccess
import com.example.ui.theme.EmpyrWhite

@Composable
fun EventsScreen(
    eventsState: UiState<List<EmpyrEvent>>,
    registrationsState: UiState<List<EventRegistration>>,
    onRsvp: (EmpyrEvent) -> Unit,
    onCheckIn: (EventRegistration) -> Unit,
    onCancelRsvp: (EmpyrEvent, EventRegistration) -> Unit
) {
    val tabs = listOf("UPCOMING", "MY PASSES", "PAST")
    var selectedTab by remember { mutableStateOf("UPCOMING") }

    val events = (eventsState as? UiState.Success)?.data.orEmpty()
    val regs = (registrationsState as? UiState.Success)?.data.orEmpty()
    val regByEventId by remember(regs) {
        derivedStateOf { regs.associateBy { it.eventId } }
    }

    val displayed by remember(events, regByEventId, selectedTab) {
        derivedStateOf {
            when (selectedTab) {
                "UPCOMING" -> events.filter { it.status == "UPCOMING" }
                "MY PASSES" -> events.filter {
                    val r = regByEventId[it.id]
                    r != null && r.attendanceStatus != "CANCELLED"
                }
                else -> events.filter { it.status == "COMPLETED" || it.status == "CANCELLED" }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(EmpyrObsidian)
    ) {
        EmpyrTopBar(
            title = "Events & Summits",
            subtitle = "Registration & attendance tracking"
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            tabs.forEach { tab ->
                FilterChip(
                    selected = selectedTab == tab,
                    onClick = { selectedTab = tab },
                    label = { Text(tab, maxLines = 1) },
                    modifier = Modifier.heightIn(min = 48.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = EmpyrCard,
                        labelColor = empyrSecondaryTextColor(),
                        selectedContainerColor = EmpyrGoldContainer,
                        selectedLabelColor = empyrGoldTextColor()
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selectedTab == tab,
                        borderColor = EmpyrDivider,
                        selectedBorderColor = EmpyrGold
                    )
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        when (eventsState) {
            is UiState.Loading -> EmpyrLoadingBox("Loading official calendar...")
            is UiState.Error -> EmpyrErrorBanner(eventsState.message, Modifier.padding(16.dp))
            is UiState.Success -> {
                if (displayed.isEmpty()) {
                    EmpyrEmptyState(
                        icon = Icons.Default.Event,
                        title = if (selectedTab == "MY PASSES") "No Active Registrations" else "No Events Found",
                        description = if (selectedTab == "MY PASSES") {
                            "Register for an upcoming summit or gala to receive your attendance pass."
                        } else {
                            "Check back soon for newly scheduled EMPYR International gatherings."
                        }
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        if (selectedTab == "UPCOMING") {
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(144.dp)
                                        .clip(RoundedCornerShape(18.dp))
                                ) {
                                    AsyncBannerImage(
                                        resId = R.drawable.img_empyr_summit,
                                        contentDescription = "EMPYR gala venue",
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(Brush.verticalGradient(listOf(Color(0x200B0B0B), Color(0xEC0B0B0B))))
                                            .padding(16.dp)
                                    ) {
                                        Column(modifier = Modifier.align(Alignment.BottomStart)) {
                                            Text("GLOBAL CONVOCATIONS", style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 2.sp), color = empyrGoldTextColor())
                                            Text("Confirm your seat & digital check-in pass", style = MaterialTheme.typography.titleMedium, color = empyrPrimaryTextColor())
                                        }
                                    }
                                }
                            }
                        }

                        items(displayed, key = { it.id }) { event ->
                            val reg = regByEventId[event.id]
                            val isRegistered = reg != null && reg.attendanceStatus == "REGISTERED"
                            val isCheckedIn = reg != null && reg.attendanceStatus == "CHECKED_IN"
                            val ratio = (event.registeredCount.toFloat() / event.capacity.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)

                            EmpyrSurfaceCard(
                                featured = isRegistered || isCheckedIn,
                                modifier = Modifier.testTag("event_card_${event.id}")
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        StatusPill(label = event.category, tone = StatusTone.GOLD)
                                        StatusPill(label = event.status, tone = statusToneFor(event.status))
                                    }
                                    if (isCheckedIn) {
                                        StatusPill(label = "CHECKED IN", tone = StatusTone.SUCCESS)
                                    } else if (isRegistered) {
                                        StatusPill(label = "REGISTERED", tone = StatusTone.GOLD)
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                                if (event.photoUrl.isNotBlank()) {
                                    AsyncImage(
                                        model = event.photoUrl,
                                        contentDescription = "${event.title} event photo",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxWidth().height(176.dp).clip(RoundedCornerShape(14.dp))
                                    )
                                    Spacer(Modifier.height(10.dp))
                                }
                                Text(event.title, style = MaterialTheme.typography.titleLarge, color = empyrPrimaryTextColor())
                                Spacer(Modifier.height(6.dp))
                                Text(event.description, style = MaterialTheme.typography.bodyMedium, color = empyrSecondaryTextColor(), maxLines = 3, overflow = TextOverflow.Ellipsis)
                                Spacer(Modifier.height(10.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = empyrBaseGoldTextColor(), modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("${formatEventDateLabel(event.dateLabel)} • ${event.timeLabel}", style = MaterialTheme.typography.titleSmall, color = empyrIvoryTextColor())
                                }
                                Spacer(Modifier.height(4.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.LocationOn, contentDescription = null, tint = empyrBaseGoldTextColor(), modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(event.location, style = MaterialTheme.typography.bodySmall, color = empyrSecondaryTextColor())
                                }
                                Spacer(Modifier.height(12.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("${event.registeredCount} / ${event.capacity} ${if (event.capacity == 1L) "Seat" else "Seats"} Confirmed", style = MaterialTheme.typography.labelSmall, color = empyrIvoryTextColor())
                                    Text(event.dressCode, style = MaterialTheme.typography.labelSmall, color = empyrGoldTextColor())
                                }
                                Spacer(Modifier.height(6.dp))
                                LinearProgressIndicator(
                                    progress = { ratio },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(999.dp)),
                                    color = empyrBaseGoldTextColor(),
                                    trackColor = EmpyrDivider
                                )

                                if (event.status == "UPCOMING") {
                                    Spacer(Modifier.height(14.dp))
                                    GoldHairlineDivider()
                                    Spacer(Modifier.height(12.dp))
                                    when {
                                        isCheckedIn -> {
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = Color(0xFF13261C),
                                                border = BorderStroke(1.dp, EmpyrSuccess.copy(alpha = 0.45f)),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(12.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.Center
                                                ) {
                                                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = EmpyrSuccess, modifier = Modifier.size(18.dp))
                                                    Spacer(Modifier.width(8.dp))
                                                    Text("ATTENDANCE VERIFIED", style = MaterialTheme.typography.labelLarge, color = EmpyrSuccess)
                                                }
                                            }
                                        }
                                        isRegistered && reg != null -> {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                MetallicGoldButton(
                                                    text = "Check In",
                                                    onClick = { onCheckIn(reg) },
                                                    icon = Icons.Default.CheckCircle,
                                                    modifier = Modifier.weight(1f).testTag("event_checkin_${event.id}")
                                                )
                                                OutlinedGoldButton(
                                                    text = "Cancel",
                                                    onClick = { onCancelRsvp(event, reg) },
                                                    modifier = Modifier.testTag("event_cancel_${event.id}")
                                                )
                                            }
                                        }
                                        else -> {
                                            MetallicGoldButton(
                                                text = "Register Attendance",
                                                onClick = { onRsvp(event) },
                                                enabled = event.registeredCount < event.capacity,
                                                modifier = Modifier.fillMaxWidth().testTag("event_rsvp_${event.id}")
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        item { Spacer(Modifier.height(16.dp)) }
                    }
                }
            }
        }
    }
}
