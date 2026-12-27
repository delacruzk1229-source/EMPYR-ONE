package com.example.ui.components

import com.example.ui.theme.empyrGoldTextColor
import com.example.ui.theme.empyrPrimaryTextColor
import com.example.ui.theme.empyrIvoryTextColor
import com.example.ui.theme.empyrSecondaryTextColor
import com.example.ui.theme.empyrBaseGoldTextColor

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CinzelFontFamily
import com.example.ui.theme.EmpyrGold
import com.example.ui.theme.EmpyrGoldBright
import com.example.ui.theme.EmpyrGoldDeep
import com.example.ui.theme.EmpyrGoldSpecular
import com.example.ui.theme.EmpyrIvory
import com.example.ui.theme.EmpyrObsidian
import com.example.ui.theme.InterFontFamily
import kotlin.math.PI
import kotlin.math.sin

/**
 * Luxurious animated flowing metallic-gold loading screen.
 * Displays ONLY: EMPYR INTERNATIONAL, non-italic TOGETHER WE RISE., and a loading indicator.
 * No logo, no emblem, no tiger, no crown, no extra decorations.
 */
@Composable
fun FlowingGoldLoadingScreen(
    errorMessage: String? = null,
    onRetry: (() -> Unit)? = null
) {
    val reducedMotion = rememberReducedMotion()
    val phase = if (!reducedMotion) {
        val transition = rememberInfiniteTransition(label = "flowing_gold_ribbons")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 12000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "ribbon_phase"
        ).value
    } else {
        0.22f
    }

    val sheenPos = if (!reducedMotion) {
        val transition = rememberInfiniteTransition(label = "ribbon_sheen")
        transition.animateFloat(
            initialValue = -0.3f,
            targetValue = 1.3f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 6400, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "sheen_pos"
        ).value
    } else {
        0.5f
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(EmpyrObsidian),
        contentAlignment = Alignment.Center
    ) {
        // Luxurious flowing metallic-gold ribbons, wave curves & luminous light trails
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val tau = (2.0 * PI).toFloat()

            // Rich warm obsidian ambient glow
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF281E0B), Color(0xFF141008), EmpyrObsidian),
                    center = Offset(w * 0.5f, h * 0.46f),
                    radius = maxOf(w, h) * 0.72f
                )
            )

            // Soft moving metallic aura behind ribbon field
            val auraCenter = Offset(w * sheenPos, h * (0.35f + 0.12f * sin(phase * tau)))
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(EmpyrGold.copy(alpha = 0.22f), Color.Transparent),
                    center = auraCenter,
                    radius = w * 0.65f
                ),
                radius = w * 0.65f,
                center = auraCenter
            )

            // Helper to draw a silky metallic ribbon wave
            fun drawGoldRibbon(
                baseYFraction: Float,
                amplitudeDp: Float,
                thicknessDp: Float,
                freq: Float,
                phaseShift: Float,
                alpha: Float,
                brightBand: Boolean = false
            ) {
                val baseY = h * baseYFraction
                val amp = amplitudeDp * density
                val steps = 48
                val path = Path()
                for (i in 0..steps) {
                    val t = i.toFloat() / steps
                    val x = -w * 0.05f + t * w * 1.1f
                    val y = baseY + sin((t * freq + phase + phaseShift) * tau) * amp +
                        sin((t * (freq * 0.5f) - phase * 0.6f + phaseShift) * tau) * (amp * 0.42f)
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }

                val ribbonBrush = Brush.linearGradient(
                    colorStops = arrayOf(
                        0.0f to EmpyrGoldDeep.copy(alpha = alpha * 0.15f),
                        (sheenPos - 0.25f).coerceIn(0.05f, 0.75f) to EmpyrGold.copy(alpha = alpha * 0.75f),
                        sheenPos.coerceIn(0.15f, 0.85f) to (if (brightBand) EmpyrGoldSpecular else EmpyrGoldBright).copy(alpha = alpha),
                        (sheenPos + 0.25f).coerceIn(0.25f, 0.95f) to EmpyrGold.copy(alpha = alpha * 0.7f),
                        1.0f to EmpyrGoldDeep.copy(alpha = alpha * 0.18f)
                    ),
                    start = Offset(0f, baseY - amp),
                    end = Offset(w, baseY + amp)
                )

                drawPath(
                    path = path,
                    brush = ribbonBrush,
                    style = Stroke(width = thicknessDp * density, cap = StrokeCap.Round)
                )
            }

            // Upper silky ribbon cascade (framing top area away from central title)
            drawGoldRibbon(0.12f, 34f, 18f, 1.0f, 0.00f, 0.14f)
            drawGoldRibbon(0.15f, 28f, 6f, 1.15f, 0.12f, 0.34f, brightBand = true)
            drawGoldRibbon(0.19f, 24f, 2.2f, 1.25f, 0.25f, 0.55f, brightBand = true)
            drawGoldRibbon(0.23f, 32f, 1.2f, 0.9f, 0.41f, 0.32f)

            // Sweeping mid-diagonal silky ribbons framing sides softly
            drawGoldRibbon(0.32f, 44f, 1.0f, 0.8f, 0.65f, 0.18f)
            drawGoldRibbon(0.68f, 42f, 1.0f, 0.85f, 0.18f, 0.20f)

            // Lower silky gold ribbon waves
            drawGoldRibbon(0.76f, 30f, 20f, 1.05f, 0.30f, 0.14f)
            drawGoldRibbon(0.80f, 26f, 6.5f, 1.1f, 0.48f, 0.36f, brightBand = true)
            drawGoldRibbon(0.84f, 22f, 2.4f, 1.2f, 0.62f, 0.58f, brightBand = true)
            drawGoldRibbon(0.88f, 28f, 1.3f, 0.95f, 0.78f, 0.34f)
            drawGoldRibbon(0.92f, 18f, 10f, 0.85f, 0.90f, 0.12f)

            // Center dark-obsidian soft radial cushion so typography always stays razor crisp
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xD9080808), Color(0x88080808), Color.Transparent),
                    center = Offset(w * 0.5f, h * 0.5f),
                    radius = w * 0.62f
                ),
                radius = w * 0.62f,
                center = Offset(w * 0.5f, h * 0.5f)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            MetallicShimmerText(
                text = "EMPYR\nINTERNATIONAL",
                style = MaterialTheme.typography.displayLarge.copy(
                    fontFamily = CinzelFontFamily,
                    fontWeight = FontWeight.Black,
                    fontSize = 31.sp,
                    lineHeight = 38.sp,
                    letterSpacing = 2.6.sp
                ),
                textAlign = TextAlign.Center,
                maxLines = 2,
                durationMillis = 3200,
                boldEmboss = true
            )

            Spacer(Modifier.height(14.dp))

            Text(
                text = "TOGETHER WE RISE.",
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontStyle = FontStyle.Normal,
                    fontSize = 14.sp,
                    letterSpacing = 3.sp
                ),
                color = empyrIvoryTextColor().copy(alpha = 0.9f),
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(34.dp))

            if (errorMessage != null) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF281212))
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = empyrIvoryTextColor(),
                        textAlign = TextAlign.Center
                    )
                }
                if (onRetry != null) {
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = onRetry,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EmpyrGold,
                            contentColor = EmpyrObsidian
                        ),
                        modifier = Modifier.width(160.dp)
                    ) {
                        Text("Retry", fontFamily = InterFontFamily, fontWeight = FontWeight.SemiBold)
                    }
                }
            } else {
                CircularProgressIndicator(
                    modifier = Modifier.size(30.dp),
                    color = empyrGoldTextColor(),
                    trackColor = EmpyrGoldDeep.copy(alpha = 0.25f),
                    strokeWidth = 2.6.dp
                )
            }
        }
    }
}
