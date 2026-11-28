package com.skyora.weather.ui.designsystem

import androidx.annotation.ColorRes
import androidx.annotation.StringRes
import com.skyora.weather.R
import com.skyora.weather.domain.air.AqiCategory
import com.skyora.weather.domain.air.AqiPollutant

/**
 * The one place CPCB bands and pollutants get their wording and colour.
 *
 * The card, the notification and the settings row all read from here, so a band
 * can never be orange in the app and cyan in the notification.
 *
 * Colours follow the CPCB's own convention (green → yellow → orange → red →
 * purple → maroon) but are tuned for a dark navy surface: the light end is
 * softened so it stays legible without glowing on black.
 */
@StringRes
fun AqiCategory.labelRes(): Int = when (this) {
    AqiCategory.GOOD -> R.string.aqi_good
    AqiCategory.SATISFACTORY -> R.string.aqi_satisfactory
    AqiCategory.MODERATE -> R.string.aqi_moderate
    AqiCategory.POOR -> R.string.aqi_poor
    AqiCategory.VERY_POOR -> R.string.aqi_very_poor
    AqiCategory.SEVERE -> R.string.aqi_severe
}

/** One short line of what the band means for a person, not for a sensor. */
@StringRes
fun AqiCategory.adviceRes(): Int = when (this) {
    AqiCategory.GOOD -> R.string.aqi_advice_good
    AqiCategory.SATISFACTORY -> R.string.aqi_advice_satisfactory
    AqiCategory.MODERATE -> R.string.aqi_advice_moderate
    AqiCategory.POOR -> R.string.aqi_advice_poor
    AqiCategory.VERY_POOR -> R.string.aqi_advice_very_poor
    AqiCategory.SEVERE -> R.string.aqi_advice_severe
}

@ColorRes
fun AqiCategory.accentColorRes(): Int = when (this) {
    AqiCategory.GOOD -> R.color.skyora_aqi_good
    AqiCategory.SATISFACTORY -> R.color.skyora_aqi_satisfactory
    AqiCategory.MODERATE -> R.color.skyora_aqi_moderate
    AqiCategory.POOR -> R.color.skyora_aqi_poor
    AqiCategory.VERY_POOR -> R.color.skyora_aqi_very_poor
    AqiCategory.SEVERE -> R.color.skyora_aqi_severe
}

@StringRes
fun AqiPollutant.labelRes(): Int = when (this) {
    AqiPollutant.PM2_5 -> R.string.aqi_pollutant_pm25
    AqiPollutant.PM10 -> R.string.aqi_pollutant_pm10
    AqiPollutant.NO2 -> R.string.aqi_pollutant_no2
    AqiPollutant.SO2 -> R.string.aqi_pollutant_so2
    AqiPollutant.O3 -> R.string.aqi_pollutant_o3
    AqiPollutant.CO -> R.string.aqi_pollutant_co
}
