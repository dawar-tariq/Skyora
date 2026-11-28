package com.skyora.weather.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * SKYORA colour system.
 *
 * Every surface in the app is layered over a cinematic backdrop, so cards use
 * translucent navy fills with a hairline border rather than opaque elevation.
 */
object SkyoraColors {
    val Ink = Color(0xFF050A16)
    val Midnight = Color(0xFF071120)
    val DeepNavy = Color(0xFF0A1728)
    val Navy = Color(0xFF0E2035)
    val NavySoft = Color(0xFF142B44)

    val Cyan = Color(0xFF5BD8F5)
    val CyanSoft = Color(0xFF8FE9FF)
    val CyanDeep = Color(0xFF2FB8E8)
    val Blue = Color(0xFF3A8DFF)
    val BlueDeep = Color(0xFF1E5BD6)

    /**
     * Text ramp, measured against the brightest and darkest glass surfaces the
     * app actually renders (#204D74 day, #112C45 night):
     *
     *   TextPrimary    8.29 / 13.39
     *   TextSecondary  6.65 / 10.75
     *   TextTertiary   4.74 /  7.66
     *
     * All three clear WCAG AA (4.5:1). The previous tertiary (#7C90A9) measured
     * 2.70:1 on the daylight surface and was replaced.
     */
    val TextPrimary = Color(0xFFF3F8FF)
    val TextSecondary = Color(0xFFD3E1F0)
    val TextTertiary = Color(0xFFACC0D6)

    val CardTop = Color(0xB312243A)
    val CardBottom = Color(0xE0081524)
    val Border = Color(0x2E9FC4E8)
    val BorderStrong = Color(0x4D9FC4E8)
    val OnAccent = Color(0xFF03121F)

    val Success = Color(0xFF6BE3A4)
    val Warning = Color(0xFFFFC46B)
    val Error = Color(0xFFFF9A9A)
    val Scrim = Color(0xB3050A16)

    val NightSkyTop = Color(0xFF02050C)
    val NightSkyMid = Color(0xFF061225)
    val NightSkyHorizon = Color(0xFF0B2C44)
}
