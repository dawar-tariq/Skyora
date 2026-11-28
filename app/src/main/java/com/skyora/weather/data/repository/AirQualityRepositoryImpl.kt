package com.skyora.weather.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.skyora.weather.data.mapper.AirQualityMapper
import com.skyora.weather.data.remote.OpenMeteoAirQualityApi
import com.skyora.weather.domain.air.AirQuality
import com.skyora.weather.domain.model.Location
import com.skyora.weather.domain.repository.AirQualityRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.time.Clock

/**
 * Air quality is deliberately a **separate** repository from the forecast.
 *
 * `load()` never throws: a CAMS outage, a missing network or an unreadable
 * payload returns the last stored reading (or `null`), so the AQI card can be
 * absent while the forecast keeps working. The reverse is also true — a failed
 * AQI request must never surface as a weather error, because it is not one.
 *
 * Readings are cached per location in the same DataStore as the weather cache,
 * under their own keys, so clearing the weather cache does not silently leave a
 * stale AQI card behind (see `AirQualityRepository.clearCache`).
 */
class AirQualityRepositoryImpl(
    private val api: OpenMeteoAirQualityApi,
    private val mapper: AirQualityMapper,
    private val dataStore: DataStore<Preferences>,
    private val json: Json,
    private val clock: Clock,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : AirQualityRepository {

    private val cache = MutableStateFlow<Map<String, AirQuality>>(emptyMap())
    private val loadMutex = Mutex()
    @Volatile
    private var cacheLoaded = false

    private val locks = mutableMapOf<String, Mutex>()
    private val locksGuard = Any()

    override fun observe(locationId: String): Flow<AirQuality?> =
        cache.map { it[locationId] }.distinctUntilChanged()

    override suspend fun cached(locationId: String): AirQuality? {
        ensureCacheLoaded()
        return cache.value[locationId]
    }

    override suspend fun load(location: Location, forceRefresh: Boolean): AirQuality? =
        withContext(ioDispatcher) {
            ensureCacheLoaded()
            val lock = synchronized(locksGuard) { locks.getOrPut(location.id) { Mutex() } }
            lock.lock()
            try {
                val cached = cache.value[location.id]
                val now = clock.millis()
                if (!forceRefresh && cached != null && now - cached.measuredAtEpochMillis < FRESH_MS) {
                    return@withContext cached
                }
                val dto = api.getAirQuality(
                    latitude = location.latitude,
                    longitude = location.longitude,
                )
                val reading = mapper.map(dto, now) ?: return@withContext cached
                persist(location.id, reading)
                reading
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Throwable) {
                // Air quality is an extra: keep whatever was last known and
                // let the card show it with its timestamp (or stay hidden).
                cache.value[location.id]
            } finally {
                lock.unlock()
            }
        }

    override suspend fun clearCache() {
        withContext(ioDispatcher) {
            val keys = cache.value.keys
            cache.value = emptyMap()
            keys.forEach { locationId ->
                runCatching { dataStore.edit { it.remove(keyFor(locationId)) } }
            }
        }
    }

    private suspend fun persist(locationId: String, reading: AirQuality) {
        cache.update { it + (locationId to reading) }
        runCatching {
            dataStore.edit { prefs ->
                prefs[keyFor(locationId)] = json.encodeToString(AirQuality.serializer(), reading)
            }
        }
    }

    private suspend fun ensureCacheLoaded() {
        if (cacheLoaded) return
        loadMutex.lock()
        try {
            if (cacheLoaded) return
            val stored: List<Pair<String, AirQuality>> = withContext(ioDispatcher) {
                runCatching {
                    // One consistent read, then decode only this app's AQI keys.
                    dataStore.data.first().asMap()
                        .mapNotNull { (key: Preferences.Key<*>, value: Any?) ->
                            if (!key.name.startsWith(PREFIX)) return@mapNotNull null
                            val encoded = value as? String ?: return@mapNotNull null
                            val reading = runCatching {
                                json.decodeFromString(AirQuality.serializer(), encoded)
                            }.getOrNull() ?: return@mapNotNull null
                            key.name.removePrefix(PREFIX) to reading
                        }
                }.getOrDefault(emptyList())
            }
            cache.value = stored.toMap()
            cacheLoaded = true
        } finally {
            loadMutex.unlock()
        }
    }

    private fun keyFor(locationId: String) = stringPreferencesKey(PREFIX + locationId)

    private companion object {
        const val PREFIX = "air_quality_"

        /** CAMS is an hourly model; half an hour keeps the card honest. */
        const val FRESH_MS = 30L * 60L * 1000L
    }
}
