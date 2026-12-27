package com.example.ui.screens

import com.example.ui.theme.empyrGoldTextColor
import com.example.ui.theme.empyrPrimaryTextColor
import com.example.ui.theme.empyrIvoryTextColor
import com.example.ui.theme.empyrSecondaryTextColor

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.MetallicGoldButton
import com.example.ui.theme.EmpyrGold
import com.example.ui.theme.EmpyrGoldBright
import com.example.ui.theme.EmpyrGoldContainer
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalEmpyrDarkTheme

private data class MoodOption(val key: String, val label: String, val emoji: String)

private val moodOptions = listOf(
    MoodOption("AMAZING", "Amazing", "🤩"),
    MoodOption("HAPPY", "Happy", "😊"),
    MoodOption("GOOD", "Good", "🙂"),
    MoodOption("OKAY", "Okay", "😐"),
    MoodOption("SAD", "Sad", "😔"),
    MoodOption("STRESSED", "Stressed", "😣"),
    MoodOption("TIRED", "Tired", "😴"),
    MoodOption("FRUSTRATED", "Frustrated", "😤"),
    MoodOption("EXCITED", "Excited", "🤩"),
    MoodOption("MOTIVATED", "Motivated", "🔥")
)

@Composable
fun MoodCheckScreen(
    onSaveMood: (String) -> Unit,
    onSkip: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val isDark = LocalEmpyrDarkTheme.current
    var selected by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(cs.background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier.widthIn(max = 520.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(16.dp))
            Text(
                text = "HOW ARE YOU FEELING TODAY?",
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp
                ),
                color = if (isDark) EmpyrGoldBright else cs.primary,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Take a moment for yourself. Let us know how you're feeling today.",
                style = MaterialTheme.typography.bodyLarge.copy(fontFamily = InterFontFamily),
                color = cs.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Your mood is private and never shown publicly.",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = InterFontFamily),
                color = cs.onSurfaceVariant.copy(alpha = 0.78f),
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(26.dp))

            moodOptions.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    pair.forEach { option ->
                        val isSelected = selected == option.key
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 60.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { selected = option.key }
                                .testTag("mood_${option.key.lowercase()}"),
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) {
                                if (isDark) EmpyrGoldContainer else cs.primaryContainer
                            } else cs.surface,
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) EmpyrGold else cs.outlineVariant
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(text = option.emoji, fontSize = 22.sp)
                                Text(
                                    text = option.label,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontFamily = InterFontFamily,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (isSelected) {
                                        if (isDark) EmpyrGoldBright else cs.primary
                                    } else cs.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .padding(top = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MetallicGoldButton(
                text = "Continue",
                enabled = selected != null,
                onClick = { selected?.let(onSaveMood) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("mood_continue_button")
            )
            TextButton(
                onClick = onSkip,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("mood_skip_button")
            ) {
                Text(
                    text = "Skip for Now",
                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = InterFontFamily),
                    color = cs.onSurfaceVariant
                )
            }
        }
    }
}
