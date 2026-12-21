package com.example.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.CardBackTheme
import com.example.engine.Card
import com.example.engine.Rank
import com.example.engine.Suit
import com.example.ui.theme.CardPaper
import com.example.ui.theme.CardPaperShade
import com.example.ui.theme.CinzelFamily
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.GoldLight
import com.example.ui.theme.GoldPrimary
import com.example.ui.theme.GoldRich
import com.example.ui.theme.ObsidianNight
import com.example.ui.theme.PlusJakartaFamily
import com.example.ui.theme.SuitBlack
import com.example.ui.theme.SuitRed
import com.example.ui.theme.TextIvory
import com.example.ui.theme.ThullaCrimson

@Composable
fun PlayingCardView(
    card: Card,
    modifier: Modifier = Modifier,
    width: Dp = 64.dp,
    height: Dp = 92.dp,
    isLegal: Boolean = true,
    isSelected: Boolean = false,
    isThullaCard: Boolean = false,
    onClick: (() -> Unit)? = null,
    onSwipePlay: (() -> Unit)? = null
) {
    val liftOffset by animateDpAsState(
        targetValue = if (isSelected) (-18).dp else 0.dp,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 420f),
        label = "card_lift"
    )
    var dragAccum by remember(card) { mutableFloatStateOf(0f) }

    val suitColor = if (card.suit.isRed) SuitRed else SuitBlack
    val isAceOfSpades = card == Card.ACE_OF_SPADES
    val borderColor = when {
        isThullaCard -> ThullaCrimson
        isSelected -> GoldPrimary
        isAceOfSpades -> GoldRich
        else -> Color(0xFFD5CCB8)
    }
    val borderWidth = if (isSelected || isThullaCard) 2.5.dp else 1.2.dp

    val gestureMod = if (onSwipePlay != null && isLegal) {
        Modifier.pointerInput(card, isLegal) {
            detectVerticalDragGestures(
                onDragStart = { dragAccum = 0f },
                onVerticalDrag = { _, dragAmount -> dragAccum += dragAmount },
                onDragEnd = {
                    if (dragAccum < -42f) {
                        onSwipePlay()
                    }
                    dragAccum = 0f
                }
            )
        }
    } else Modifier

    val clickMod = if (onClick != null) {
        Modifier.clickable { onClick() }
    } else Modifier

    Box(
        modifier = modifier
            .offset(y = liftOffset)
            .width(width)
            .height(height)
            .alpha(if (isLegal) 1f else 0.45f)
            .shadow(
                elevation = if (isSelected) 12.dp else 4.dp,
                shape = RoundedCornerShape(9.dp),
                ambientColor = if (isSelected) GoldPrimary else Color.Black,
                spotColor = if (isThullaCard) ThullaCrimson else if (isSelected) GoldPrimary else Color.Black
            )
            .clip(RoundedCornerShape(9.dp))
            .background(
                Brush.verticalGradient(
                    listOf(CardPaper, CardPaperShade)
                )
            )
            .border(borderWidth, borderColor, RoundedCornerShape(9.dp))
            .then(gestureMod)
            .then(clickMod)
            .testTag("card_${card.rank.label}_${card.suit.name}")
    ) {
        // Subtle inner ornate frame for Ace / Court cards
        if (card.rank.value >= 11) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(4.dp)
                    .border(
                        width = 0.8.dp,
                        color = if (isAceOfSpades) GoldPrimary.copy(alpha = 0.7f) else suitColor.copy(alpha = 0.22f),
                        shape = RoundedCornerShape(6.dp)
                    )
            )
        }

        // Top-left rank & suit corner
        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 5.dp, top = 3.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = card.rank.label,
                color = suitColor,
                fontFamily = PlusJakartaFamily,
                fontWeight = FontWeight.Bold,
                fontSize = if (width >= 60.dp) 14.sp else 11.sp,
                lineHeight = 14.sp
            )
            Text(
                text = card.suit.symbol,
                color = suitColor,
                fontSize = if (width >= 60.dp) 12.sp else 9.sp,
                lineHeight = 11.sp
            )
        }

        // Center emblem
        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (isAceOfSpades) {
                Text(
                    text = "♠",
                    color = SuitBlack,
                    fontSize = if (width >= 60.dp) 32.sp else 22.sp,
                    lineHeight = 32.sp
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(GoldPrimary.copy(alpha = 0.22f))
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = "LEAD",
                        color = GoldRich,
                        fontFamily = CinzelFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 6.sp
                    )
                }
            } else if (card.rank == Rank.JACK || card.rank == Rank.QUEEN || card.rank == Rank.KING) {
                Icon(
                    imageVector = Icons.Filled.MilitaryTech,
                    contentDescription = null,
                    tint = GoldRich.copy(alpha = 0.85f),
                    modifier = Modifier.size(if (width >= 60.dp) 18.dp else 13.dp)
                )
                Text(
                    text = "${card.rank.label}${card.suit.symbol}",
                    color = suitColor,
                    fontFamily = CinzelFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = if (width >= 60.dp) 14.sp else 10.sp
                )
            } else {
                Text(
                    text = card.suit.symbol,
                    color = suitColor,
                    fontSize = if (width >= 60.dp) 26.sp else 18.sp
                )
            }
        }

        // Bottom-right subtle corner pip
        Text(
            text = card.rank.label,
            color = suitColor.copy(alpha = 0.72f),
            fontFamily = PlusJakartaFamily,
            fontWeight = FontWeight.Bold,
            fontSize = if (width >= 60.dp) 11.sp else 9.sp,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 5.dp, bottom = 3.dp)
        )

        if (isThullaCard) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(3.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(ThullaCrimson)
                    .padding(horizontal = 3.dp, vertical = 1.dp)
            ) {
                Text(
                    text = "!",
                    color = TextIvory,
                    fontWeight = FontWeight.Bold,
                    fontSize = 8.sp
                )
            }
        }
    }
}

@Composable
fun CardBackView(
    theme: CardBackTheme,
    modifier: Modifier = Modifier,
    width: Dp = 44.dp,
    height: Dp = 64.dp
) {
    Box(
        modifier = modifier
            .width(width)
            .height(height)
            .shadow(3.dp, RoundedCornerShape(7.dp))
            .clip(RoundedCornerShape(7.dp))
            .border(1.2.dp, GoldPrimary.copy(alpha = 0.85f), RoundedCornerShape(7.dp))
    ) {
        if (theme == CardBackTheme.ROYAL_MUGHAL) {
            Image(
                painter = painterResource(id = R.drawable.img_card_back_royal),
                contentDescription = "Card back",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            val (bg1, bg2, accent) = when (theme) {
                CardBackTheme.BURGUNDY_GOLD -> Triple(Color(0xFF4A0E1B), Color(0xFF28070F), GoldLight)
                CardBackTheme.SAPPHIRE_STAR -> Triple(Color(0xFF0E2C54), Color(0xFF07172E), GoldPrimary)
                CardBackTheme.NOIR_CREST -> Triple(Color(0xFF1F2329), Color(0xFF0E1013), GoldLight)
                CardBackTheme.ROYAL_MUGHAL -> Triple(Color(0xFF0F3526), Color(0xFF071D15), GoldPrimary)
            }
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(Brush.linearGradient(listOf(bg1, bg2)))
                val pad = 4.dp.toPx()
                drawRect(
                    color = accent.copy(alpha = 0.7f),
                    topLeft = Offset(pad, pad),
                    size = androidx.compose.ui.geometry.Size(size.width - pad * 2, size.height - pad * 2),
                    style = Stroke(width = 1.dp.toPx())
                )
                drawCircle(
                    color = accent.copy(alpha = 0.8f),
                    radius = size.minDimension * 0.22f,
                    style = Stroke(width = 1.2.dp.toPx())
                )
                drawCircle(
                    color = accent.copy(alpha = 0.3f),
                    radius = size.minDimension * 0.1f
                )
            }
        }
    }
}

@Composable
fun AvatarCrest(
    name: String,
    avatarIndex: Int,
    size: Dp = 42.dp,
    borderColor: Color = GoldPrimary,
    modifier: Modifier = Modifier
) {
    val palette = listOf(
        Pair(Color(0xFF1B5E42), Icons.Filled.Star),
        Pair(Color(0xFF6A2334), Icons.Filled.Diamond),
        Pair(Color(0xFF1A3A63), Icons.Filled.Shield),
        Pair(Color(0xFF5D4317), Icons.Filled.MilitaryTech),
        Pair(Color(0xFF3E2654), Icons.Filled.AutoAwesome),
        Pair(Color(0xFF284D4A), Icons.Filled.AccountCircle)
    )
    val (bgColor, icon: ImageVector) = palette[avatarIndex.mod(palette.size)]
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(Brush.radialGradient(listOf(bgColor.copy(alpha = 1f), ObsidianNight)))
            .border(2.dp, borderColor, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = name,
            tint = GoldLight,
            modifier = Modifier.size(size * 0.56f)
        )
    }
}

@Composable
fun GoldPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    enabled: Boolean = true,
    testTag: String = ""
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = GoldPrimary,
            contentColor = ObsidianNight,
            disabledContainerColor = GoldPrimary.copy(alpha = 0.35f),
            disabledContentColor = ObsidianNight.copy(alpha = 0.5f)
        ),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 4.dp),
        modifier = modifier
            .height(48.dp)
            .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier)
    ) {
        if (leadingIcon != null) {
            Icon(leadingIcon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

@Composable
fun GlassSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    testTag: String = ""
) {
    OutlinedButton(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, GlassBorder),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = GlassSurface,
            contentColor = TextIvory
        ),
        modifier = modifier
            .height(48.dp)
            .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier)
    ) {
        if (leadingIcon != null) {
            Icon(leadingIcon, contentDescription = null, tint = GoldLight, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1
        )
    }
}

@Composable
fun CoinPill(coins: Int, modifier: Modifier = Modifier) {
    Surface(
        color = GlassSurface,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, GoldPrimary.copy(alpha = 0.45f)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(GoldLight, GoldRich))),
                contentAlignment = Alignment.Center
            ) {
                Text("★", fontSize = 9.sp, color = ObsidianNight, fontWeight = FontWeight.Bold)
            }
            Text(
                text = coins.toString(),
                style = MaterialTheme.typography.labelLarge,
                color = GoldLight
            )
        }
    }
}
