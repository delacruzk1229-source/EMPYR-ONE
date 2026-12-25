package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.UserProfile
import com.example.ui.theme.CinzelFontFamily
import com.example.ui.theme.EmpyrCard
import com.example.ui.theme.EmpyrCardElevated
import com.example.ui.theme.EmpyrCardSheen
import com.example.ui.theme.EmpyrDivider
import com.example.ui.theme.EmpyrDividerStrong
import com.example.ui.theme.EmpyrGold
import com.example.ui.theme.EmpyrGoldBright
import com.example.ui.theme.EmpyrGoldContainer
import com.example.ui.theme.EmpyrGoldDeep
import com.example.ui.theme.EmpyrGoldGradient
import com.example.ui.theme.EmpyrGraySecondary
import com.example.ui.theme.EmpyrGrayTertiary
import com.example.ui.theme.EmpyrInfo
import com.example.ui.theme.EmpyrInfoBg
import com.example.ui.theme.EmpyrIvory
import com.example.ui.theme.EmpyrObsidian
import com.example.ui.theme.EmpyrSuccess
import com.example.ui.theme.EmpyrSuccessBg
import com.example.ui.theme.EmpyrUrgent
import com.example.ui.theme.EmpyrUrgentBg
import com.example.ui.theme.EmpyrWarning
import com.example.ui.theme.EmpyrWarningBg
import com.example.ui.theme.EmpyrWhite

@Composable
fun AsyncBannerImage(
    @DrawableRes resId: Int,
    contentDescription: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    val previewPainter = if (LocalInspectionMode.current) painterResource(resId) else null
    AsyncImage(
        model = resId,
        contentDescription = contentDescription,
        placeholder = previewPainter,
        error = previewPainter,
        modifier = modifier,
        contentScale = contentScale
    )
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
                        listOf(Color.Transparent, EmpyrGold.copy(alpha = 0.7f), Color.Transparent)
                    )
                } else {
                    Brush.horizontalGradient(
                        listOf(EmpyrDivider.copy(alpha = 0.3f), EmpyrDivider, EmpyrDivider.copy(alpha = 0.3f))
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
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(EmpyrCard)
                    .border(1.dp, EmpyrDivider, CircleShape)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Navigate back",
                    tint = EmpyrGoldBright,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.headlineMedium,
                color = EmpyrIvory,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = EmpyrGraySecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        trailing()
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
                color = EmpyrIvory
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
                    color = EmpyrGoldBright
                )
            }
        }
    }
}

@Composable
fun EmpyrSurfaceCard(
    modifier: Modifier = Modifier,
    featured: Boolean = false,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(16.dp)
    val border = if (featured) {
        BorderStroke(1.dp, Brush.linearGradient(listOf(EmpyrGoldBright.copy(alpha = 0.7f), EmpyrGoldDeep.copy(alpha = 0.5f))))
    } else {
        BorderStroke(1.dp, EmpyrDivider)
    }
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = shape,
        color = EmpyrCard,
        border = border,
        tonalElevation = if (featured) 4.dp else 1.dp
    ) {
        Column(
            modifier = Modifier
                .background(if (featured) EmpyrCardSheen else Brush.linearGradient(listOf(Color.Transparent, Color.Transparent)))
                .padding(contentPadding),
            content = content
        )
    }
}

@Composable
fun StatusPill(
    label: String,
    modifier: Modifier = Modifier,
    tone: StatusTone = StatusTone.GOLD
) {
    val (bg, fg, border) = when (tone) {
        StatusTone.GOLD -> Triple(EmpyrGoldContainer, EmpyrGoldBright, EmpyrGold.copy(alpha = 0.45f))
        StatusTone.SUCCESS -> Triple(EmpyrSuccessBg, EmpyrSuccess, EmpyrSuccess.copy(alpha = 0.4f))
        StatusTone.WARNING -> Triple(EmpyrWarningBg, EmpyrWarning, EmpyrWarning.copy(alpha = 0.4f))
        StatusTone.URGENT -> Triple(EmpyrUrgentBg, EmpyrUrgent, EmpyrUrgent.copy(alpha = 0.4f))
        StatusTone.INFO -> Triple(EmpyrInfoBg, EmpyrInfo, EmpyrInfo.copy(alpha = 0.4f))
        StatusTone.NEUTRAL -> Triple(EmpyrCardElevated, EmpyrGraySecondary, EmpyrDivider)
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
    "ACTIVE", "PUBLISHED", "CHECKED_IN", "HONORARY", "FOUNDER" -> StatusTone.SUCCESS
    "PENDING", "CHARTERING", "IMPORTANT", "WARNING" -> StatusTone.WARNING
    "URGENT", "SUSPENDED", "CANCELLED" -> StatusTone.URGENT
    "FELLOW", "OFFICER", "EXECUTIVE", "REGISTERED" -> StatusTone.GOLD
    "COMPLETED", "DRAFT", "ARCHIVED" -> StatusTone.NEUTRAL
    else -> StatusTone.INFO
}

@Composable
fun MemberAvatarBadge(
    initials: String,
    size: Dp = 46.dp,
    highlightGold: Boolean = false
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(
                Brush.linearGradient(
                    if (highlightGold) listOf(EmpyrGoldBright, EmpyrGoldDeep)
                    else listOf(Color(0xFF2B2416), Color(0xFF181612))
                )
            )
            .border(
                width = if (highlightGold) 1.5.dp else 1.dp,
                color = if (highlightGold) EmpyrGoldBright else EmpyrGold.copy(alpha = 0.55f),
                shape = CircleShape
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initials.ifBlank { "EM" }.take(2).uppercase(),
            style = MaterialTheme.typography.titleSmall.copy(
                fontFamily = CinzelFontFamily,
                fontWeight = FontWeight.Bold
            ),
            color = if (highlightGold) EmpyrObsidian else EmpyrGoldBright
        )
    }
}

@Composable
fun MetallicGoldButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    icon: ImageVector? = null
) {
    Button(
        onClick = onClick,
        enabled = enabled && !loading,
        modifier = modifier.heightIn(min = 50.dp),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = EmpyrGold,
            contentColor = EmpyrObsidian,
            disabledContainerColor = EmpyrDividerStrong,
            disabledContentColor = EmpyrGrayTertiary
        ),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp)
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                color = EmpyrObsidian,
                strokeWidth = 2.dp
            )
        } else {
            if (icon != null) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = text.uppercase(),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun OutlinedGoldButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, if (enabled) EmpyrGold.copy(alpha = 0.7f) else EmpyrDivider),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = EmpyrGoldBright)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text.uppercase(),
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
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
                .border(1.dp, EmpyrGold.copy(alpha = 0.45f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = EmpyrGoldBright, modifier = Modifier.size(28.dp))
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            color = EmpyrIvory
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = EmpyrGraySecondary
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
        CircularProgressIndicator(color = EmpyrGold, strokeWidth = 2.5.dp, modifier = Modifier.size(32.dp))
        Spacer(Modifier.height(12.dp))
        Text(label, style = MaterialTheme.typography.bodySmall, color = EmpyrGraySecondary)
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
            Text(message, style = MaterialTheme.typography.bodySmall, color = EmpyrWhite)
        }
    }
}

/**
 * Interactive front/back Digital Membership Card rendered on custom gold-filigree obsidian art.
 */
@Composable
fun DigitalMembershipCard(
    profile: UserProfile,
    flipped: Boolean,
    onFlip: () -> Unit,
    modifier: Modifier = Modifier
) {
    val rotation by animateFloatAsState(
        targetValue = if (flipped) 180f else 0f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 280f),
        label = "card_flip"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1.586f) // ISO/IEC 7810 ID-1 card ratio
            .graphicsLayer {
                rotationY = rotation
                cameraDistance = 14f * density
            }
            .clip(RoundedCornerShape(20.dp))
            .border(
                width = 1.5.dp,
                brush = Brush.linearGradient(listOf(EmpyrGoldBright, EmpyrGoldDeep, EmpyrGold)),
                shape = RoundedCornerShape(20.dp)
            )
            .clickable(onClick = onFlip)
    ) {
        if (rotation <= 90f) {
            // FRONT FACE
            AsyncBannerImage(
                resId = R.drawable.img_gold_obsidian_card,
                contentDescription = "EMPYR obsidian membership card background",
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0x880B0B0B), Color(0x660B0B0B), Color(0xD80B0B0B))
                        )
                    )
                    .padding(20.dp)
            ) {
                // Top Row: Brand & Status
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AsyncBannerImage(
                            resId = R.drawable.ic_empyr_crest,
                            contentDescription = "EMPYR official crest",
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .border(0.75.dp, EmpyrGold.copy(alpha = 0.6f), CircleShape),
                            contentScale = ContentScale.Crop
                        )
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "EMPYR ONE",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = CinzelFontFamily,
                                    letterSpacing = 2.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = EmpyrGoldBright
                            )
                            Text(
                                text = "INTERNATIONAL",
                                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 2.2.sp),
                                color = EmpyrIvory.copy(alpha = 0.78f)
                            )
                        }
                    }
                    StatusPill(
                        label = profile.tier,
                        tone = if (profile.membershipStatus == "ACTIVE" || profile.tier == "FOUNDER") StatusTone.GOLD else StatusTone.WARNING
                    )
                }

                // Metallic Smart Chip Motif (Middle Left)
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(top = 6.dp)
                ) {
                    GoldEmvChip(modifier = Modifier.size(width = 40.dp, height = 30.dp))
                }

                // Bottom Member Credentials
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                ) {
                    Text(
                        text = profile.displayName.ifBlank { "EMPYR Member" }.uppercase(),
                        style = MaterialTheme.typography.headlineMedium.copy(
                            letterSpacing = 1.6.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = EmpyrWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Column {
                            Text("MEMBER ID", style = MaterialTheme.typography.labelSmall, color = EmpyrGraySecondary)
                            Text(
                                text = profile.memberId,
                                style = MaterialTheme.typography.titleSmall.copy(letterSpacing = 1.3.sp),
                                color = EmpyrGoldBright
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("STARSHIP", style = MaterialTheme.typography.labelSmall, color = EmpyrGraySecondary)
                            Text(
                                text = profile.starshipName.ifBlank { "Unassigned" }.uppercase(),
                                style = MaterialTheme.typography.titleSmall,
                                color = EmpyrIvory,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        } else {
            // BACK FACE (mirrored horizontally so text reads correctly after 180deg flip)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { rotationY = 180f }
                    .background(Brush.linearGradient(listOf(Color(0xFF14120E), EmpyrObsidian)))
                    .padding(20.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Verified, contentDescription = null, tint = EmpyrGoldBright, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "VERIFIED CREDENTIAL",
                                style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.4.sp),
                                color = EmpyrGoldBright
                            )
                        }
                        Text(
                            text = "EST. ${profile.joinedYear}",
                            style = MaterialTheme.typography.labelMedium,
                            color = EmpyrGraySecondary
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("STANDING", style = MaterialTheme.typography.labelSmall, color = EmpyrGraySecondary)
                            Text(profile.membershipStatus, style = MaterialTheme.typography.titleMedium, color = EmpyrIvory)
                            Spacer(Modifier.height(10.dp))
                            Text("DESIGNATION", style = MaterialTheme.typography.labelSmall, color = EmpyrGraySecondary)
                            Text(profile.position, style = MaterialTheme.typography.titleSmall, color = EmpyrGoldBright)
                            Spacer(Modifier.height(10.dp))
                            Text("ACCESS ROLE", style = MaterialTheme.typography.labelSmall, color = EmpyrGraySecondary)
                            Text(
                                text = if (profile.isAdminRole) "EXECUTIVE ADMINISTRATOR" else "REGISTERED MEMBER",
                                style = MaterialTheme.typography.labelMedium,
                                color = EmpyrWhite
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        // Deterministic geometric credential matrix seal
                        CredentialSealMatrix(seed = profile.memberId, modifier = Modifier.size(86.dp))
                    }

                    Text(
                        text = "Property of EMPYR International. Tap card to flip.",
                        style = MaterialTheme.typography.labelSmall,
                        color = EmpyrGrayTertiary
                    )
                }
            }
        }
    }
}

@Composable
private fun GoldEmvChip(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        drawRoundRect(
            brush = Brush.linearGradient(listOf(EmpyrGoldBright, EmpyrGold, EmpyrGoldDeep)),
            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
        )
        drawRoundRect(
            color = EmpyrObsidian.copy(alpha = 0.55f),
            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
            style = Stroke(width = 1.dp.toPx())
        )
        val w = size.width
        val h = size.height
        drawLine(EmpyrObsidian.copy(alpha = 0.45f), Offset(w * 0.35f, 0f), Offset(w * 0.35f, h), strokeWidth = 1.dp.toPx())
        drawLine(EmpyrObsidian.copy(alpha = 0.45f), Offset(w * 0.65f, 0f), Offset(w * 0.65f, h), strokeWidth = 1.dp.toPx())
        drawLine(EmpyrObsidian.copy(alpha = 0.45f), Offset(0f, h * 0.5f), Offset(w, h * 0.5f), strokeWidth = 1.dp.toPx())
    }
}

@Composable
private fun CredentialSealMatrix(seed: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = EmpyrIvory,
        border = BorderStroke(1.5.dp, EmpyrGold)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp)
        ) {
            val grid = 7
            val cell = size.width / grid
            val hash = seed.hashCode()
            for (r in 0 until grid) {
                for (c in 0 until grid) {
                    val isCorner = (r < 2 && c < 2) || (r < 2 && c >= grid - 2) || (r >= grid - 2 && c < 2)
                    val bit = ((hash shr ((r * grid + c) % 30)) and 1) == 1
                    if (isCorner || bit || (r == 3 && c == 3)) {
                        drawRect(
                            color = if (r == 3 && c == 3) EmpyrGold else EmpyrObsidian,
                            topLeft = Offset(c * cell + 0.5f, r * cell + 0.5f),
                            size = Size(cell - 1f, cell - 1f)
                        )
                    }
                }
            }
        }
    }
}
