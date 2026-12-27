package com.example.ui.screens

import com.example.ui.theme.empyrGoldTextColor
import com.example.ui.theme.empyrPrimaryTextColor
import com.example.ui.theme.empyrIvoryTextColor
import com.example.ui.theme.empyrSecondaryTextColor

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.Announcement
import com.example.ui.components.EmpyrSurfaceCard
import com.example.ui.components.MetallicGoldButton
import com.example.ui.components.OutlinedGoldButton
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.theme.CinzelFontFamily
import com.example.ui.theme.EmpyrGoldBright
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalEmpyrDarkTheme

@Composable
fun AnnouncementPopupScreen(
    announcements: List<Announcement>,
    onContinue: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val isDark = LocalEmpyrDarkTheme.current
    val published = remember(announcements) {
        announcements.filter { it.status == "PUBLISHED" }
            .sortedWith(compareByDescending<Announcement> { it.pinned }.thenByDescending { it.createdAt?.seconds ?: 0L })
    }
    var index by remember { mutableIntStateOf(0) }
    val current = published.getOrNull(index.coerceIn(0, (published.size - 1).coerceAtLeast(0)))

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(cs.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 20.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .widthIn(max = 560.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Default.Campaign,
                contentDescription = "Official announcements",
                tint = if (isDark) EmpyrGoldBright else cs.primary,
                modifier = Modifier.size(38.dp)
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "OFFICIAL ANNOUNCEMENTS",
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontFamily = CinzelFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = if (isDark) EmpyrGoldBright else cs.primary,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(20.dp))

            if (current == null) {
                EmpyrSurfaceCard(featured = true) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "NO OFFICIAL ANNOUNCEMENTS AVAILABLE",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = cs.onSurface,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "You're all caught up with EMPYR INTERNATIONAL updates.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = cs.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                EmpyrSurfaceCard(featured = current.pinned) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                StatusPill(label = current.category, tone = StatusTone.GOLD)
                                if (current.pinned) {
                                    Icon(
                                        Icons.Default.PushPin,
                                        contentDescription = "Pinned",
                                        tint = empyrGoldTextColor(),
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            if (published.size > 1) {
                                Text(
                                    text = "${index + 1} of ${published.size}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = cs.onSurfaceVariant
                                )
                            }
                        }

                        Text(
                            text = current.title,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = cs.onSurface
                        )

                        Text(
                            text = current.body,
                            style = MaterialTheme.typography.bodyLarge.copy(fontFamily = InterFontFamily),
                            color = cs.onSurface.copy(alpha = 0.9f)
                        )

                        current.attachmentLabel?.takeIf { it.isNotBlank() }?.let { att ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.AttachFile, contentDescription = null, tint = empyrGoldTextColor(), modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(att, style = MaterialTheme.typography.bodySmall, color = empyrGoldTextColor())
                            }
                        }

                        Text(
                            text = buildString {
                                append("By ${current.authorName.ifBlank { "Administrator" }}")
                                if (current.publishedLabel.isNotBlank()) append(" • ${current.publishedLabel}")
                                if (!current.timeLabel.isNullOrBlank()) append(" at ${current.timeLabel}")
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant
                        )
                    }
                }

                if (published.size > 1) {
                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedGoldButton(
                            text = "Previous",
                            enabled = index > 0,
                            onClick = { if (index > 0) index-- },
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedGoldButton(
                            text = "Next",
                            enabled = index < published.lastIndex,
                            onClick = { if (index < published.lastIndex) index++ },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .padding(top = 16.dp)
        ) {
            MetallicGoldButton(
                text = "Continue",
                onClick = onContinue,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("announcement_popup_continue")
            )
        }
    }
}
