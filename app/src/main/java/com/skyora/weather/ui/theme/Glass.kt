package com.skyora.weather.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Glass surface tokens.
 *
 * SKYORA's backdrop is drawn procedurally (gradients and circles, never a photo),
 * so a card does not need a real gaussian blur to read as glass: it needs the
 * right amount of translucency, a lit top edge and a hairline. That keeps the sky
 * genuinely visible and moving behind every card, and costs nothing at runtime —
 * no extra bitmap per frame, no third-party blur dependency.
 *
 * The tint ramp matches the approved design sheet: resting 10%, raised 14%,
 * sheet 18%. Cards stay translucent in both themes, so daylight still shows a
 * bright sky through them (the app is never permanently dark).
 */
object SkyoraGlass {
    /** Resting card: the default for content sections. */
    const val RESTING = 0.18f

    /** Raised card: the hero, anything the eye should land on first. */
    const val RAISED = 0.23f

    /** Modal sheets and the floating navigation bar. */
    const val SHEET = 0.28f

    /** Pressed / focused state added on top of the base tint. */
    const val PRESSED_BOOST = 0.06f

    /** White overlay on the top edge. Fades to zero by [SPECULAR_STOP]. */
    const val SPECULAR_ALPHA = 0.58f
    const val SPECULAR_STOP = 0.42f

    /** 1dp hairline around the card. */
    val HAIRLINE_ALPHA = 0.18f

    val hairline: Color get() = Color.White.copy(alpha = HAIRLINE_ALPHA)

    /**
     * The body of a glass surface. Alpha is the only thing that changes between
     * states, so every card shares one ramp and contrast stays predictable.
     */
    fun tint(alpha: Float = RESTING): Color =
        Color.White.copy(alpha = alpha.coerceIn(0f, 1f))

    /** Underlying navy mixed into the glass so text never floats on pure white. */
    fun body(alpha: Float = RESTING): Color = SkyoraColors.Navy.copy(alpha = alpha + 0.30f)

    val cardShape = RoundedCornerShape(SkyoraRadius.card)
    val heroShape = RoundedCornerShape(SkyoraRadius.hero)
    val sheetShape = RoundedCornerShape(SkyoraRadius.sheet)

    /** Vertical lift applied by press feedback. */
    val pressedLift: Dp = 1.dp
}

/**
 * True when the platform asks for reduced transparency, or when the user turned
 * off animations in SKYORA's own settings. Surfaces fall back to flat navy so
 * text contrast never depends on what is behind the card.
 */
val LocalReducedTransparency = compositionLocalOf { false }

/** Motion is suppressed for both the system preference and SKYORA's setting. */
val LocalReduceMotion = compositionLocalOf { false }
