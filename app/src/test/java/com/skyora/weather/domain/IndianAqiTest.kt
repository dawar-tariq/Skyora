package com.skyora.weather.domain

import com.skyora.weather.domain.air.AqiCategory
import com.skyora.weather.domain.air.AqiPollutant
import com.skyora.weather.domain.air.IndianAqi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The CPCB index maths, checked against the published breakpoints.
 *
 * These are the numbers an Indian user compares with the CPCB app and with the
 * newspaper, so a band boundary being off by one is a visible bug, not a detail.
 */
class IndianAqiTest {

    @Test
    fun `band boundaries map to the right category`() {
        assertEquals(AqiCategory.GOOD, IndianAqi.categoryFor(0))
        assertEquals(AqiCategory.GOOD, IndianAqi.categoryFor(50))
        assertEquals(AqiCategory.SATISFACTORY, IndianAqi.categoryFor(51))
        assertEquals(AqiCategory.SATISFACTORY, IndianAqi.categoryFor(100))
        assertEquals(AqiCategory.MODERATE, IndianAqi.categoryFor(101))
        assertEquals(AqiCategory.MODERATE, IndianAqi.categoryFor(200))
        assertEquals(AqiCategory.POOR, IndianAqi.categoryFor(201))
        assertEquals(AqiCategory.POOR, IndianAqi.categoryFor(300))
        assertEquals(AqiCategory.VERY_POOR, IndianAqi.categoryFor(301))
        assertEquals(AqiCategory.VERY_POOR, IndianAqi.categoryFor(400))
        assertEquals(AqiCategory.SEVERE, IndianAqi.categoryFor(401))
        assertEquals(AqiCategory.SEVERE, IndianAqi.categoryFor(500))
    }

    @Test
    fun `pm2_5 breakpoints interpolate like the cpcb table`() {
        // 0 -> 0, 30 -> 50, 60 -> 100 are the published corners.
        assertEquals(0, IndianAqi.subIndex(AqiPollutant.PM2_5, 0.0))
        assertEquals(50, IndianAqi.subIndex(AqiPollutant.PM2_5, 30.0))
        assertEquals(100, IndianAqi.subIndex(AqiPollutant.PM2_5, 60.0))
        assertEquals(200, IndianAqi.subIndex(AqiPollutant.PM2_5, 90.0))
        assertEquals(300, IndianAqi.subIndex(AqiPollutant.PM2_5, 120.0))
        assertEquals(400, IndianAqi.subIndex(AqiPollutant.PM2_5, 250.0))
        // Mid-band: halfway from 30 to 60 µg/m³ is halfway from 50 to 100.
        assertEquals(75, IndianAqi.subIndex(AqiPollutant.PM2_5, 45.0))
    }

    @Test
    fun `pm10 and gases use their own breakpoints, not pm2_5's`() {
        // 100 µg/m³ PM10 is the top of Satisfactory, but for PM2.5 it is Moderate+.
        assertEquals(100, IndianAqi.subIndex(AqiPollutant.PM10, 100.0))
        assertEquals(200, IndianAqi.subIndex(AqiPollutant.PM2_5, 90.0))
        assertEquals(50, IndianAqi.subIndex(AqiPollutant.NO2, 40.0))
        assertEquals(50, IndianAqi.subIndex(AqiPollutant.SO2, 40.0))
        assertEquals(50, IndianAqi.subIndex(AqiPollutant.O3, 50.0))
        // CO is mg/m³: 1.0 is the first band, 2.0 the second.
        assertEquals(50, IndianAqi.subIndex(AqiPollutant.CO, 1.0))
        assertEquals(100, IndianAqi.subIndex(AqiPollutant.CO, 2.0))
    }

    @Test
    fun `missing or negative concentrations produce no sub-index`() {
        assertNull(IndianAqi.subIndex(AqiPollutant.PM2_5, null))
        assertNull(IndianAqi.subIndex(AqiPollutant.PM2_5, -1.0))
        assertNull(IndianAqi.subIndex(AqiPollutant.PM2_5, Double.NaN))
        // A zero is a real reading, not a missing one.
        assertEquals(0, IndianAqi.subIndex(AqiPollutant.PM2_5, 0.0))
    }

    @Test
    fun `the worst pollutant becomes the index and the prominent pollutant`() {
        val result = IndianAqi.compute(
            mapOf(
                AqiPollutant.PM2_5 to 20.0, // sub 33
                AqiPollutant.PM10 to 300.0, // sub 250
                AqiPollutant.NO2 to 30.0, // sub 37
            ),
        )
        assertEquals(250 to AqiPollutant.PM10, result)
    }

    @Test
    fun `nothing computable means no reading at all`() {
        assertNull(IndianAqi.compute(mapOf(AqiPollutant.PM2_5 to null)))
        assertNull(IndianAqi.compute(emptyMap()))
        assertNull(
            IndianAqi.airQuality(measuredAtEpochMillis = 1_000L),
        )
    }

    @Test
    fun `a full reading keeps every concentration it was given`() {
        // Sub-indices here: PM2.5 45 -> 75, PM10 120 -> 113, NO2 30 -> 37,
        // SO2 10 -> 12, O3 60 -> 60, CO 1.4 -> 70. The index is the worst of
        // those, so this reading is driven by PM10, not PM2.5.
        val reading = IndianAqi.airQuality(
            pm25 = 45.0,
            pm10 = 120.0,
            no2 = 30.0,
            so2 = 10.0,
            o3 = 60.0,
            co = 1.4,
            measuredAtEpochMillis = 1_700_000_000_000L,
        )!!
        assertEquals(113, reading.index)
        assertEquals(AqiCategory.MODERATE, reading.category)
        assertEquals(AqiPollutant.PM10, reading.prominentPollutant)
        assertEquals(45.0, reading.pm25!!, 0.001)
        assertEquals(120.0, reading.pm10!!, 0.001)
        assertEquals(1.4, reading.co!!, 0.001)
    }

    @Test
    fun `a pm2_5 dominated reading reports pm2_5`() {
        // The same shape with cleaner PM10: now the fine particles win.
        val reading = IndianAqi.airQuality(
            pm25 = 45.0,
            pm10 = 40.0,
            measuredAtEpochMillis = 1L,
        )!!
        assertEquals(75, reading.index)
        assertEquals(AqiCategory.SATISFACTORY, reading.category)
        assertEquals(AqiPollutant.PM2_5, reading.prominentPollutant)
    }

    @Test
    fun `values above the top breakpoint clamp to severe`() {
        val reading = IndianAqi.airQuality(pm25 = 9_999.0, measuredAtEpochMillis = 1L)!!
        assertEquals(AqiCategory.SEVERE, reading.category)
        assertTrue(reading.index >= 401)
    }

    @Test
    fun `only poor and worse are worth an alert`() {
        assertTrue(!AqiCategory.GOOD.warrantsAlert)
        assertTrue(!AqiCategory.SATISFACTORY.warrantsAlert)
        assertTrue(!AqiCategory.MODERATE.warrantsAlert)
        assertTrue(AqiCategory.POOR.warrantsAlert)
        assertTrue(AqiCategory.VERY_POOR.warrantsAlert)
        assertTrue(AqiCategory.SEVERE.warrantsAlert)
    }

    @Test
    fun `the prominent pollutant is reported even when only one value exists`() {
        val reading = IndianAqi.airQuality(pm10 = 95.0, measuredAtEpochMillis = 1L)!!
        assertEquals(AqiPollutant.PM10, reading.prominentPollutant)
        assertEquals(AqiCategory.SATISFACTORY, reading.category)
        assertNull(reading.pm25)
    }
}
