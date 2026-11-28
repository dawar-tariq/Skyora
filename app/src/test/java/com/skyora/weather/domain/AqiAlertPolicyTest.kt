package com.skyora.weather.domain

import com.skyora.weather.domain.air.AirQuality
import com.skyora.weather.domain.air.AqiAlertPolicy
import com.skyora.weather.domain.air.AqiPollutant
import com.skyora.weather.domain.air.IndianAqi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * When an air-quality alert is allowed to speak.
 *
 * The point of these tests is restraint: an alert that fires on "Moderate" in
 * Delhi would fire every day and be turned off within a week.
 */
class AqiAlertPolicyTest {

    private val now = 1_800_000_000_000L
    private val hour = 3_600_000L

    private fun reading(
        index: Int,
        measuredAt: Long = now,
    ) = AirQuality(
        index = index,
        category = IndianAqi.categoryFor(index),
        prominentPollutant = AqiPollutant.PM2_5,
        pm25 = 90.0,
        measuredAtEpochMillis = measuredAt,
    )

    @Test
    fun `good and satisfactory air stays silent`() {
        assertNull(AqiAlertPolicy.alertFor(reading(40), "srinagar", now, null))
        assertNull(AqiAlertPolicy.alertFor(reading(95), "srinagar", now, null))
    }

    @Test
    fun `moderate is not an alert either`() {
        assertNull(AqiAlertPolicy.alertFor(reading(150), "delhi", now, null))
    }

    @Test
    fun `poor and worse alert`() {
        assertNotNull(AqiAlertPolicy.alertFor(reading(250), "delhi", now, null))
        assertNotNull(AqiAlertPolicy.alertFor(reading(350), "delhi", now, null))
        assertNotNull(AqiAlertPolicy.alertFor(reading(450), "delhi", now, null))
    }

    @Test
    fun `a stale reading cannot alert`() {
        val old = reading(300, measuredAt = now - 4 * hour)
        assertNull(AqiAlertPolicy.alertFor(old, "delhi", now, null))
    }

    @Test
    fun `the same reading and band do not alert twice`() {
        val reading = reading(250)
        val key = AqiAlertPolicy.alertKey(reading, "delhi")
        assertNull(AqiAlertPolicy.alertFor(reading, "delhi", now, key))
    }

    @Test
    fun `worsening the band alerts again`() {
        val poor = reading(250)
        val firstKey = AqiAlertPolicy.alertKey(poor, "delhi")
        val veryPoor = reading(320)
        assertNotNull(AqiAlertPolicy.alertFor(veryPoor, "delhi", now, firstKey))
    }

    @Test
    fun `a new hour at the same band alerts again`() {
        val first = reading(250, measuredAt = now - hour)
        val next = reading(250, measuredAt = now)
        val firstKey = AqiAlertPolicy.alertKey(first, "delhi")
        assertNotNull(AqiAlertPolicy.alertFor(next, "delhi", now, firstKey))
    }

    @Test
    fun `another city is a different alert`() {
        val reading = reading(250)
        val delhiKey = AqiAlertPolicy.alertKey(reading, "delhi")
        assertNotNull(AqiAlertPolicy.alertFor(reading, "mumbai", now, delhiKey))
    }

    @Test
    fun `a missing reading is silent`() {
        assertNull(AqiAlertPolicy.alertFor(null, "delhi", now, null))
    }

    @Test
    fun `the key includes the band and hour, not the exact value`() {
        val a = reading(250)
        val b = reading(299)
        assertEquals(
            AqiAlertPolicy.alertKey(a, "delhi"),
            AqiAlertPolicy.alertKey(b, "delhi"),
        )
    }
}
