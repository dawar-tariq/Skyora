package com.skyora.weather.domain.repository

import com.skyora.weather.domain.air.AirQuality
import com.skyora.weather.domain.model.DeviceLocationResult
import com.skyora.weather.domain.model.Location
import com.skyora.weather.domain.model.MoveDirection
import com.skyora.weather.domain.model.SavedCity
import com.skyora.weather.domain.model.TemperatureUnit
import com.skyora.weather.domain.model.NotificationSettings
import com.skyora.weather.domain.model.UserPreferences
import com.skyora.weather.domain.model.WeatherError
import com.skyora.weather.domain.model.WeatherResult
import com.skyora.weather.domain.model.WeatherSnapshot
import kotlinx.coroutines.flow.Flow

interface WeatherRepository {
    /** Emits updates from the in-memory cache for a given location id. */
    fun observeWeather(locationId: String): Flow<WeatherSnapshot?>

    suspend fun cachedWeather(locationId: String): WeatherSnapshot?

    /**
     * Loads a forecast, using the local cache when it is fresh. Pass
     * `forceRefresh = true` for an explicit user refresh.
     */
    suspend fun loadWeather(location: Location, forceRefresh: Boolean = false): WeatherResult

    suspend fun clearCache()
}

sealed interface CitySearchResult {
    data class Success(val locations: List<Location>) : CitySearchResult
    data class Failure(val error: WeatherError) : CitySearchResult
}

/**
 * Air quality for a location, kept separate from [WeatherRepository] on purpose:
 * a CAMS outage must not surface as a weather error.
 */
interface AirQualityRepository {
    /** Emits the stored reading for a location, or `null` when there is none. */
    fun observe(locationId: String): Flow<AirQuality?>

    suspend fun cached(locationId: String): AirQuality?

    /**
     * Fetches a reading, falling back to the last stored one on any failure.
     * Returns `null` only when nothing has ever been stored for that location.
     */
    suspend fun load(location: Location, forceRefresh: Boolean = false): AirQuality?

    suspend fun clearCache()
}

interface GeocodingRepository {
    suspend fun searchCities(query: String): CitySearchResult
}

interface PreferencesRepository {
    val preferences: Flow<UserPreferences>

    suspend fun setTemperatureUnit(unit: TemperatureUnit)

    suspend fun setOnboardingCompleted(completed: Boolean)

    suspend fun setAutomaticLocationEnabled(enabled: Boolean)

    suspend fun setSelectedLocation(location: Location)

    suspend fun setDefaultCity(location: Location)

    /**
     * Makes [location] the Home city and turns automatic location off, so the
     * explicit choice is not immediately overwritten by a GPS fix.
     */
    suspend fun setHomeCity(location: Location)

    suspend fun addRecentSearch(location: Location)

    suspend fun clearRecentSearches()

    // --- notifications -------------------------------------------------------
    suspend fun setDailyForecastEnabled(enabled: Boolean)

    suspend fun setDailyForecastMinutes(minutes: Int)

    suspend fun setRainAlertsEnabled(enabled: Boolean)

    suspend fun setRainThresholdPercent(percent: Int)

    suspend fun setAirQualityAlertsEnabled(enabled: Boolean)

    suspend fun setNotificationLocation(location: Location?)

    /** Drops every notification preference; used by "reset settings". */
    suspend fun clearNotificationSettings()
}

interface SavedCitiesRepository {
    val savedCities: Flow<List<SavedCity>>

    /** Returns true when the city was added, false when it was already saved. */
    suspend fun add(location: Location, nowMillis: Long): Boolean

    /** Returns the removed entry so the UI can offer undo. */
    suspend fun remove(locationId: String): SavedCity?

    suspend fun restore(savedCity: SavedCity, index: Int)

    suspend fun move(locationId: String, direction: MoveDirection): Boolean
}

interface DeviceLocationRepository {
    suspend fun getCurrentLocation(hasFinePermission: Boolean): DeviceLocationResult
}
