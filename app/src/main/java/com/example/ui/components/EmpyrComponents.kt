package com.example.ui.components

import android.provider.Settings
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.UserProfile
import com.example.ui.theme.CinzelFontFamily
import com.example.ui.theme.EmpyrCard
import com.example.ui.theme.EmpyrCardElevated
import com.example.ui.theme.EmpyrCardSheen
import com.example.ui.theme.EmpyrDivider
import com.example.ui.theme.EmpyrGold
import com.example.ui.theme.EmpyrGoldBevelGradient
import com.example.ui.theme.EmpyrGoldBright
import com.example.ui.theme.EmpyrGoldContainer
import com.example.ui.theme.EmpyrGoldDeep
import com.example.ui.theme.EmpyrGoldGradient
import com.example.ui.theme.EmpyrGoldMuted
import com.example.ui.theme.EmpyrGoldShadow
import com.example.ui.theme.EmpyrGoldSpecular
import com.example.ui.theme.EmpyrGraySecondary
import com.example.ui.theme.EmpyrGrayTertiary
import com.example.ui.theme.EmpyrInfo
import com.example.ui.theme.EmpyrInfoBg
import com.example.ui.theme.EmpyrIvory
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.EmpyrMetallicSurfaceGradient
import com.example.ui.theme.EmpyrObsidian
import com.example.ui.theme.EmpyrRichBlack
import com.example.ui.theme.EmpyrSilverBevel
import com.example.ui.theme.EmpyrSilverBevelGradient
import com.example.ui.theme.EmpyrSilverDark
import com.example.ui.theme.EmpyrSilverLight
import com.example.ui.theme.EmpyrSuccess
import com.example.ui.theme.EmpyrSuccessBg
import com.example.ui.theme.EmpyrUrgent
import com.example.ui.theme.EmpyrUrgentBg
import com.example.ui.theme.EmpyrWarning
import com.example.ui.theme.EmpyrWarningBg
import com.example.ui.theme.EmpyrWhite
import com.example.ui.theme.empyrGoldTextColor
import com.example.ui.theme.empyrPrimaryTextColor
import com.example.ui.theme.empyrIvoryTextColor
import com.example.ui.theme.empyrSecondaryTextColor

@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        try {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        } catch (_: Exception) {
            false
        }
    }
}

@Composable
fun AsyncBannerImage(
    @DrawableRes resId: Int,
    contentDescription: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    allowHardware: Boolean = true
) {
    val context = LocalContext.current
    val previewPainter = if (LocalInspectionMode.current) painterResource(resId) else null
    val imageModel = if (allowHardware) resId else {
        ImageRequest.Builder(context)
            .data(resId)
            .allowHardware(false)
            .build()
    }
    AsyncImage(
        model = imageModel,
        contentDescription = contentDescription,
        placeholder = previewPainter,
        error = previewPainter,
        modifier = modifier,
        contentScale = contentScale
    )
}

/**
 * Animated metallic gold light-sweep title typography.
 * Respects Android reduced-motion settings automatically.
 */
@Composable
fun MetallicShimmerText(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    textAlign: TextAlign = TextAlign.Start,
    maxLines: Int = 2,
    durationMillis: Int = 3400,
    boldEmboss: Boolean = false
) {
    val reducedMotion = rememberReducedMotion()
    val density = androidx.compose.ui.platform.LocalDensity.current.density
    val shimmerBrush = if (reducedMotion) {
        Brush.linearGradient(
            colors = listOf(EmpyrGold, EmpyrGoldBright, EmpyrGold),
            start = Offset(0f, 0f),
            end = Offset(600f, 80f)
        )
    } else {
        val transition = rememberInfiniteTransition(label = "gold_title_sweep")
        val progress by transition.animateFloat(
            initialValue = -0.6f,
            targetValue = 1.6f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = durationMillis, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "gold_sweep_offset"
        )
        Brush.linearGradient(
            colors = listOf(
                EmpyrGold,
                EmpyrGoldBright,
                EmpyrGoldSpecular,
                EmpyrGoldBright,
                EmpyrGold
            ),
            start = Offset(progress * 900f - 280f, 0f),
            end = Offset(progress * 900f + 260f, 120f)
        )
    }

    if (boldEmboss) {
        val fontSizeVal = if (style.fontSize.value > 0f) style.fontSize.value else 22f
        val strokePx = (fontSizeVal * 0.045f * density).coerceIn(1.2f, 4.2f)
        Box(modifier = modifier) {
            // Deeper dark extrusion gives the lettering a clearly raised 3D edge.
            Text(
                text = text,
                style = style.copy(
                    color = Color(0xFF120B03),
                    drawStyle = Stroke(
                        width = strokePx * 2.0f,
                        join = androidx.compose.ui.graphics.StrokeJoin.Round
                    )
                ),
                modifier = Modifier.offset(y = 2.4.dp),
                textAlign = textAlign,
                maxLines = maxLines,
                overflow = TextOverflow.Ellipsis
            )
            // Sculpted bold thickening stroke in the same animated metallic gold brush
            Text(
                text = text,
                style = style.copy(
                    brush = shimmerBrush,
                    drawStyle = Stroke(
                        width = strokePx,
                        join = androidx.compose.ui.graphics.StrokeJoin.Round
                    )
                ),
                textAlign = textAlign,
                maxLines = maxLines,
                overflow = TextOverflow.Ellipsis
            )
            // Crisp metallic gold fill face
            Text(
                text = text,
                style = style.copy(brush = shimmerBrush),
                textAlign = textAlign,
                maxLines = maxLines,
                overflow = TextOverflow.Ellipsis
            )
        }
    } else {
        Text(
            text = text,
            style = style.copy(brush = shimmerBrush),
            modifier = modifier,
            textAlign = textAlign,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Official EMPYR emblem preserved intact inside a 3D brushed dark-silver & champagne-gold bezel
 * with subtle reflective metallic light sweep.
 */
@Composable
fun MetallicEmblem3D(
    size: Dp,
    modifier: Modifier = Modifier,
    showLightSweep: Boolean = true,
    ringWidth: Dp = 3.dp,
    allowHardwareImages: Boolean = true
) {
    val reducedMotion = rememberReducedMotion()
    val sweepProgress = if (showLightSweep && !reducedMotion) {
        val transition = rememberInfiniteTransition(label = "emblem_sheen")
        transition.animateFloat(
            initialValue = -1.2f,
            targetValue = 2.2f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 4200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "emblem_sheen_pos"
        ).value
    } else {
        -2f
    }

    Box(
        modifier = modifier
            .size(size)
            .shadow(
                elevation = if (size >= 80.dp) 14.dp else 4.dp,
                shape = CircleShape,
                ambientColor = Color.Black.copy(alpha = 0.85f),
                spotColor = Color.Black.copy(alpha = 0.9f)
            )
            .clip(CircleShape),
        contentAlignment = Alignment.Center
    ) {
        // Original official EMPYR artwork preserved uncropped, undistorted, and un-recolored
        AsyncBannerImage(
            resId = R.drawable.ic_empyr_original,
            contentDescription = "Official EMPYR INTERNATIONAL emblem",
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape),
            contentScale = ContentScale.Fit,
            allowHardware = allowHardwareImages
        )

        // Subtle moving metallic specular reflection
        if (showLightSweep && !reducedMotion) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
            ) {
                val cx = size.toPx() * sweepProgress
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.Transparent,
                            EmpyrGoldSpecular.copy(alpha = 0.18f),
                            Color.White.copy(alpha = 0.12f),
                            Color.Transparent
                        ),
                        start = Offset(cx - this.size.width * 0.4f, 0f),
                        end = Offset(cx + this.size.width * 0.15f, this.size.height)
                    )
                )
            }
        }
    }
}

@Composable
fun GoldHairlineDivider(
    modifier: Modifier = Modifier,
    strong: Boolean = false
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(
                if (strong) {
                    Brush.horizontalGradient(
                        listOf(Color.Transparent, EmpyrGoldBright.copy(alpha = 0.8f), EmpyrSilverLight.copy(alpha = 0.5f), Color.Transparent)
                    )
                } else {
                    Brush.horizontalGradient(
                        listOf(EmpyrDivider.copy(alpha = 0.2f), EmpyrSilverDark.copy(alpha = 0.45f), EmpyrDivider.copy(alpha = 0.2f))
                    )
                }
            )
    )
}

@Composable
fun EmpyrTopBar(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    trailing: @Composable () -> Unit = {}
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(EmpyrCard.copy(alpha = 0.72f), EmpyrObsidian.copy(alpha = 0f))
                )
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onBack != null) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .shadow(3.dp, CircleShape)
                        .clip(CircleShape)
                        .background(EmpyrMetallicSurfaceGradient)
                        .border(1.dp, EmpyrGoldMuted.copy(alpha = 0.55f), CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Navigate back",
                        tint = empyrGoldTextColor(),
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title.uppercase(),
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = CinzelFontFamily,
                        fontSize = 20.sp,
                        letterSpacing = 1.5.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = empyrGoldTextColor(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!subtitle.isNullOrBlank()) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = InterFontFamily,
                            letterSpacing = 0.25.sp
                        ),
                        color = empyrSecondaryTextColor().copy(alpha = 0.88f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            trailing()
        }
        GoldHairlineDivider(strong = false)
    }
}

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(16.dp)
                    .background(EmpyrGoldGradient, RoundedCornerShape(2.dp))
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = CinzelFontFamily,
                    letterSpacing = 1.4.sp
                ),
                color = empyrIvoryTextColor()
            )
        }
        if (actionLabel != null && onAction != null) {
            Box(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onAction)
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = actionLabel.uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = empyrGoldTextColor()
                )
            }
        }
    }
}

/**
 * 3D elevated luxury card with charcoal metallic surface, dark-silver/gold beveled border,
 * subtle specular top rim, and tactile press feedback when clickable.
 */
@Composable
fun EmpyrSurfaceCard(
    modifier: Modifier = Modifier,
    featured: Boolean = false,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    goldAccent: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(18.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed && onClick != null) 0.985f else 1f,
        animationSpec = spring(stiffness = 700f, dampingRatio = 0.72f),
        label = "card_press_scale"
    )
    val pressOffsetY by animateFloatAsState(
        targetValue = if (pressed && onClick != null) 2f else 0f,
        animationSpec = spring(stiffness = 700f, dampingRatio = 0.72f),
        label = "card_press_y"
    )

    val isDark = com.example.ui.theme.LocalEmpyrDarkTheme.current
    val cs = MaterialTheme.colorScheme
    val reducedMotion = rememberReducedMotion()
    val sheenTransition = rememberInfiniteTransition(label = "featured_card_sheen")
    val sheenProgress by sheenTransition.animateFloat(
        initialValue = -0.75f,
        targetValue = 1.75f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "featured_card_sheen_progress"
    )
    val cardSheen = if (reducedMotion) {
        Brush.linearGradient(
            colors = listOf(
                Color.Transparent,
                EmpyrGoldSpecular.copy(alpha = 0.34f),
                Color.White.copy(alpha = 0.12f),
                EmpyrGoldBright.copy(alpha = 0.18f),
                Color.Transparent
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                Color.Transparent,
                EmpyrGoldSpecular.copy(alpha = 0.62f),
                Color.White.copy(alpha = 0.24f),
                EmpyrGoldBright.copy(alpha = 0.34f),
                Color.Transparent
            ),
            start = Offset(sheenProgress * 1100f - 500f, 0f),
            end = Offset(sheenProgress * 1100f + 220f, 900f)
        )
    }
    val border = if (featured || goldAccent) {
        BorderStroke(
            1.dp,
            Brush.linearGradient(
                listOf(EmpyrGoldBright.copy(alpha = 0.85f), EmpyrSilverDark.copy(alpha = 0.4f), EmpyrGoldDeep.copy(alpha = 0.7f))
            )
        )
    } else if (isDark) {
        BorderStroke(
            1.dp,
            Brush.linearGradient(
                listOf(EmpyrSilverLight.copy(alpha = 0.22f), EmpyrDivider, Color(0xFF141414))
            )
        )
    } else {
        BorderStroke(1.dp, cs.outlineVariant)
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
                translationY = pressOffsetY * density
            }
            .shadow(
                elevation = if (featured || goldAccent) 8.dp else if (isDark) 4.dp else 2.dp,
                shape = shape,
                ambientColor = if (featured || goldAccent) EmpyrGold.copy(alpha = 0.25f) else Color.Black.copy(alpha = if (isDark) 0.7f else 0.14f),
                spotColor = if (featured || goldAccent) EmpyrGold.copy(alpha = 0.28f) else Color.Black.copy(alpha = if (isDark) 0.7f else 0.14f)
            )
            .clip(shape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = androidx.compose.material3.ripple(color = empyrGoldTextColor().copy(alpha = 0.25f)),
                        onClick = onClick
                    )
                } else {
                    Modifier
                }
            ),
        shape = shape,
        color = if (isDark) EmpyrCard else cs.surface,
        border = border,
        tonalElevation = 0.dp
    ) {
        Box(
            modifier = if (isDark) {
                Modifier.background(EmpyrMetallicSurfaceGradient)
            } else {
                Modifier.background(cs.surface)
            }
        ) {
            if (featured && isDark) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(EmpyrCardSheen)
                        .background(cardSheen)
                )
            }
            if (isDark) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(
                            Brush.horizontalGradient(
                                if (featured || goldAccent) listOf(Color.Transparent, EmpyrGoldSpecular.copy(alpha = 0.45f), Color.Transparent)
                                else listOf(Color.Transparent, EmpyrSilverLight.copy(alpha = 0.16f), Color.Transparent)
                            )
                        )
                )
            }
            Column(
                modifier = Modifier.padding(contentPadding),
                content = content
            )
        }
    }
}

@Composable
fun StatusPill(
    label: String,
    modifier: Modifier = Modifier,
    tone: StatusTone = StatusTone.GOLD
) {
    val (bg, fg, border) = when (tone) {
        StatusTone.GOLD -> Triple(EmpyrGoldContainer, EmpyrGoldBright, EmpyrGold.copy(alpha = 0.5f))
        StatusTone.SUCCESS -> Triple(EmpyrSuccessBg, EmpyrSuccess, EmpyrSuccess.copy(alpha = 0.45f))
        StatusTone.WARNING -> Triple(EmpyrWarningBg, EmpyrWarning, EmpyrWarning.copy(alpha = 0.45f))
        StatusTone.URGENT -> Triple(EmpyrUrgentBg, EmpyrUrgent, EmpyrUrgent.copy(alpha = 0.45f))
        StatusTone.INFO -> Triple(EmpyrInfoBg, EmpyrInfo, EmpyrInfo.copy(alpha = 0.45f))
        StatusTone.NEUTRAL -> Triple(EmpyrCardElevated, EmpyrSilverLight, EmpyrSilverDark.copy(alpha = 0.4f))
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = bg,
        border = BorderStroke(0.75.dp, border)
    ) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = fg,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            maxLines = 1
        )
    }
}

enum class StatusTone { GOLD, SUCCESS, WARNING, URGENT, INFO, NEUTRAL }

fun statusToneFor(value: String): StatusTone = when (value.uppercase()) {
    "ACTIVE", "PUBLISHED", "CHECKED_IN", "HONORARY", "FOUNDER", "CO-FOUNDER" -> StatusTone.SUCCESS
    "PENDING", "CHARTERING", "IMPORTANT", "WARNING" -> StatusTone.WARNING
    "URGENT", "SUSPENDED", "CANCELLED" -> StatusTone.URGENT
    "COMMANDER", "ADMIN", "OFFICER", "EXECUTIVE", "REGISTERED" -> StatusTone.GOLD
    "COMPLETED", "DRAFT", "ARCHIVED" -> StatusTone.NEUTRAL
    else -> StatusTone.INFO
}

@Composable
fun MemberAvatarBadge(
    initials: String,
    size: Dp = 46.dp,
    highlightGold: Boolean = false,
    photoData: String? = null,
    modifier: Modifier = Modifier
) {
    val photoBitmap = remember(photoData) { decodeBase64ToBitmap(photoData) }
    Box(
        modifier = modifier
            .size(size)
            .shadow(4.dp, CircleShape)
            .clip(CircleShape)
            .background(
                Brush.linearGradient(
                    if (highlightGold) listOf(EmpyrGoldBright, EmpyrGold, EmpyrGoldDeep)
                    else listOf(Color(0xFF2D2D2D), Color(0xFF151515))
                )
            )
            .border(
                width = if (highlightGold) 1.5.dp else 1.dp,
                brush = if (highlightGold) {
                    Brush.linearGradient(listOf(EmpyrGoldSpecular, EmpyrGoldDeep))
                } else {
                    Brush.linearGradient(listOf(EmpyrGold.copy(alpha = 0.7f), EmpyrSilverDark.copy(alpha = 0.4f)))
                },
                shape = CircleShape
            ),
        contentAlignment = Alignment.Center
    ) {
        if (photoBitmap != null) {
            Image(
                bitmap = photoBitmap.asImageBitmap(),
                contentDescription = "Member profile photo",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = initials.ifBlank { "EC" }.take(2).uppercase(),
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = CinzelFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = if (highlightGold) EmpyrObsidian else EmpyrGoldBright
            )
        }
    }
}

/**
 * Tactile 3D beveled metallic gold primary button with underside shadow lip, top specular rim,
 * and smooth spring press-down animation.
 */
@Composable
fun MetallicGoldButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    icon: ImageVector? = null
) {
    val interactive = enabled && !loading
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val lipHeight = 4.dp
    val pressTravel by animateFloatAsState(
        targetValue = if (pressed && interactive) 3f else 0f,
        animationSpec = spring(stiffness = 900f, dampingRatio = 0.65f),
        label = "gold_btn_press"
    )
    val shape = RoundedCornerShape(13.dp)

    Box(
        modifier = modifier
            .heightIn(min = 54.dp)
            .padding(bottom = lipHeight)
    ) {
        // Bottom 3D bevel lip
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(y = lipHeight)
                .shadow(
                    elevation = if (pressed) 2.dp else 10.dp,
                    shape = shape,
                    ambientColor = EmpyrGold.copy(alpha = 0.45f),
                    spotColor = EmpyrGoldBright.copy(alpha = 0.45f)
                )
                .clip(shape)
                .background(if (interactive) EmpyrGoldShadow else Color(0xFF1D1D1D))
        )

        // Beveled metallic gold face
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .graphicsLayer { translationY = pressTravel * density }
                .clip(shape)
                .background(
                    if (interactive) EmpyrGoldBevelGradient
                    else Brush.verticalGradient(listOf(EmpyrCardElevated, EmpyrCard))
                )
                .border(
                    width = 1.dp,
                    brush = if (interactive) {
                        Brush.verticalGradient(listOf(EmpyrGoldSpecular.copy(alpha = 0.85f), EmpyrGoldDeep))
                    } else {
                        Brush.verticalGradient(listOf(EmpyrDivider, EmpyrDivider))
                    },
                    shape = shape
                )
                .clickable(
                    enabled = interactive,
                    interactionSource = interactionSource,
                    indication = androidx.compose.material3.ripple(color = EmpyrObsidian.copy(alpha = 0.25f)),
                    onClick = onClick
                ),
            contentAlignment = Alignment.Center
        ) {
            // Top chrome/gold bevel highlight line
            if (interactive) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 1.dp)
                        .height(1.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color.Transparent, EmpyrGoldSpecular.copy(alpha = 0.9f), Color.Transparent)
                            )
                        )
                )
            }
            Row(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                if (loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = EmpyrObsidian,
                        strokeWidth = 2.2.dp
                    )
                } else {
                    if (icon != null) {
                        Icon(
                            icon,
                            contentDescription = null,
                            tint = if (interactive) EmpyrObsidian else EmpyrGrayTertiary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(
                        text = text.uppercase(),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.1.sp
                        ),
                        color = if (interactive) EmpyrObsidian else EmpyrGrayTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Tactile 3D dark-charcoal & brushed-silver secondary button.
 */
@Composable
fun OutlinedGoldButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val lipHeight = 3.dp
    val pressTravel by animateFloatAsState(
        targetValue = if (pressed && enabled) 2.5f else 0f,
        animationSpec = spring(stiffness = 900f, dampingRatio = 0.65f),
        label = "silver_btn_press"
    )
    val shape = RoundedCornerShape(13.dp)

    Box(
        modifier = modifier
            .heightIn(min = 51.dp)
            .padding(bottom = lipHeight)
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .offset(y = lipHeight)
                .clip(shape)
                .background(Color(0xFF0C0C0C))
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .graphicsLayer { translationY = pressTravel * density }
                .clip(shape)
                .background(Brush.verticalGradient(listOf(EmpyrCardElevated, EmpyrRichBlack)))
                .border(
                    width = 1.dp,
                    brush = if (enabled) {
                        Brush.linearGradient(listOf(EmpyrSilverLight.copy(alpha = 0.5f), EmpyrGold.copy(alpha = 0.55f), EmpyrSilverDark.copy(alpha = 0.4f)))
                    } else {
                        Brush.linearGradient(listOf(EmpyrDivider, EmpyrDivider))
                    },
                    shape = shape
                )
                .clickable(
                    enabled = enabled,
                    interactionSource = interactionSource,
                    indication = androidx.compose.material3.ripple(color = empyrGoldTextColor().copy(alpha = 0.25f)),
                    onClick = onClick
                ),
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                if (icon != null) {
                    Icon(
                        icon,
                        contentDescription = null,
                        tint = if (enabled) EmpyrGoldBright else EmpyrGrayTertiary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    text = text.uppercase(),
                    style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.sp),
                    color = if (enabled) EmpyrIvory else EmpyrGrayTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Full-screen branded EMPYR CONNECT loading splash.
 */
@Composable
fun EmpyrLoadingScreen(label: String = "") {
    FlowingGoldLoadingScreen()
}

@Composable
fun EmpyrEmptyState(
    icon: ImageVector,
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 36.dp, horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(EmpyrGoldContainer)
                .border(1.dp, EmpyrGold.copy(alpha = 0.5f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = empyrGoldTextColor(), modifier = Modifier.size(28.dp))
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            color = empyrIvoryTextColor(),
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = empyrSecondaryTextColor(),
            textAlign = TextAlign.Center
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(18.dp))
            OutlinedGoldButton(text = actionLabel, onClick = onAction)
        }
    }
}

@Composable
fun EmpyrLoadingBox(label: String = "Synchronizing EMPYR records...") {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        CircularProgressIndicator(
            color = empyrGoldTextColor(),
            trackColor = EmpyrSilverBevel,
            strokeWidth = 2.5.dp,
            modifier = Modifier.size(32.dp)
        )
        Spacer(Modifier.height(12.dp))
        Text(label, style = MaterialTheme.typography.bodySmall, color = empyrSecondaryTextColor())
    }
}

@Composable
fun EmpyrErrorBanner(message: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = EmpyrUrgentBg,
        border = BorderStroke(1.dp, EmpyrUrgent.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.ErrorOutline, contentDescription = "Error", tint = EmpyrUrgent, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Text(message, style = MaterialTheme.typography.bodySmall, color = empyrPrimaryTextColor())
        }
    }
}

/**
 * Interactive 3D front/back Digital Membership Card with embossed gold & brushed silver rim,
 * official uncropped EMPYR crest, and QR-style verification matrix.
 */
@Composable
fun DigitalMembershipCard(
    profile: UserProfile,
    flipped: Boolean,
    onFlip: () -> Unit,
    modifier: Modifier = Modifier
) {
    val reducedMotion = rememberReducedMotion()
    val rotation by animateFloatAsState(
        targetValue = if (flipped) 180f else 0f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 260f),
        label = "card_flip"
    )
    val sheenOffset = if (!reducedMotion && !flipped) {
        val transition = rememberInfiniteTransition(label = "card_metallic_sheen")
        transition.animateFloat(
            initialValue = -0.8f,
            targetValue = 1.8f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2400, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "card_sheen_x"
        ).value
    } else -2f

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1.586f)
            .graphicsLayer {
                rotationY = rotation
                cameraDistance = 14f * density
            }
            .shadow(
                elevation = 16.dp,
                shape = RoundedCornerShape(20.dp),
                ambientColor = EmpyrGold.copy(alpha = 0.35f),
                spotColor = EmpyrGoldBright.copy(alpha = 0.3f)
            )
            .clip(RoundedCornerShape(20.dp))
            .border(
                width = 1.5.dp,
                brush = Brush.linearGradient(listOf(EmpyrGoldBright, EmpyrSilverLight.copy(alpha = 0.55f), EmpyrGoldDeep, EmpyrGold)),
                shape = RoundedCornerShape(20.dp)
            )
            .clickable(onClick = onFlip)
    ) {
        if (rotation <= 90f) {
            // Pure symmetrical brushed-obsidian metal card face (edge-to-edge, zero skew)
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF232323), Color(0xFF121212), EmpyrObsidian),
                        center = Offset(w * 0.5f, h * 0.48f),
                        radius = w * 0.72f
                    )
                )
                // Subtle horizontal brushed-metal grain
                val lineStep = 3.dp.toPx()
                var y = 0f
                while (y < h) {
                    drawLine(
                        color = Color.White.copy(alpha = 0.018f),
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 0.75f
                    )
                    y += lineStep
                }
                // Symmetrical mirrored gold filigree corner arcs
                val arcCount = 7
                val baseR = h * 0.34f
                val stepR = h * 0.048f
                val corners = listOf(
                    Offset(0f, 0f),
                    Offset(w, 0f),
                    Offset(0f, h),
                    Offset(w, h)
                )
                corners.forEach { corner ->
                    for (i in 0 until arcCount) {
                        val r = baseR + i * stepR
                        drawCircle(
                            color = if (i % 2 == 0) EmpyrGold.copy(alpha = 0.11f) else EmpyrSilverLight.copy(alpha = 0.06f),
                            radius = r,
                            center = corner,
                            style = Stroke(width = 0.9.dp.toPx())
                        )
                    }
                }
                // Crisp symmetrical inset metallic hairline frame
                val inset = 8.dp.toPx()
                drawRoundRect(
                    brush = Brush.linearGradient(
                        listOf(
                            EmpyrGoldBright.copy(alpha = 0.38f),
                            EmpyrSilverLight.copy(alpha = 0.16f),
                            EmpyrGold.copy(alpha = 0.28f),
                            EmpyrSilverLight.copy(alpha = 0.16f),
                            EmpyrGoldBright.copy(alpha = 0.38f)
                        )
                    ),
                    topLeft = Offset(inset, inset),
                    size = Size(w - inset * 2f, h - inset * 2f),
                    cornerRadius = CornerRadius(13.dp.toPx(), 13.dp.toPx()),
                    style = Stroke(width = 0.75.dp.toPx())
                )
                // Moving metallic specular light sheen
                if (!reducedMotion) {
                    val x = w * sheenOffset
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(Color.Transparent, EmpyrGoldSpecular.copy(alpha = 0.11f), Color.Transparent),
                            start = Offset(x - w * 0.24f, 0f),
                            end = Offset(x + w * 0.14f, h)
                        )
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "EMPYR INTERNATIONAL",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFamily = CinzelFontFamily,
                                letterSpacing = 1.6.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = empyrGoldTextColor(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Official Digital Membership Card",
                            style = MaterialTheme.typography.labelSmall,
                            color = empyrSecondaryTextColor().copy(alpha = 0.82f)
                        )
                    }
                    StatusPill(
                        label = profile.membershipStatus,
                        tone = statusToneFor(profile.membershipStatus)
                    )
                }

                // Member details + official golden EMPYR emblem (no profile picture, no QR on front)
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        GoldEmvChip(modifier = Modifier.size(width = 44.dp, height = 29.dp))
                        Text(
                            text = profile.publicScreenName,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold
                            ),
                            color = empyrPrimaryTextColor(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Column {
                            Text("MEMBER ID", style = MaterialTheme.typography.labelSmall, color = EmpyrSilverDark)
                            Text(
                                text = profile.memberId,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 0.8.sp
                                ),
                                color = empyrGoldTextColor(),
                                maxLines = 1
                            )
                        }
                        Text(
                            text = "EMPYR INTERNATIONAL",
                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.8.sp),
                            color = empyrSecondaryTextColor(),
                            maxLines = 1
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    MetallicEmblem3D(
                        size = 92.dp,
                        showLightSweep = true,
                        ringWidth = 2.dp,
                        allowHardwareImages = false
                    )
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { rotationY = 180f }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(Color(0xFF1F1F1F), Color(0xFF101010), EmpyrObsidian),
                            center = Offset(w * 0.5f, h * 0.5f),
                            radius = w * 0.72f
                        )
                    )
                    val inset = 8.dp.toPx()
                    drawRoundRect(
                        brush = Brush.linearGradient(
                            listOf(EmpyrGoldBright.copy(alpha = 0.35f), EmpyrSilverLight.copy(alpha = 0.16f), EmpyrGold.copy(alpha = 0.28f))
                        ),
                        topLeft = Offset(inset, inset),
                        size = Size(w - inset * 2f, h - inset * 2f),
                        cornerRadius = CornerRadius(13.dp.toPx(), 13.dp.toPx()),
                        style = Stroke(width = 0.75.dp.toPx())
                    )
                }
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // MANDATORY: Preserve original VERIFIED CREDENTIAL icon and exact wording on the back
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Verified,
                                contentDescription = "Verified credential",
                                tint = empyrGoldTextColor(),
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(7.dp))
                            Text(
                                text = "VERIFIED CREDENTIAL",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.2.sp
                                ),
                                color = empyrGoldTextColor()
                            )
                        }
                        Text(
                            text = "EST. ${profile.joinedYear}",
                            style = MaterialTheme.typography.labelMedium,
                            color = empyrSecondaryTextColor()
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("STANDING", style = MaterialTheme.typography.labelSmall, color = EmpyrSilverDark)
                            Text(profile.membershipStatus, style = MaterialTheme.typography.titleSmall, color = empyrIvoryTextColor())
                            Spacer(Modifier.height(10.dp))
                            Text("POSITION", style = MaterialTheme.typography.labelSmall, color = EmpyrSilverDark)
                            Text(profile.position.ifBlank { "Member" }, style = MaterialTheme.typography.titleSmall, color = empyrGoldTextColor())
                            Spacer(Modifier.height(10.dp))
                            Text("STARSHIP", style = MaterialTheme.typography.labelSmall, color = EmpyrSilverDark)
                            Text("EMPYR INTERNATIONAL", style = MaterialTheme.typography.labelMedium, color = empyrPrimaryTextColor())
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            val qrPayload = "empyrconnect://verify/${profile.verificationToken?.takeIf { it.isNotBlank() } ?: profile.memberId}"
                            RealQrCodeImage(
                                content = qrPayload,
                                contentDescription = "Scannable QR verification code for ${profile.publicScreenName}",
                                modifier = Modifier
                                    .size(88.dp)
                                    .border(1.5.dp, EmpyrGold, RoundedCornerShape(8.dp))
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = "SCAN TO VERIFY",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, letterSpacing = 0.8.sp),
                                color = empyrGoldTextColor()
                            )
                        }
                    }

                    Text(
                        text = "Powered by EMPYR INTERNATIONAL",
                        style = MaterialTheme.typography.labelSmall,
                        color = EmpyrSilverDark
                    )
                }
            }
        }
    }
}

@Composable
private fun GoldEmvChip(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val inset = 2.dp.toPx()
        // Monochrome contact pattern echoes the QR modules, finished with a metallic gold rim.
        drawRoundRect(
            brush = Brush.linearGradient(listOf(EmpyrGoldSpecular, EmpyrGoldBright, EmpyrGold, EmpyrGoldDeep)),
            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
        )
        drawRoundRect(
            brush = Brush.linearGradient(listOf(EmpyrGoldSpecular, EmpyrGoldBright, EmpyrGold, EmpyrGoldDeep)),
            topLeft = Offset(inset, inset),
            size = Size(w - inset * 2f, h - inset * 2f),
            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
        )
        val trace = EmpyrObsidian.copy(alpha = 0.82f)
        drawRoundRect(
            color = EmpyrGoldDeep.copy(alpha = 0.8f),
            topLeft = Offset(inset, inset),
            size = Size(w - inset * 2f, h - inset * 2f),
            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
            style = Stroke(width = 0.7.dp.toPx())
        )
        drawLine(trace, Offset(w * 0.34f, inset), Offset(w * 0.34f, h - inset), strokeWidth = 1.dp.toPx())
        drawLine(trace, Offset(w * 0.66f, inset), Offset(w * 0.66f, h - inset), strokeWidth = 1.dp.toPx())
        drawLine(trace, Offset(inset, h * 0.5f), Offset(w - inset, h * 0.5f), strokeWidth = 1.dp.toPx())
        drawLine(trace, Offset(w * 0.18f, h * 0.25f), Offset(w * 0.82f, h * 0.25f), strokeWidth = 0.7.dp.toPx())
        drawLine(trace, Offset(w * 0.18f, h * 0.75f), Offset(w * 0.82f, h * 0.75f), strokeWidth = 0.7.dp.toPx())
    }
}

@Composable
private fun CredentialSealMatrix(seed: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = empyrIvoryTextColor(),
        border = BorderStroke(1.5.dp, EmpyrGold)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp)
        ) {
            val grid = 9
            val cell = size.width / grid
            val hash = seed.hashCode()
            fun drawFinder(r0: Int, c0: Int) {
                for (r in 0..2) for (c in 0..2) {
                    if (r == 1 && c == 1) continue
                    drawRect(
                        color = EmpyrObsidian,
                        topLeft = Offset((c0 + c) * cell + 0.5f, (r0 + r) * cell + 0.5f),
                        size = Size(cell - 1f, cell - 1f)
                    )
                }
            }
            drawFinder(0, 0)
            drawFinder(0, grid - 3)
            drawFinder(grid - 3, 0)
            for (r in 0 until grid) {
                for (c in 0 until grid) {
                    val inFinder = (r < 3 && c < 3) || (r < 3 && c >= grid - 3) || (r >= grid - 3 && c < 3)
                    if (inFinder) continue
                    val bit = ((hash xor (r * 31 + c * 17)) and 1) == 1
                    val centerGold = r == grid / 2 && c == grid / 2
                    if (bit || centerGold) {
                        drawRect(
                            color = if (centerGold) EmpyrGold else EmpyrObsidian,
                            topLeft = Offset(c * cell + 0.5f, r * cell + 0.5f),
                            size = Size(cell - 1f, cell - 1f)
                        )
                    }
                }
            }
        }
    }
}
