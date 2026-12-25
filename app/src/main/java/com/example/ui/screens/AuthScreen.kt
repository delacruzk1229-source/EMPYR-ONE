package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.data.attemptAutoSignIn
import com.example.data.onGoogleSignInClicked
import com.example.ui.components.AsyncBannerImage
import com.example.ui.components.EmpyrErrorBanner
import com.example.ui.components.GoldHairlineDivider
import com.example.ui.components.MetallicGoldButton
import com.example.ui.theme.CinzelFontFamily
import com.example.ui.theme.EmpyrCard
import com.example.ui.theme.EmpyrDivider
import com.example.ui.theme.EmpyrGold
import com.example.ui.theme.EmpyrGoldBright
import com.example.ui.theme.EmpyrGoldContainer
import com.example.ui.theme.EmpyrGraySecondary
import com.example.ui.theme.EmpyrGrayTertiary
import com.example.ui.theme.EmpyrIvory
import com.example.ui.theme.EmpyrObsidian

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var visible by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        visible = true
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = onAuthSuccess,
            onUnauthenticated = { /* Stay on sign-in screen */ },
            scope = scope
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(EmpyrObsidian)
    ) {
        // Atmospheric obsidian-gold architectural hero art
        AsyncBannerImage(
            resId = R.drawable.img_empyr_hero,
            contentDescription = "EMPYR International architectural atrium",
            modifier = Modifier
                .fillMaxWidth()
                .height(420.dp),
            contentScale = ContentScale.Crop
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to Color(0x550B0B0B),
                            0.32f to Color(0xCC0B0B0B),
                            0.55f to EmpyrObsidian,
                            1.0f to EmpyrObsidian
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp)
                .widthIn(max = 520.dp)
                .align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Spacer(Modifier.height(24.dp))

            AnimatedVisibility(
                visible = visible,
                enter = fadeIn() + slideInVertically { it / 4 }
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    // Crest Emblem inside glowing gold ring
                    Box(
                        modifier = Modifier
                            .size(132.dp)
                            .clip(CircleShape)
                            .background(Color(0xE60B0B0B))
                            .border(
                                width = 1.5.dp,
                                brush = Brush.linearGradient(listOf(EmpyrGoldBright, EmpyrGold.copy(alpha = 0.45f))),
                                shape = CircleShape
                            )
                            .padding(4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        AsyncBannerImage(
                            resId = R.drawable.ic_empyr_crest,
                            contentDescription = "EMPYR official logo crest",
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape),
                            contentScale = ContentScale.Crop
                        )
                    }

                    Spacer(Modifier.height(22.dp))

                    Text(
                        text = "EMPYR ONE",
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontFamily = CinzelFontFamily,
                            letterSpacing = 5.sp
                        ),
                        color = EmpyrGoldBright,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "THE OFFICIAL EMPYR INTERNATIONAL PLATFORM",
                        style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 2.sp),
                        color = EmpyrIvory.copy(alpha = 0.85f),
                        textAlign = TextAlign.Center
                    )

                    Spacer(Modifier.height(20.dp))
                    GoldHairlineDivider(strong = true, modifier = Modifier.width(180.dp))
                    Spacer(Modifier.height(18.dp))

                    Text(
                        text = "Private governance, Starship command, digital credentials, and executive communications for verified members and administrators.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = EmpyrGraySecondary,
                        textAlign = TextAlign.Center
                    )
                }
            }

            Spacer(Modifier.height(28.dp))

            // Prestige Feature Highlights Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = EmpyrCard.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, EmpyrDivider)
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    AuthFeatureRow(
                        icon = Icons.Default.Badge,
                        title = "Digital Membership Credential",
                        detail = "Verified ID card with Starship affiliation & tier"
                    )
                    GoldHairlineDivider()
                    AuthFeatureRow(
                        icon = Icons.Default.RocketLaunch,
                        title = "Starship & Directory Network",
                        detail = "Global roster, executive briefings & honors"
                    )
                    GoldHairlineDivider()
                    AuthFeatureRow(
                        icon = Icons.Default.Shield,
                        title = "Role-Based Security",
                        detail = "Protected member PII & executive admin console"
                    )
                }
            }

            Spacer(Modifier.height(24.dp))

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                errorMessage?.let { msg ->
                    EmpyrErrorBanner(message = msg, modifier = Modifier.padding(bottom = 14.dp))
                }

                MetallicGoldButton(
                    text = "Sign In With Google",
                    onClick = {
                        errorMessage = null
                        isLoading = true
                        onGoogleSignInClicked(
                            context = context,
                            credentialManager = credentialManager,
                            onAuthSuccess = {
                                isLoading = false
                                onAuthSuccess()
                            },
                            onAuthError = { msg ->
                                isLoading = false
                                errorMessage = msg
                            },
                            scope = scope,
                            onAuthCancelled = {
                                isLoading = false
                            }
                        )
                    },
                    loading = isLoading,
                    icon = Icons.Default.Security,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("google_sign_in_button")
                )

                Spacer(Modifier.height(14.dp))
                Text(
                    text = "Exclusive access • Secured by Google Sign-In & Cloud Firestore",
                    style = MaterialTheme.typography.labelSmall,
                    color = EmpyrGrayTertiary,
                    textAlign = TextAlign.Center
                )
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun AuthFeatureRow(icon: ImageVector, title: String, detail: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(EmpyrGoldContainer)
                .border(0.75.dp, EmpyrGold.copy(alpha = 0.4f), RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = EmpyrGoldBright, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column {
            Text(title, style = MaterialTheme.typography.titleSmall, color = EmpyrIvory)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = EmpyrGraySecondary)
        }
    }
}
