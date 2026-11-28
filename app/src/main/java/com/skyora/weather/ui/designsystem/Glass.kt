package com.skyora.weather.ui.designsystem

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.skyora.weather.ui.theme.LocalReduceMotion
import com.skyora.weather.ui.theme.LocalReducedTransparency
import com.skyora.weather.ui.theme.SkyoraColors
import com.skyora.weather.ui.theme.SkyoraGlass
import com.skyora.weather.ui.theme.SkyoraRadius
import com.skyora.weather.ui.theme.SkyoraSizes

/**
 * The glass surface behind every card in SKYORA.
 *
 * Layers, bottom to top:
 *  1. a translucent navy body, so the sky shows through but text keeps contrast;
 *  2. a white specular wash across the top ~40%, fading out — the "lit edge";
 *  3. a 1dp hairline.
 *
 * When [LocalReducedTransparency] is set, the card draws flat navy instead and
 * skips the highlight, so it stays readable over any backdrop.
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    level: Float = SkyoraGlass.RESTING,
    shape: Shape = RoundedCornerShape(SkyoraRadius.card),
    border: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val reduced = LocalReducedTransparency.current
    Column(
        modifier = modifier
            .clip(shape)
            .glassFill(reduced = reduced, level = level)
            .then(
                if (border) Modifier.border(1.dp, SkyoraGlass.hairline, shape) else Modifier,
            ),
        content = content,
    )
}

/** Non-column variant, for bars and chips that lay their own content out. */
@Composable
fun GlassBox(
    modifier: Modifier = Modifier,
    level: Float = SkyoraGlass.RESTING,
    shape: Shape = RoundedCornerShape(SkyoraRadius.card),
    border: Boolean = false,
    content: @Composable () -> Unit,
) {
    val reduced = LocalReducedTransparency.current
    Box(
        modifier = modifier
            .clip(shape)
            .glassFill(reduced = reduced, level = level)
            .then(
                if (border) Modifier.border(1.dp, SkyoraGlass.hairline, shape) else Modifier,
            ),
    ) { content() }
}

/**
 * Draws body + specular. Shared by [GlassSurface], [GlassBox] and the navigation
 * bar so every glass element is lit from the same direction.
 */
fun Modifier.glassFill(reduced: Boolean, level: Float): Modifier = drawWithContent {
    if (reduced) {
        drawRect(color = SkyoraColors.Navy.copy(alpha = 0.94f))
    } else {
        drawRect(color = SkyoraGlass.body(level))
        // Specular: brightest at the very top, gone by 42% of the height.
        drawRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0f to SkyoraGlass.tint(SkyoraGlass.SPECULAR_ALPHA),
                    0.06f to SkyoraGlass.tint(SkyoraGlass.SPECULAR_ALPHA * 0.55f),
                    SkyoraGlass.SPECULAR_STOP to SkyoraGlass.tint(0f),
                ),
                startY = 0f,
                endY = size.height,
            ),
            topLeft = Offset.Zero,
            size = Size(size.width, size.height),
        )
    }
    drawContent()
}

/**
 * Interactive glass: same surface, plus press feedback that lifts the card 1dp
 * and brightens it. Both are skipped when motion is suppressed.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    level: Float = SkyoraGlass.RESTING,
    shape: Shape = RoundedCornerShape(SkyoraRadius.card),
    contentPadding: PaddingValues = PaddingValues(SkyoraSizes.cardPadding),
    onClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val reduceMotion = LocalReduceMotion.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()

    val lift by animateFloatAsState(
        targetValue = if (pressed && !reduceMotion) -1f else 0f,
        animationSpec = tween(durationMillis = 180),
        label = "glassPressLift",
    )
    val tint by animateFloatAsState(
        targetValue = if (pressed) level + SkyoraGlass.PRESSED_BOOST else level,
        animationSpec = tween(durationMillis = 180),
        label = "glassPressTint",
    )

    GlassSurface(
        modifier = modifier
            .graphicsLayer { translationY = lift.dp.toPx() }
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interaction,
                        indication = null,
                        onClickLabel = onClickLabel,
                        role = Role.Button,
                        onClick = onClick,
                    )
                } else {
                    Modifier
                },
            ),
        level = tint,
        shape = shape,
    ) {
        Column(modifier = Modifier.padding(contentPadding), content = content)
    }
}
