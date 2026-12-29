package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.EmpyrNotification
import com.example.data.UiState
import com.example.data.UserPreferences
import com.example.ui.components.EmpyrEmptyState
import com.example.ui.components.EmpyrSurfaceCard
import com.example.ui.components.EmpyrTopBar
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.theme.EmpyrGold

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsScreen(
    notificationsState: UiState<List<EmpyrNotification>>,
    preferences: UserPreferences,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    onMarkRead: (String) -> Unit,
    onOpenNotification: (EmpyrNotification) -> Unit,
    onUpdatePreferences: (UserPreferences) -> Unit,
    onBack: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val items = (notificationsState as? UiState.Success)?.data.orEmpty()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(cs.background)
    ) {
        EmpyrTopBar(
            title = "Notifications",
            subtitle = "In-app alerts & notification preferences",
            onBack = onBack
        )

        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.weight(1f)
        ) {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    EmpyrSurfaceCard {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Notification Preferences", style = MaterialTheme.typography.titleMedium, color = cs.onSurface)
                            Text(
                                "Choose which EMPYR alerts you want to receive. You can change these preferences anytime.",
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant
                            )
                            PrefToggleRow("All notifications", preferences.notificationsEnabled) {
                                onUpdatePreferences(preferences.copy(notificationsEnabled = it))
                            }
                            PrefToggleRow("Private messages", preferences.messageNotifications) {
                                onUpdatePreferences(preferences.copy(messageNotifications = it))
                            }
                            PrefToggleRow("Official announcements", preferences.announcementNotifications) {
                                onUpdatePreferences(preferences.copy(announcementNotifications = it))
                            }
                            PrefToggleRow("Birthdays", preferences.birthdayNotifications) {
                                onUpdatePreferences(preferences.copy(birthdayNotifications = it))
                            }
                            PrefToggleRow("Events & reminders", preferences.eventNotifications) {
                                onUpdatePreferences(preferences.copy(eventNotifications = it))
                            }
                        }
                    }
                }

                if (items.isEmpty()) {
                    item {
                        EmpyrEmptyState(
                            icon = Icons.Default.Notifications,
                            title = "No Notifications Yet",
                            description = "New official updates and alerts will appear here."
                        )
                    }
                } else {
                    items(items, key = { it.id }) { n ->
                        EmpyrSurfaceCard(
                            featured = !n.read,
                            onClick = {
                                onOpenNotification(n)
                                if (!n.read) onMarkRead(n.id)
                            }
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    StatusPill(label = n.category, tone = if (!n.read) StatusTone.GOLD else StatusTone.NEUTRAL)
                                    if (!n.read) Text("Unread", style = MaterialTheme.typography.labelSmall, color = EmpyrGold)
                                }
                                Text(n.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = cs.onSurface)
                                Text(n.body, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PrefToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val cs = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = cs.onSurface)
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedTrackColor = EmpyrGold)
        )
    }
}
