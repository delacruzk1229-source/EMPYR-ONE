package com.example.ui.screens

import com.example.ui.theme.empyrGoldTextColor
import com.example.ui.theme.empyrPrimaryTextColor
import com.example.ui.theme.empyrIvoryTextColor
import com.example.ui.theme.empyrSecondaryTextColor

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.OFFICIAL_STARSHIP_NAME
import com.example.data.VerificationTokenRecord
import com.example.ui.components.EmpyrSurfaceCard
import com.example.ui.components.EmpyrTopBar
import com.example.ui.components.MemberAvatarBadge
import com.example.ui.components.MetallicGoldButton
import com.example.ui.components.StatusPill
import com.example.ui.components.StatusTone
import com.example.ui.theme.EmpyrGoldBright
import com.example.ui.theme.EmpyrSuccess
import com.example.ui.theme.EmpyrUrgent

@Composable
fun QrVerificationScreen(
    initialToken: String,
    onVerifyToken: suspend (String) -> Result<VerificationTokenRecord?>,
    onBack: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    var tokenInput by remember { mutableStateOf(initialToken) }
    var loading by remember { mutableStateOf(false) }
    var searched by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<VerificationTokenRecord?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    suspend fun runCheck(tok: String) {
        if (tok.isBlank()) return
        loading = true
        errorMsg = null
        searched = true
        onVerifyToken(tok).fold(
            onSuccess = { result = it },
            onFailure = { errorMsg = it.message ?: "Verification failed." }
        )
        loading = false
    }

    LaunchedEffect(initialToken) {
        if (initialToken.isNotBlank()) runCheck(initialToken)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(cs.background)
            .verticalScroll(rememberScrollState())
    ) {
        EmpyrTopBar(
            title = "Verification",
            subtitle = "Live EMPYR INTERNATIONAL membership check",
            onBack = onBack
        )

        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            OutlinedTextField(
                value = tokenInput,
                onValueChange = { tokenInput = it },
                label = { Text("Verification Code or Token") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            var trigger by remember { mutableStateOf(0) }
            MetallicGoldButton(
                text = "Verify Member",
                enabled = tokenInput.isNotBlank() && !loading,
                onClick = { trigger++ },
                modifier = Modifier.fillMaxWidth()
            )
            LaunchedEffect(trigger) {
                if (trigger > 0) runCheck(tokenInput)
            }

            if (loading) {
                CircularProgressIndicator(color = empyrGoldTextColor(), modifier = Modifier.size(32.dp))
            } else if (searched) {
                val rec = result
                val valid = rec != null && rec.valid && (rec.membershipStatus == "ACTIVE" || rec.membershipStatus == "HONORARY")
                EmpyrSurfaceCard(featured = valid) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (valid) Icons.Default.Verified else Icons.Default.Cancel,
                            contentDescription = if (valid) "Valid membership" else "Invalid membership",
                            tint = if (valid) EmpyrSuccess else EmpyrUrgent,
                            modifier = Modifier.size(48.dp)
                        )
                        Text(
                            text = if (valid) "VERIFIED MEMBER" else "NOT CURRENTLY VALID",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = if (valid) EmpyrSuccess else EmpyrUrgent,
                            textAlign = TextAlign.Center
                        )
                        if (rec != null) {
                            MemberAvatarBadge(initials = rec.avatarInitials, size = 56.dp, highlightGold = valid)
                            Text(rec.empyrScreenName, style = MaterialTheme.typography.titleMedium, color = cs.onSurface)
                            Text("Member ID: ${rec.memberId}", style = MaterialTheme.typography.bodySmall, color = empyrGoldTextColor())
                            Text(OFFICIAL_STARSHIP_NAME, style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                            StatusPill(
                                label = rec.membershipStatus,
                                tone = if (valid) StatusTone.SUCCESS else StatusTone.URGENT
                            )
                        } else {
                            Text(
                                text = errorMsg ?: "No valid membership record matches that verification code.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = cs.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                    }
                }
            }
        }
    }
}
