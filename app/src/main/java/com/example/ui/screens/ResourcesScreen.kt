package com.example.ui.screens

import com.example.ui.theme.empyrGoldTextColor
import com.example.ui.theme.empyrPrimaryTextColor
import com.example.ui.theme.empyrIvoryTextColor
import com.example.ui.theme.empyrSecondaryTextColor

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderCopy
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ResourceDocument
import com.example.data.UiState
import com.example.ui.components.EmpyrEmptyState
import com.example.ui.components.EmpyrErrorBanner
import com.example.ui.components.EmpyrLoadingBox
import com.example.ui.components.EmpyrSurfaceCard
import com.example.ui.components.EmpyrTopBar
import com.example.ui.components.GoldHairlineDivider
import com.example.ui.components.MetallicGoldButton
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.theme.EmpyrCard
import com.example.ui.theme.EmpyrDivider
import com.example.ui.theme.EmpyrGold
import com.example.ui.theme.EmpyrGoldBright
import com.example.ui.theme.EmpyrGoldContainer
import com.example.ui.theme.EmpyrGraySecondary
import com.example.ui.theme.EmpyrIvory
import com.example.ui.theme.EmpyrObsidian
import com.example.ui.theme.EmpyrWhite

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResourcesScreen(
    resourcesState: UiState<List<ResourceDocument>>,
    onBack: () -> Unit,
    onMessage: (String) -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current

    val categories = listOf("ALL", "CHARTER", "GUIDELINES", "FORMS", "REPORTS", "BRANDING")
    var selectedCategory by remember { mutableStateOf("ALL") }
    var selectedDoc by remember { mutableStateOf<ResourceDocument?>(null) }

    val docs = (resourcesState as? UiState.Success)?.data.orEmpty()
    val filtered by remember(docs, selectedCategory) {
        derivedStateOf {
            if (selectedCategory == "ALL") docs else docs.filter { it.category == selectedCategory }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(EmpyrObsidian)
    ) {
        EmpyrTopBar(
            title = "Official Resources",
            subtitle = "Charters, guidelines, forms & archives",
            onBack = onBack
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

        when (resourcesState) {
            is UiState.Loading -> EmpyrLoadingBox("Loading governance library...")
            is UiState.Error -> EmpyrErrorBanner(resourcesState.message, Modifier.padding(16.dp))
            is UiState.Success -> {
                if (filtered.isEmpty()) {
                    EmpyrEmptyState(
                        icon = Icons.Default.FolderCopy,
                        title = "No Documents Found",
                        description = "Official charters, forms, and guidelines will appear here."
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(filtered, key = { it.id }) { doc ->
                            EmpyrSurfaceCard(onClick = { selectedDoc = doc }) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(EmpyrGoldContainer)
                                            .border(1.dp, EmpyrGold.copy(alpha = 0.5f), RoundedCornerShape(12.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = doc.fileType,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = empyrGoldTextColor()
                                        )
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            StatusPill(label = doc.category, tone = StatusTone.GOLD)
                                            StatusPill(label = doc.version, tone = StatusTone.NEUTRAL)
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(doc.title, style = MaterialTheme.typography.titleMedium, color = empyrPrimaryTextColor())
                                        Text(
                                            text = "${doc.referenceCode} • ${doc.fileSizeLabel}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = empyrSecondaryTextColor()
                                        )
                                    }
                                    Icon(Icons.Default.Description, contentDescription = null, tint = EmpyrGold, modifier = Modifier.size(20.dp))
                                }
                            }
                        }
                        item { Spacer(Modifier.height(16.dp)) }
                    }
                }
            }
        }
    }

    selectedDoc?.let { doc ->
        ModalBottomSheet(
            onDismissRequest = { selectedDoc = null },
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
                    StatusPill(label = doc.category, tone = StatusTone.GOLD)
                    StatusPill(label = doc.fileType, tone = StatusTone.INFO)
                    StatusPill(label = doc.version, tone = StatusTone.NEUTRAL)
                }
                Spacer(Modifier.height(12.dp))
                Text(doc.title, style = MaterialTheme.typography.headlineMedium, color = empyrPrimaryTextColor())
                Spacer(Modifier.height(10.dp))
                GoldHairlineDivider(strong = true)
                Spacer(Modifier.height(10.dp))
                DetailInfoRow("Reference Code", doc.referenceCode.ifBlank { "EMP-DOC" })
                DetailInfoRow("File Size", doc.fileSizeLabel)
                DetailInfoRow("Format", doc.fileType)
                Spacer(Modifier.height(10.dp))
                Text(doc.description, style = MaterialTheme.typography.bodyMedium, color = empyrIvoryTextColor())
                Spacer(Modifier.height(20.dp))
                MetallicGoldButton(
                    text = "Open / Download Document",
                    icon = Icons.Default.Download,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        val url = doc.downloadUrl.trim()
                        if (url.startsWith("https://")) {
                            try {
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                                context.startActivity(intent)
                            } catch (_: Exception) {
                                onMessage("No browser available to open this resource link.")
                            }
                        } else {
                            onMessage("Upload a valid HTTPS file link in the Admin Console (or Firebase Storage) to enable direct downloads.")
                        }
                        selectedDoc = null
                    }
                )
            }
        }
    }
}
