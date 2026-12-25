package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.Announcement
import com.example.data.EmpyrEvent
import com.example.data.EventRegistration
import com.example.data.UiState
import com.example.ui.theme.EmpyrCard
import com.example.ui.theme.EmpyrCardElevated
import com.example.ui.theme.EmpyrDivider
import com.example.ui.theme.EmpyrGold
import com.example.ui.theme.EmpyrGoldBright
import com.example.ui.theme.EmpyrGoldContainer
import com.example.ui.theme.EmpyrGraySecondary
import com.example.ui.theme.EmpyrObsidian

/**
 * Combined Updates Hub for the UPDATES bottom navigation destination, giving instant
 * 1-tap switching between official Announcements and Events & Activities.
 */
@Composable
fun UpdatesHubScreen(
    announcementsState: UiState<List<Announcement>>,
    eventsState: UiState<List<EmpyrEvent>>,
    registrationsState: UiState<List<EventRegistration>>,
    isAdmin: Boolean,
    initialTab: Int = 0,
    onDeleteAnnouncement: (Announcement) -> Unit,
    onOpenAdminPublish: () -> Unit,
    onRsvp: (EmpyrEvent) -> Unit,
    onCheckIn: (EventRegistration) -> Unit,
    onCancelRsvp: (EmpyrEvent, EventRegistration) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(initialTab) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(EmpyrObsidian)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            shape = RoundedCornerShape(14.dp),
            color = EmpyrCard,
            border = BorderStroke(1.dp, EmpyrDivider)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                UpdatesSegmentTab(
                    label = "Announcements",
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("updates_tab_announcements")
                )
                UpdatesSegmentTab(
                    label = "Events & Activities",
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("updates_tab_events")
                )
            }
        }

        Box(modifier = Modifier.weight(1f)) {
            if (selectedTab == 0) {
                AnnouncementsScreen(
                    announcementsState = announcementsState,
                    isAdmin = isAdmin,
                    onDeleteAnnouncement = onDeleteAnnouncement,
                    onOpenAdminPublish = onOpenAdminPublish,
                    onBack = null
                )
            } else {
                EventsScreen(
                    eventsState = eventsState,
                    registrationsState = registrationsState,
                    onRsvp = onRsvp,
                    onCheckIn = onCheckIn,
                    onCancelRsvp = onCancelRsvp
                )
            }
        }
    }
}

@Composable
private fun UpdatesSegmentTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = if (selected) EmpyrGoldContainer else EmpyrCard,
        border = if (selected) {
            BorderStroke(1.dp, Brush.horizontalGradient(listOf(EmpyrGold, EmpyrGoldBright)))
        } else {
            BorderStroke(0.dp, EmpyrCardElevated)
        }
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    letterSpacing = 0.8.sp
                ),
                color = if (selected) EmpyrGoldBright else EmpyrGraySecondary,
                maxLines = 1
            )
        }
    }
}
