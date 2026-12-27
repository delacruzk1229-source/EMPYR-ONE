package com.example.ui.screens

import com.example.ui.theme.empyrBaseGoldTextColor

import com.example.ui.theme.empyrGoldTextColor
import com.example.ui.theme.empyrPrimaryTextColor
import com.example.ui.theme.empyrIvoryTextColor
import com.example.ui.theme.empyrSecondaryTextColor

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.Announcement
import com.example.data.UiState
import com.example.ui.components.EmpyrEmptyState
import com.example.ui.components.EmpyrErrorBanner
import com.example.ui.components.EmpyrLoadingBox
import com.example.ui.components.EmpyrSurfaceCard
import com.example.ui.components.EmpyrTopBar
import com.example.ui.components.GoldHairlineDivider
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
import com.example.ui.theme.EmpyrUrgent
import com.example.ui.theme.EmpyrWhite

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnnouncementsScreen(
    announcementsState: UiState<List<Announcement>>,
    isAdmin: Boolean,
    onDeleteAnnouncement: (Announcement) -> Unit,
    onOpenAdminPublish: () -> Unit,
    onBack: (() -> Unit)? = null
) {
    if (onBack != null) {
        BackHandler(onBack = onBack)
    }

    val categories = listOf("ALL", "EXECUTIVE", "STARSHIP", "EVENT", "POLICY", "RECOGNITION")
    var selectedCategory by remember { mutableStateOf("ALL") }
    var selectedAnnouncement by remember { mutableStateOf<Announcement?>(null) }
    var pendingDelete by remember { mutableStateOf<Announcement?>(null) }

    val items = (announcementsState as? UiState.Success)?.data.orEmpty()
    val filtered by remember(items, selectedCategory) {
        derivedStateOf {
            if (selectedCategory == "ALL") items else items.filter { it.category == selectedCategory }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(EmpyrObsidian)
    ) {
        EmpyrTopBar(
            title = "Announcements",
            subtitle = "Official directives & executive notices",
            onBack = onBack,
            trailing = {
                if (isAdmin) {
                    IconButton(
                        onClick = onOpenAdminPublish,
                        modifier = Modifier.testTag("announcements_admin_publish_btn")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Publish announcement", tint = empyrGoldTextColor())
                    }
                }
            }
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(categories) { category ->
                FilterChip(
                    selected = selectedCategory == category,
                    onClick = { selectedCategory = category },
                    label = { Text(category) },
                    modifier = Modifier.heightIn(min = 48.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = EmpyrCard,
                        labelColor = empyrSecondaryTextColor(),
                        selectedContainerColor = EmpyrGoldContainer,
                        selectedLabelColor = empyrGoldTextColor()
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selectedCategory == category,
                        borderColor = EmpyrDivider,
                        selectedBorderColor = EmpyrGold
                    )
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        when (announcementsState) {
            is UiState.Loading -> EmpyrLoadingBox("Loading announcements...")
            is UiState.Error -> EmpyrErrorBanner(announcementsState.message, Modifier.padding(16.dp))
            is UiState.Success -> {
                if (filtered.isEmpty()) {
                    EmpyrEmptyState(
                        icon = Icons.Default.Campaign,
                        title = "No Notices Available",
                        description = "Official organization notices and directives will appear here."
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(filtered, key = { it.id }) { ann ->
                            EmpyrSurfaceCard(
                                featured = ann.pinned || ann.priority == "URGENT",
                                onClick = { selectedAnnouncement = ann },
                                modifier = Modifier.testTag("announcement_card_${ann.id}")
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (ann.pinned) {
                                            Icon(Icons.Default.PushPin, contentDescription = "Pinned", tint = empyrGoldTextColor(), modifier = Modifier.size(14.dp))
                                        }
                                        StatusPill(label = ann.priority, tone = statusToneFor(ann.priority))
                                        StatusPill(label = ann.category, tone = StatusTone.NEUTRAL)
                                        if (ann.status == "DRAFT") {
                                            StatusPill(label = "DRAFT", tone = StatusTone.WARNING)
                                        }
                                    }
                                    if (isAdmin) {
                                        IconButton(onClick = { pendingDelete = ann }) {
                                            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete announcement", tint = EmpyrUrgent, modifier = Modifier.size(20.dp))
                                        }
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(ann.title, style = MaterialTheme.typography.titleLarge, color = empyrPrimaryTextColor())
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = ann.body,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = empyrSecondaryTextColor(),
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(10.dp))
                                GoldHairlineDivider()
                                Spacer(Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("${ann.authorName} • ${ann.authorRole}", style = MaterialTheme.typography.labelMedium, color = empyrGoldTextColor())
                                    Text(ann.publishedLabel, style = MaterialTheme.typography.labelSmall, color = empyrSecondaryTextColor())
                                }
                            }
                        }
                        item { Spacer(Modifier.height(16.dp)) }
                    }
                }
            }
        }
    }

    selectedAnnouncement?.let { ann ->
        ModalBottomSheet(
            onDismissRequest = { selectedAnnouncement = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = EmpyrCard
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 32.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusPill(label = ann.priority, tone = statusToneFor(ann.priority))
                    StatusPill(label = ann.category, tone = StatusTone.GOLD)
                }
                Spacer(Modifier.height(12.dp))
                Text(ann.title, style = MaterialTheme.typography.headlineMedium, color = empyrPrimaryTextColor())
                Spacer(Modifier.height(4.dp))
                Text("${ann.authorName} (${ann.authorRole}) • ${ann.publishedLabel}", style = MaterialTheme.typography.labelMedium, color = empyrGoldTextColor())
                Spacer(Modifier.height(14.dp))
                GoldHairlineDivider(strong = true)
                Spacer(Modifier.height(14.dp))
                Text(ann.body, style = MaterialTheme.typography.bodyLarge, color = empyrIvoryTextColor())
            }
        }
    }

    pendingDelete?.let { ann ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = EmpyrCard,
            title = { Text("Remove Announcement", color = empyrPrimaryTextColor()) },
            text = { Text("Permanently remove \"${ann.title}\" from official broadcasts?", color = empyrSecondaryTextColor()) },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteAnnouncement(ann)
                    pendingDelete = null
                }) { Text("REMOVE", color = EmpyrUrgent) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("CANCEL", color = empyrGoldTextColor()) }
            }
        )
    }
}
