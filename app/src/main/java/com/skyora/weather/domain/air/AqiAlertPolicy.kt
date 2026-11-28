package com.skyora.weather.domain.air

/**
 * When an air-quality alert may be posted and when the same reading must stay
 * quiet, kept pure so it can be unit-tested without WorkManager.
 *
 * Conservative on purpose:
 *  - only a *Poor or worse* CPCB reading is worth a notification ("Moderate"
 *    would fire most days in an Indian city and teach people to ignore it);
 *  - it must be a fresh reading, so a stale cached snapshot cannot alert;
 *  - at most one alert per reading and per band, so the 30-minute check cannot
 *    repeat itself, but a genuine worsening (Poor -> Very poor) still speaks.
 */
object AqiAlertPolicy {

    /** Readings older than this are not allowed to produce an alert. */
    const val MAX_READING_AGE_MS = AirQualityRules.CURRENT_READING_MS

    /**
     * The reading that merits an alert, or `null`.
     *
     * [lastAlertKey] is what was announced last; a reading produces a new alert
     * only when its key differs (different location, band or reading time).
     */
    fun alertFor(
        airQuality: AirQuality?,
        locationId: String,
        nowMillis: Long,
        lastAlertKey: String?,
    ): AirQuality? {
        if (airQuality == null) return null
        if (!airQuality.category.warrantsAlert) return null
        if (nowMillis - airQuality.measuredAtEpochMillis > MAX_READING_AGE_MS) return null
        if (alertKey(airQuality, locationId) == lastAlertKey) return null
        return airQuality
    }

    /**
     * One alert per location, per band, per hour the reading belongs to.
     *
     * Band and hour are both in the key so that staying at "Poor" for a whole
     * afternoon sends one alert, while a jump to "Very poor" the same afternoon
     * sends a new one.
     */
    fun alertKey(airQuality: AirQuality, locationId: String): String =
        "$locationId|${airQuality.category.name}|${airQuality.measuredAtEpochMillis / 3_600_000L}"
}

/**
 * Presentation rules for a reading, kept out of the Composable so they can be
 * unit-tested and so the "is this still today's air?" question has one answer.
 */
object AirQualityRules {

    /** CAMS updates hourly; three hours is clearly still "today's air". */
    const val CURRENT_READING_MS = 3L * 60L * 60L * 1000L

    /**
     * Whether a reading still describes "now". An older one is still shown, but
     * the card says when it was measured instead of implying it is current.
     */
    fun isCurrent(
        airQuality: AirQuality?,
        nowMillis: Long,
        maxAgeMs: Long = CURRENT_READING_MS,
    ): Boolean {
        if (airQuality == null) return false
        return nowMillis - airQuality.measuredAtEpochMillis <= maxAgeMs
    }
}
