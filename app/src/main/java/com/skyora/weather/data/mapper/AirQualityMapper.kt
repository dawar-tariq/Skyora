package com.skyora.weather.data.mapper

import com.skyora.weather.core.util.resolveZoneId
import com.skyora.weather.data.remote.dto.AirQualityResponseDto
import com.skyora.weather.domain.air.AirQuality
import com.skyora.weather.domain.air.IndianAqi
import com.skyora.weather.domain.model.localDateTimeToInstant

/**
 * Turns the Open-Meteo CAMS payload into the app's [AirQuality].
 *
 * Non-finite values are treated as missing, and a payload where nothing usable
 * survives maps to `null` so the card disappears instead of claiming clean air.
 * [fetchedAtMillis] is used when the payload carries no timestamp.
 */
class AirQualityMapper {

    fun map(
        dto: AirQualityResponseDto,
        fetchedAtMillis: Long,
    ): AirQuality? {
        val current = dto.current ?: return null
        val zone = resolveZoneId(dto.timezone, dto.utcOffsetSeconds ?: 0)
        val measuredAt = localDateTimeToInstant(current.time, zone)?.toEpochMilli()
            ?: fetchedAtMillis

        return IndianAqi.airQuality(
            pm25 = current.pm25.finiteOrNull(),
            pm10 = current.pm10.finiteOrNull(),
            no2 = current.no2.finiteOrNull(),
            so2 = current.so2.finiteOrNull(),
            o3 = current.ozone.finiteOrNull(),
            co = current.co.finiteOrNull(),
            measuredAtEpochMillis = measuredAt,
        )
    }
}

private fun Double?.finiteOrNull(): Double? =
    if (this != null && isFinite() && this >= 0.0) this else null
