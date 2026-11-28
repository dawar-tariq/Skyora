package com.skyora.weather.data.remote

import com.skyora.weather.data.remote.dto.AirQualityResponseDto
import retrofit2.http.GET
import retrofit2.http.Query

/**
 * Air quality lives on its own Open-Meteo host and is a separate request from
 * the forecast: the two are different models (CAMS vs the weather model), and
 * keeping them apart means an air-quality outage can never take the forecast
 * down with it.
 */
interface OpenMeteoAirQualityApi {
    @GET("v1/air-quality")
    suspend fun getAirQuality(
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("current") current: String = CURRENT_FIELDS,
        @Query("timezone") timezone: String = "auto",
    ): AirQualityResponseDto

    companion object {
        const val CURRENT_FIELDS = "pm2_5,pm10,nitrogen_dioxide,sulphur_dioxide,ozone,carbon_monoxide"
    }
}
