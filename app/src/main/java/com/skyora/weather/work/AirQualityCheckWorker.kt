package com.skyora.weather.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.skyora.weather.SkyoraApplication
import com.skyora.weather.domain.air.AqiAlertPolicy
import com.skyora.weather.notifications.NotificationChannels
import com.skyora.weather.notifications.NotificationDedupeStore
import com.skyora.weather.notifications.SkyoraNotifier
import kotlinx.coroutines.flow.first

/**
 * Posts the opt-in "air quality is poor" alert.
 *
 * Runs on the same 30-minute cadence as the rain check but is a separate unique
 * work name, so toggling one never cancels the other. The decision itself lives
 * in [AqiAlertPolicy] (pure, unit-tested); this worker only fetches, asks and
 * posts. A failed fetch returns `retry()` and posts nothing — silence is the
 * correct behaviour when the reading cannot be confirmed.
 */
class AirQualityCheckWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? SkyoraApplication ?: return Result.success()
        val container = app.container
        val prefs = container.preferencesRepository.preferences.first()
        val settings = prefs.notifications

        if (!settings.airQualityAlertsEnabled) return Result.success()
        if (!SkyoraNotifier.canPost(applicationContext)) return Result.success()

        val location = settings.notificationLocation ?: prefs.selectedLocation
        val reading = container.airQualityRepository.load(location)
            ?: return Result.retry()

        val dedupe = NotificationDedupeStore(applicationContext)
        val key = AqiAlertPolicy.alertKey(reading, location.id)
        val alert = AqiAlertPolicy.alertFor(
            airQuality = reading,
            locationId = location.id,
            nowMillis = System.currentTimeMillis(),
            lastAlertKey = if (dedupe.shouldSendAirQuality(key)) null else key,
        ) ?: return Result.success()

        NotificationChannels.ensureCreated(applicationContext)
        SkyoraNotifier.post(
            applicationContext,
            SkyoraNotifier.ID_AIR_QUALITY,
            SkyoraNotifier.airQualityAlert(applicationContext, location, alert),
        )
        dedupe.markAirQualitySent(key)
        return Result.success()
    }

    companion object {
        const val WORK_NAME = "skyora_air_quality_check"
    }
}
