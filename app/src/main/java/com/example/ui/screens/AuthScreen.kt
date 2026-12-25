package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import com.example.ui.components.MetallicEmblem3D
import com.example.ui.components.MetallicGoldButton
import com.example.ui.components.MetallicShimmerText
import com.example.ui.components.rememberReducedMotion
import com.example.ui.theme.CinzelFontFamily
import com.example.ui.theme.EmpyrGold
import com.example.ui.theme.EmpyrGoldSpecular
import com.example.ui.theme.EmpyrIvory
import com.example.ui.theme.EmpyrObsidian
import com.example.ui.theme.EmpyrSilverDark
import com.example.ui.theme.EmpyrSilverLight
import kotlin.math.PI
import kotlin.math.sin

private data class GoldParticle(val xFraction: Float, val yOffset: Float, val radius: Float, val alpha: Float, val speed: Float)

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val reducedMotion = rememberReducedMotion()

    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var visible by remember { mutableStateOf(false) }

    val particles = remember {
        listOf(
            GoldParticle(0.12f, 0.15f, 2.2f, 0.45f, 0.9f),
            GoldParticle(0.24f, 0.48f, 1.6f, 0.30f, 0.6f),
            GoldParticle(0.36f, 0.25f, 2.8f, 0.38f, 0.75f),
            GoldParticle(0.51f, 0.72f, 1.9f, 0.28f, 0.5f),
            GoldParticle(0.64f, 0.18f, 2.4f, 0.42f, 0.85f),
            GoldParticle(0.76f, 0.56f, 1.7f, 0.32f, 0.65f),
            GoldParticle(0.88f, 0.31f, 2.5f, 0.36f, 0.7f),
            GoldParticle(0.18f, 0.82f, 1.8f, 0.25f, 0.55f),
            GoldParticle(0.82f, 0.84f, 2.1f, 0.29f, 0.8f),
            GoldParticle(0.47f, 0.08f, 2.0f, 0.35f, 0.6f)
        )
    }

    val driftPhase = if (!reducedMotion) {
        val transition = rememberInfiniteTransition(label = "ambient_gold")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 14000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "particle_drift"
        ).value
    } else {
        0.35f
    }

    val ambientGlow = if (!reducedMotion) {
        val transition = rememberInfiniteTransition(label = "ambient_sweep")
        transition.animateFloat(
            initialValue = -0.3f,
            targetValue = 1.3f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 9000, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "ambient_glow_x"
        ).value
    } else {
        0.5f
    }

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
        // Architectural backdrop
        AsyncBannerImage(
            resId = R.drawable.img_empyr_hero,
            contentDescription = "EMPYR INTERNATIONAL headquarters backdrop",
            modifier = Modifier
                .fillMaxWidth()
                .height(440.dp),
            contentScale = ContentScale.Crop
        )

        // Deep cinematic black-to-charcoal metallic vignette
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to Color(0x66080808),
                            0.28f to Color(0xCC080808),
                            0.52f to EmpyrObsidian,
                            1.0f to EmpyrObsidian
                        )
                    )
                )
        )

        // Subtle flowing gold ambient reflection + delicate floating golden dust particles
        Canvas(modifier = Modifier.fillMaxSize()) {
            val glowCenter = Offset(size.width * ambientGlow, size.height * 0.22f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(EmpyrGold.copy(alpha = 0.16f), Color.Transparent),
                    center = glowCenter,
                    radius = size.width * 0.72f
                ),
                radius = size.width * 0.72f,
                center = glowCenter
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(EmpyrSilverLight.copy(alpha = 0.06f), Color.Transparent),
                    center = Offset(size.width * (1f - ambientGlow), size.height * 0.42f),
                    radius = size.width * 0.5f
                ),
                radius = size.width * 0.5f,
                center = Offset(size.width * (1f - ambientGlow), size.height * 0.42f)
            )
            particles.forEachIndexed { idx, p ->
                val yNorm = (p.yOffset - driftPhase * p.speed + 2f) % 1f
                val sway = sin((driftPhase * 2 * PI + idx).toDouble()).toFloat() * 14f
                val px = p.xFraction * size.width + sway
                val py = yNorm * size.height * 0.72f
                val fade = sin((yNorm * PI).toDouble()).toFloat().coerceIn(0f, 1f)
                drawCircle(
                    color = EmpyrGoldSpecular.copy(alpha = p.alpha * fade),
                    radius = p.radius * density * 0.85f,
                    center = Offset(px, py)
                )
            }
        }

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
            Spacer(Modifier.height(20.dp))

            AnimatedVisibility(
                visible = visible,
                enter = fadeIn(tween(700)) + slideInVertically(tween(700)) { it / 5 }
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    MetallicEmblem3D(
                        size = 152.dp,
                        showLightSweep = true
                    )

                    Spacer(Modifier.height(24.dp))

                    MetallicShimmerText(
                        text = "EMPYR CONNECT",
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontFamily = CinzelFontFamily,
                            fontSize = 32.sp,
                            letterSpacing = 2.6.sp,
                            fontWeight = FontWeight.Black
                        ),
                        textAlign = TextAlign.Center,
                        durationMillis = 3200,
                        boldEmboss = true
                    )

                    Spacer(Modifier.height(6.dp))
                    MetallicShimmerText(
                        text = "EMPYR INTERNATIONAL",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = CinzelFontFamily,
                            fontSize = 17.sp,
                            letterSpacing = 2.1.sp,
                            fontWeight = FontWeight.Black
                        ),
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        durationMillis = 3400,
                        boldEmboss = true
                    )

                    Spacer(Modifier.height(14.dp))

                    Text(
                        text = "TOGETHER WE RISE.",
                        style = MaterialTheme.typography.labelLarge.copy(
                            letterSpacing = 2.4.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = EmpyrIvory.copy(alpha = 0.9f),
                        textAlign = TextAlign.Center
                    )
                }
            }

            Spacer(Modifier.height(48.dp))

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                errorMessage?.let { msg ->
                    EmpyrErrorBanner(message = msg)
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
                                val normalized = msg.trim().lowercase()
                                val isCancellationNotice =
                                    ("request canceled" in normalized || "request cancelled" in normalized) &&
                                        ("empyr connect" in normalized || "credential" in normalized || "sign-in" in normalized)
                                if (!isCancellationNotice) errorMessage = msg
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

                Text(
                    text = "VERIFIED MEMBER ACCESS",
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 2.sp),
                    color = EmpyrSilverLight.copy(alpha = 0.65f),
                    textAlign = TextAlign.Center
                )
            }

            Spacer(Modifier.height(24.dp))

            Text(
                text = "Powered by EMPYR INTERNATIONAL.",
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp),
                color = EmpyrSilverDark,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(10.dp))
        }
    }
}
