package com.skyora.weather.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Open-Meteo air-quality response (CAMS model).
 *
 * Only the `current` block is requested. Every field is optional: a coordinate
 * the model does not cover comes back with nulls, and the mapper then reports
 * "no reading" instead of a zero.
 */
@Serializable
data class AirQualityResponseDto(
    val latitude: Double? = null,
    val longitude: Double? = null,
    @SerialName("utc_offset_seconds") val utcOffsetSeconds: Int? = null,
    val timezone: String? = null,
    @SerialName("timezone_abbreviation") val timezoneAbbreviation: String? = null,
    val current: AirQualityCurrentDto? = null,
)

@Serializable
data class AirQualityCurrentDto(
    /** ISO local time, e.g. "2026-10-21T13:00". */
    val time: String? = null,
    val interval: Int? = null,
    @SerialName("pm2_5") val pm25: Double? = null,
    val pm10: Double? = null,
    @SerialName("nitrogen_dioxide") val no2: Double? = null,
    @SerialName("sulphur_dioxide") val so2: Double? = null,
    val ozone: Double? = null,
    @SerialName("carbon_monoxide") val co: Double? = null,
)
