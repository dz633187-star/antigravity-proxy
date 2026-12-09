package com.antigravity.proxy.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.antigravity.proxy.vpn.VpnStatus
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun LiquidGlassBackground(
    isConnected: Boolean,
    content: @Composable BoxScope.() -> Unit
) {
    val p = LocalGlassPalette.current
    val inf = rememberInfiniteTransition(label = "liquid_orbs")
    val phase by inf.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2.0).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orb_phase"
    )
    val glowAlpha by animateFloatAsState(
        targetValue = if (isConnected) 0.50f else 0.30f,
        animationSpec = tween(700),
        label = "glow_alpha"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(p.bgTop, p.bgBottom)))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            val c1 = Offset(
                x = w * (0.22f + 0.08f * cos(phase)),
                y = h * (0.18f + 0.06f * sin(phase))
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(p.orbCyan.copy(alpha = glowAlpha), Color.Transparent),
                    center = c1,
                    radius = w * 0.72f
                ),
                radius = w * 0.72f,
                center = c1
            )

            val c2 = Offset(
                x = w * (0.82f + 0.07f * sin(phase)),
                y = h * (0.46f + 0.07f * cos(phase))
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(p.orbBlue.copy(alpha = glowAlpha * 0.9f), Color.Transparent),
                    center = c2,
                    radius = w * 0.68f
                ),
                radius = w * 0.68f,
                center = c2
            )

            val c3 = Offset(
                x = w * (0.35f + 0.10f * sin(phase * 0.7f)),
                y = h * (0.84f + 0.05f * cos(phase * 0.7f))
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(p.orbViolet.copy(alpha = glowAlpha * 0.7f), Color.Transparent),
                    center = c3,
                    radius = w * 0.65f
                ),
                radius = w * 0.65f,
                center = c3
            )
        }
        content()
    }
}

@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    accentTint: Color? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val p = LocalGlassPalette.current
    val shape = RoundedCornerShape(cornerRadius)
    val topColor = if (accentTint != null) {
        accentTint.copy(alpha = if (p.isDark) 0.22f else 0.18f)
    } else {
        p.glassFillTop
    }
    val bottomColor = if (accentTint != null) {
        accentTint.copy(alpha = if (p.isDark) 0.08f else 0.07f)
    } else {
        p.glassFillBottom
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(Brush.verticalGradient(listOf(topColor, bottomColor)), shape)
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(p.glassHighlight, p.glassBorderLow, p.glassHighlight.copy(alpha = 0.25f)),
                    start = Offset(0f, 0f),
                    end = Offset(900f, 900f)
                ),
                shape = shape
            )
            .padding(contentPadding),
        content = content
    )
}

@Composable
fun LiquidGlassPill(
    text: String,
    icon: ImageVector? = null,
    active: Boolean = false,
    accentColor: Color? = null,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val p = LocalGlassPalette.current
    val shape = CircleShape
    val tint = accentColor ?: p.accent
    val bgBrush = if (active) {
        Brush.horizontalGradient(listOf(tint.copy(alpha = 0.85f), p.accentSecondary.copy(alpha = 0.80f)))
    } else {
        Brush.verticalGradient(listOf(p.glassElevated, p.glassFillBottom))
    }
    val textColor = if (active) Color(0xFF041316) else p.ink

    Row(
        modifier = modifier
            .clip(shape)
            .background(bgBrush, shape)
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(listOf(p.glassHighlight, p.glassBorderLow)),
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = textColor,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(7.dp))
        }
        Text(
            text = text,
            color = textColor,
            fontSize = 13.5.sp,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
        )
    }
}

@Composable
fun LiquidPowerOrb(
    status: VpnStatus,
    icon: ImageVector,
    onClick: () -> Unit
) {
    val p = LocalGlassPalette.current
    val isActivePulse = status == VpnStatus.CONNECTED || status == VpnStatus.CONNECTING
    val pulse = if (isActivePulse) {
        val inf = rememberInfiniteTransition(label = "power_pulse")
        val animated by inf.animateFloat(
            initialValue = 1.0f,
            targetValue = 1.15f,
            animationSpec = infiniteRepeatable(
                animation = tween(1500),
                repeatMode = RepeatMode.Reverse
            ),
            label = "pulse"
        )
        animated
    } else {
        1f
    }

    val ringColor by animateColorAsState(
        targetValue = when (status) {
            VpnStatus.CONNECTED -> p.ok
            VpnStatus.CONNECTING -> p.warn
            VpnStatus.ERROR -> p.err
            VpnStatus.DISCONNECTED -> p.accentSecondary
        },
        animationSpec = tween(400),
        label = "ring_color"
    )

    val statusText = when (status) {
        VpnStatus.CONNECTED -> "Подключено"
        VpnStatus.CONNECTING -> "Подключение…"
        VpnStatus.ERROR -> "Ошибка"
        VpnStatus.DISCONNECTED -> "Включить прокси"
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(152.dp)
                .drawBehind {
                    val scale = if (status == VpnStatus.CONNECTED || status == VpnStatus.CONNECTING) pulse else 1f
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(ringColor.copy(alpha = 0.42f), Color.Transparent),
                            radius = (size.minDimension / 2f) * scale
                        ),
                        radius = (size.minDimension / 2f) * scale
                    )
                }
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(116.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                ringColor.copy(alpha = if (status == VpnStatus.CONNECTED) 0.40f else 0.22f),
                                p.glassFillBottom
                            )
                        )
                    )
                    .border(
                        width = 1.5.dp,
                        brush = Brush.linearGradient(
                            listOf(p.glassHighlight, ringColor.copy(alpha = 0.7f), p.glassHighlight.copy(alpha = 0.3f))
                        ),
                        shape = CircleShape
                    )
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onClick
                    )
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = statusText,
                    tint = if (status == VpnStatus.CONNECTED) p.ok else p.ink,
                    modifier = Modifier.size(44.dp)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = statusText,
            color = if (status == VpnStatus.CONNECTED) p.ok else p.ink,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

data class NavTab(val title: String, val icon: ImageVector)

@Composable
fun LiquidGlassNavBar(
    tabs: List<NavTab>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val p = LocalGlassPalette.current
    val shape = CircleShape
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.verticalGradient(listOf(p.glassElevated, p.glassFillBottom)), shape)
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(listOf(p.glassHighlight, p.glassBorderLow)),
                shape = shape
            )
            .padding(5.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        tabs.forEachIndexed { idx, tab ->
            val selected = idx == selectedIndex
            val itemShape = CircleShape
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(itemShape)
                    .background(
                        brush = if (selected) {
                            Brush.horizontalGradient(
                                listOf(p.accent.copy(alpha = 0.28f), p.accentSecondary.copy(alpha = 0.24f))
                            )
                        } else {
                            Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                        },
                        shape = itemShape
                    )
                    .then(
                        if (selected) {
                            Modifier.border(
                                width = 1.dp,
                                brush = Brush.linearGradient(listOf(p.glassHighlight, p.glassBorderLow)),
                                shape = itemShape
                            )
                        } else Modifier
                    )
                    .clickable { onSelect(idx) }
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = tab.icon,
                    contentDescription = tab.title,
                    tint = if (selected) p.accent else p.muted,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = tab.title,
                    color = if (selected) p.ink else p.muted,
                    fontSize = 12.5.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                )
            }
        }
    }
}
