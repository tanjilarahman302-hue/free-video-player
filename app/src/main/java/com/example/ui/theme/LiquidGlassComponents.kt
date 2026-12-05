package com.example.ui.theme

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R

@Composable
fun LiquidGlassBackdrop(
    modifier: Modifier = Modifier,
    showHeroWaveTexture: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    val palette = LocalGlassPalette.current
    val config = LocalThemeConfig.current
    val transition = rememberInfiniteTransition(label = "liquid_glass_orbs")
    val drift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(16000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_drift"
    )

    val topColor by animateColorAsState(palette.backgroundTop, spring(stiffness = Spring.StiffnessLow), label = "bg_top")
    val midColor by animateColorAsState(palette.backgroundMid, spring(stiffness = Spring.StiffnessLow), label = "bg_mid")
    val bottomColor by animateColorAsState(palette.backgroundBottom, spring(stiffness = Spring.StiffnessLow), label = "bg_bot")

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(topColor, midColor, bottomColor)
                )
            )
    ) {
        // Ambient liquid glass light orbs
        val blurModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && config.blurRadiusDp > 1f) {
            Modifier.blur((config.blurRadiusDp * 1.4f).dp)
        } else {
            Modifier
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(blurModifier)
                .drawBehind {
                    val w = size.width
                    val h = size.height
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                palette.orbPrimary.copy(alpha = if (palette.isDark) 0.42f else 0.38f),
                                Color.Transparent
                            ),
                            center = Offset(w * (0.18f + 0.14f * drift), h * (0.14f + 0.06f * drift)),
                            radius = w * 0.65f
                        ),
                        radius = w * 0.65f,
                        center = Offset(w * (0.18f + 0.14f * drift), h * (0.14f + 0.06f * drift))
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                palette.orbSecondary.copy(alpha = if (palette.isDark) 0.45f else 0.32f),
                                Color.Transparent
                            ),
                            center = Offset(w * (0.86f - 0.14f * drift), h * (0.42f + 0.10f * drift)),
                            radius = w * 0.62f
                        ),
                        radius = w * 0.62f,
                        center = Offset(w * (0.86f - 0.14f * drift), h * (0.42f + 0.10f * drift))
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                palette.orbTertiary.copy(alpha = if (palette.isDark) 0.28f else 0.24f),
                                Color.Transparent
                            ),
                            center = Offset(w * (0.35f + 0.18f * drift), h * 0.85f),
                            radius = w * 0.58f
                        ),
                        radius = w * 0.58f,
                        center = Offset(w * (0.35f + 0.18f * drift), h * 0.85f)
                    )
                }
        )

        if (showHeroWaveTexture && config.preset == GlassThemePreset.ROSE_GLASS) {
            Image(
                painter = painterResource(id = R.drawable.img_hero_liquid_glass),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(340.dp)
                    .alpha(if (palette.isDark) 0.20f else 0.12f)
                    .then(
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            Modifier.blur((config.blurRadiusDp * 0.6f).coerceAtLeast(4f).dp)
                        } else Modifier
                    )
            )
        }

        content()
    }
}

@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    elevation: Dp = 10.dp,
    highlightAccent: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val palette = LocalGlassPalette.current
    val interactionSource = remember { MutableInteractionSource() }

    val borderBrush = Brush.linearGradient(
        colors = listOf(
            if (highlightAccent) palette.accent.copy(alpha = 0.72f) else palette.glassBorderStart,
            palette.specularHighlight,
            if (highlightAccent) palette.secondaryAccent.copy(alpha = 0.45f) else palette.glassBorderEnd
        ),
        start = Offset.Zero,
        end = Offset(600f, 600f)
    )

    val fillBrush = Brush.verticalGradient(
        colors = listOf(
            if (highlightAccent) palette.accentSoft else palette.glassFillTop,
            palette.glassFillBottom
        )
    )

    val clickableMod = if (onClick != null) {
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = ripple(color = palette.accent),
            onClick = onClick
        )
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .shadow(
                elevation = elevation,
                shape = shape,
                ambientColor = palette.shadowColor,
                spotColor = palette.shadowColor
            )
            .clip(shape)
            .background(fillBrush)
            .border(width = 1.dp, brush = borderBrush, shape = shape)
            .drawBehind {
                // Soft top specular reflection sheen
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            palette.specularHighlight.copy(alpha = palette.specularHighlight.alpha * 0.75f),
                            Color.Transparent
                        ),
                        startY = 0f,
                        endY = size.height * 0.34f
                    )
                )
            }
            .then(clickableMod),
        content = content
    )
}

@Composable
fun LiquidGlassPill(
    text: String,
    icon: ImageVector? = null,
    selected: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalGlassPalette.current
    LiquidGlassSurface(
        modifier = modifier,
        shape = CircleShape,
        elevation = if (selected) 8.dp else 2.dp,
        highlightAccent = selected,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (selected) palette.accent else palette.textSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) palette.textPrimary else palette.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun LiquidGlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color? = null,
    highlighted: Boolean = false,
    size: Dp = 44.dp
) {
    val palette = LocalGlassPalette.current
    val resolvedTint = tint ?: if (highlighted) palette.accent else palette.textPrimary
    LiquidGlassSurface(
        modifier = modifier.size(size.coerceAtLeast(48.dp)),
        shape = CircleShape,
        elevation = if (highlighted) 8.dp else 4.dp,
        highlightAccent = highlighted,
        onClick = onClick
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = resolvedTint,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

data class GlassNavItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

@Composable
fun LiquidGlassBottomBar(
    items: List<GlassNavItem>,
    selectedRoute: String,
    onSelect: (GlassNavItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalGlassPalette.current

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        LiquidGlassSurface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(30.dp),
            elevation = 16.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEach { item ->
                    val isSelected = item.route == selectedRoute
                    val bgColor by animateColorAsState(
                        targetValue = if (isSelected) palette.accentSoft else Color.Transparent,
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "nav_pill"
                    )
                    val contentColor by animateColorAsState(
                        targetValue = if (isSelected) palette.accent else palette.textSecondary,
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "nav_icon"
                    )

                    Surface(
                        color = bgColor,
                        shape = RoundedCornerShape(24.dp),
                        border = if (isSelected) BorderStroke(1.dp, palette.accent.copy(alpha = 0.45f)) else null,
                        modifier = Modifier
                            .weight(1f)
                            .testTag(item.testTag)
                            .clip(RoundedCornerShape(24.dp))
                            .clickable(onClick = { onSelect(item) })
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = if (isSelected) item.selectedIcon else item.unselectedIcon,
                                contentDescription = item.label,
                                tint = contentColor,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) palette.textPrimary else palette.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
