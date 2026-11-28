package com.skyora.weather.domain.air

import kotlinx.serialization.Serializable

/**
 * Air quality as the app shows it: an Indian CPCB index plus the pollutant
 * concentrations it was computed from.
 *
 * Every field except [index] and [measuredAtEpochMillis] is nullable because
 * Open-Meteo omits pollutants it has no data for; the card then simply leaves
 * that row out instead of printing a zero.
 */
@Serializable
data class AirQuality(
    val index: Int,
    val category: AqiCategory,
    /** The CPCB "prominent pollutant" for this reading, when it can be named. */
    val prominentPollutant: AqiPollutant? = null,
    val pm25: Double? = null,
    val pm10: Double? = null,
    val no2: Double? = null,
    val so2: Double? = null,
    val o3: Double? = null,
    val co: Double? = null,
    val measuredAtEpochMillis: Long,
    /** Stable key for notification de-duplication (see [AqiAlertPolicy]). */
    val provider: String = "Open-Meteo CAMS",
)

/** CPCB's six bands, from "Good" to "Severe". */
@Serializable
enum class AqiCategory {
    GOOD,
    SATISFACTORY,
    MODERATE,
    POOR,
    VERY_POOR,
    SEVERE,
    ;

    /** Whether this band is worth interrupting the user for (Poor and worse). */
    val warrantsAlert: Boolean
        get() = this == POOR || this == VERY_POOR || this == SEVERE
}

/**
 * The pollutants CPCB's index is computed from.
 *
 * `@Serializable` because it is a field of the cached [AirQuality]; without it
 * the generated serializer for that class would not compile.
 */
@Serializable
enum class AqiPollutant { PM2_5, PM10, NO2, SO2, O3, CO }

/**
 * India's National Air Quality Index, as defined by the CPCB.
 *
 * The index is **not** a US/European AQI: it is computed per pollutant from the
 * 24-hour average concentrations, then the worst sub-index becomes the index and
 * that pollutant is reported as the prominent one. The breakpoints below are the
 * CPCB's published table.
 *
 * Why compute it instead of asking the API: Open-Meteo returns `us_aqi` and
 * `european_aqi` and the raw CAMS concentrations — it does not publish the
 * Indian index. Deriving it from the same concentrations with the published
 * breakpoints is what Indian apps and the CPCB's own app report, and it is
 * stated in the card as computed (not official) air quality.
 *
 * Concentrations are µg/m³ for everything except CO, which is mg/m³.
 */
object IndianAqi {

    /** Sub-index breakpoints per pollutant: (concentration floor, sub-index). */
    private data class Band(val max: Double, val indexMax: Int)

    private val PM25 = listOf(
        Band(30.0, 50), Band(60.0, 100), Band(90.0, 200), Band(120.0, 300),
        Band(250.0, 400), Band(Double.MAX_VALUE, 500),
    )
    private val PM10 = listOf(
        Band(50.0, 50), Band(100.0, 100), Band(250.0, 200), Band(350.0, 300),
        Band(430.0, 400), Band(Double.MAX_VALUE, 500),
    )
    private val NO2 = listOf(
        Band(40.0, 50), Band(80.0, 100), Band(180.0, 200), Band(280.0, 300),
        Band(400.0, 400), Band(Double.MAX_VALUE, 500),
    )
    private val SO2 = listOf(
        Band(40.0, 50), Band(80.0, 100), Band(380.0, 200), Band(800.0, 300),
        Band(1600.0, 400), Band(Double.MAX_VALUE, 500),
    )
    private val O3 = listOf(
        Band(50.0, 50), Band(100.0, 100), Band(168.0, 200), Band(208.0, 300),
        Band(748.0, 400), Band(Double.MAX_VALUE, 500),
    )
    private val CO = listOf(
        Band(1.0, 50), Band(2.0, 100), Band(10.0, 200), Band(17.0, 300),
        Band(34.0, 400), Band(Double.MAX_VALUE, 500),
    )

    private fun bandsFor(pollutant: AqiPollutant): List<Band> = when (pollutant) {
        AqiPollutant.PM2_5 -> PM25
        AqiPollutant.PM10 -> PM10
        AqiPollutant.NO2 -> NO2
        AqiPollutant.SO2 -> SO2
        AqiPollutant.O3 -> O3
        AqiPollutant.CO -> CO
    }

    /**
     * CPCB sub-index for one pollutant, or `null` when the concentration is
     * missing or negative (a cipher from the API is not a clean-air reading).
     *
     * Linear interpolation inside each band, exactly as the CPCB table defines
     * it: `I = I_low + (I_high - I_low) * (C - C_low) / (C_high - C_low)`.
     */
    fun subIndex(pollutant: AqiPollutant, concentration: Double?): Int? {
        if (concentration == null || concentration < 0.0 || concentration.isNaN()) return null
        val bands = bandsFor(pollutant)
        var lowConcentration = 0.0
        var lowIndex = 0
        for (band in bands) {
            if (concentration <= band.max) {
                val span = band.max - lowConcentration
                if (span <= 0.0 || band.max == Double.MAX_VALUE) return band.indexMax
                val index = lowIndex + (band.indexMax - lowIndex) *
                    ((concentration - lowConcentration) / span)
                return index.toInt().coerceIn(0, 500)
            }
            lowConcentration = band.max
            lowIndex = band.indexMax
        }
        return 500
    }

    /**
     * The CPCB index for a set of concentrations: the worst sub-index wins.
     *
     * Returns `null` when nothing at all could be computed, so the caller can
     * hide the card rather than show a fabricated "0 — Good".
     */
    fun compute(concentrations: Map<AqiPollutant, Double?>): Pair<Int, AqiPollutant>? {
        var best: Pair<Int, AqiPollutant>? = null
        for ((pollutant, value) in concentrations) {
            val sub = subIndex(pollutant, value) ?: continue
            if (best == null || sub > best.first) best = sub to pollutant
        }
        return best
    }

    /** CPCB band for an index value. */
    fun categoryFor(index: Int): AqiCategory = when {
        index <= 50 -> AqiCategory.GOOD
        index <= 100 -> AqiCategory.SATISFACTORY
        index <= 200 -> AqiCategory.MODERATE
        index <= 300 -> AqiCategory.POOR
        index <= 400 -> AqiCategory.VERY_POOR
        else -> AqiCategory.SEVERE
    }

    /** The full domain value, or `null` when there is nothing to report. */
    fun airQuality(
        pm25: Double? = null,
        pm10: Double? = null,
        no2: Double? = null,
        so2: Double? = null,
        o3: Double? = null,
        co: Double? = null,
        measuredAtEpochMillis: Long,
    ): AirQuality? {
        val concentrations = mapOf(
            AqiPollutant.PM2_5 to pm25,
            AqiPollutant.PM10 to pm10,
            AqiPollutant.NO2 to no2,
            AqiPollutant.SO2 to so2,
            AqiPollutant.O3 to o3,
            AqiPollutant.CO to co,
        )
        val (index, pollutant) = compute(concentrations) ?: return null
        return AirQuality(
            index = index,
            category = categoryFor(index),
            prominentPollutant = pollutant,
            pm25 = pm25,
            pm10 = pm10,
            no2 = no2,
            so2 = so2,
            o3 = o3,
            co = co,
            measuredAtEpochMillis = measuredAtEpochMillis,
        )
    }
}
