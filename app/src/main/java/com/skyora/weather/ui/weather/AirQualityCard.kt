package com.skyora.weather.ui.weather

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Air
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.skyora.weather.R
import com.skyora.weather.core.util.formatTimeOfDay
import com.skyora.weather.domain.air.AirQuality
import com.skyora.weather.domain.air.AqiCategory
import com.skyora.weather.domain.air.IndianAqi
import com.skyora.weather.ui.designsystem.SkyoraCard
import com.skyora.weather.ui.designsystem.SkyoraSectionHeader
import com.skyora.weather.ui.designsystem.accentColorRes
import com.skyora.weather.ui.designsystem.adviceRes
import com.skyora.weather.ui.designsystem.labelRes
import com.skyora.weather.ui.theme.SkyoraColors
import com.skyora.weather.ui.theme.SkyoraSpacing
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

/**
 * The air-quality card: an Indian CPCB index, the band it falls in, the
 * pollutant that drove it and the concentrations it came from.
 *
 * Two honesty rules are built into the layout:
 *  - the index is labelled "calculated", because it is derived from the CAMS
 *    concentrations with the CPCB breakpoints, not read from a CPCB station;
 *  - when the reading is older than the "current" window (a failed refresh) the
 *    card keeps showing it but says when it was measured, rather than passing
 *    an old number off as today's air.
 */
@Composable
fun AirQualityCard(
    airQuality: AirQuality,
    nowMillis: Long,
    zone: ZoneId,
    modifier: Modifier = Modifier,
    isFresh: Boolean = true,
) {
    val category = airQuality.category
    val accent = Color(LocalContext.current.getColor(category.accentColorRes()))
    val indexText = airQuality.index.toString()
    val bandText = stringResource(category.labelRes())
    val spoken = stringResource(R.string.cd_air_quality, bandText, airQuality.index)

    Column(modifier = modifier.fillMaxWidth()) {
        SkyoraSectionHeader(title = stringResource(R.string.aqi_card_title))
        Spacer(Modifier.height(12.dp))
        SkyoraCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = spoken },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Gauge(
                        index = airQuality.index,
                        accent = accent,
                        modifier = Modifier.size(74.dp),
                    )
                    Spacer(Modifier.width(SkyoraSpacing.sm))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(accent),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = bandText,
                                style = MaterialTheme.typography.titleMedium,
                                color = accent,
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.aqi_card_scale),
                            style = MaterialTheme.typography.labelSmall,
                            color = SkyoraColors.TextTertiary,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = stringResource(category.adviceRes()),
                            style = MaterialTheme.typography.bodySmall,
                            color = SkyoraColors.TextSecondary,
                        )
                    }
                }

                Spacer(Modifier.height(SkyoraSpacing.sm))
                BandScale(currentIndex = airQuality.index)

                Spacer(Modifier.height(SkyoraSpacing.sm))
                Text(
                    text = airQuality.prominentPollutant?.let { pollutant ->
                        stringResource(R.string.aqi_card_prominent, stringResource(pollutant.labelRes()))
                    } ?: stringResource(R.string.aqi_card_prominent_unknown),
                    style = MaterialTheme.typography.bodySmall,
                    color = SkyoraColors.TextSecondary,
                )

                PollutantRow(airQuality)

                Spacer(Modifier.height(SkyoraSpacing.xs))
                val measuredLabel = stringResource(
                    if (isFresh) R.string.aqi_card_as_of else R.string.aqi_card_stale,
                    formatTimeOfDay(
                        Instant.ofEpochMilli(airQuality.measuredAtEpochMillis)
                            .atZone(zone)
                            .toLocalDateTime(),
                    ),
                )
                Text(
                    text = measuredLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isFresh) SkyoraColors.TextTertiary else SkyoraColors.Warning,
                )
                Spacer(Modifier.height(SkyoraSpacing.xxs))
                Text(
                    text = stringResource(R.string.aqi_card_computed_note),
                    style = MaterialTheme.typography.labelSmall,
                    color = SkyoraColors.TextTertiary,
                )
            }
        }
    }
}

/** Shown only when a place genuinely has no reading — no fabricated zeros. */
@Composable
fun AirQualityUnavailableCard(modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth()) {
        SkyoraSectionHeader(title = stringResource(R.string.aqi_card_title))
        Spacer(Modifier.height(12.dp))
        SkyoraCard(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Outlined.Air,
                    contentDescription = null,
                    tint = SkyoraColors.TextTertiary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(SkyoraSpacing.xs))
                Text(
                    text = stringResource(R.string.aqi_card_unavailable),
                    style = MaterialTheme.typography.bodySmall,
                    color = SkyoraColors.TextTertiary,
                )
            }
        }
    }
}

/** Circular index dial; the arc is a fraction of the 500-point CPCB ceiling. */
@Composable
private fun Gauge(index: Int, accent: Color, modifier: Modifier = Modifier) {
    val fraction = (index / 500f).coerceIn(0f, 1f)
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val stroke = 5.dp.toPx()
            val inset = stroke / 2f
            val arcSize = Size(size.width - stroke, size.height - stroke)
            drawArc(
                color = SkyoraColors.Border,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
            drawArc(
                color = accent,
                startAngle = -90f,
                sweepAngle = 360f * fraction,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = index.toString(),
                style = MaterialTheme.typography.headlineSmall,
                color = accent,
            )
            Text(
                text = "AQI",
                style = MaterialTheme.typography.labelSmall,
                color = SkyoraColors.TextTertiary,
            )
        }
    }
}

/**
 * The CPCB scale as one continuous rail, with a marker at the exact index.
 *
 * The rail is unbroken on purpose: the six bands are proportional slices of the
 * same 0..500 axis, so a marker placed at `index / 500` of the width genuinely
 * points at where the reading sits. Gaps between segments would make the
 * position approximate, which is not good enough for a number people act on.
 */
@Composable
private fun BandScale(currentIndex: Int) {
    val segments = listOf(
        AqiCategory.GOOD to 50,
        AqiCategory.SATISFACTORY to 50,
        AqiCategory.MODERATE to 100,
        AqiCategory.POOR to 100,
        AqiCategory.VERY_POOR to 100,
        AqiCategory.SEVERE to 100,
    )
    val totalWeight = segments.sumOf { it.second }
    val fraction = (currentIndex.toFloat() / totalWeight).coerceIn(0f, 1f)
    Column {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(16.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            val railHeight = 6.dp
            val markerWidth = 2.5.dp
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(railHeight)
                    .clip(RoundedCornerShape(50)),
            ) {
                segments.forEach { (category, weight) ->
                    val color = Color(LocalContext.current.getColor(category.accentColorRes()))
                    Box(
                        modifier = Modifier
                            .weight(weight.toFloat())
                            .fillMaxHeight()
                            .background(color),
                    )
                }
            }
            // Marker: a white tick that overhangs the rail so it reads on any band.
            val available = maxWidth - markerWidth
            Box(
                modifier = Modifier
                    .offset(x = available * fraction)
                    .width(markerWidth)
                    .height(16.dp)
                    .clip(RoundedCornerShape(50))
                    .background(SkyoraColors.TextPrimary),
            )
        }
        Spacer(Modifier.height(2.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "0",
                style = MaterialTheme.typography.labelSmall,
                color = SkyoraColors.TextTertiary,
            )
            Text(
                text = "500",
                style = MaterialTheme.typography.labelSmall,
                color = SkyoraColors.TextTertiary,
            )
        }
    }
}

/** Concentrations, only the ones the payload actually carried. */
@Composable
private fun PollutantRow(airQuality: AirQuality) {
    val entries = buildList {
        airQuality.pm25?.let { add(R.string.aqi_metric_pm25 to it) }
        airQuality.pm10?.let { add(R.string.aqi_metric_pm10 to it) }
        airQuality.no2?.let { add(R.string.aqi_metric_no2 to it) }
        airQuality.so2?.let { add(R.string.aqi_metric_so2 to it) }
        airQuality.o3?.let { add(R.string.aqi_metric_o3 to it) }
        airQuality.co?.let { add(R.string.aqi_metric_co to it) }
    }
    if (entries.isEmpty()) return
    Spacer(Modifier.height(SkyoraSpacing.sm))
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        entries.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(SkyoraSpacing.sm),
            ) {
                pair.forEach { (labelRes, value) ->
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(labelRes),
                            style = MaterialTheme.typography.labelSmall,
                            color = SkyoraColors.TextTertiary,
                        )
                        Text(
                            text = formatConcentration(value),
                            style = MaterialTheme.typography.bodyMedium,
                            color = SkyoraColors.TextPrimary,
                        )
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}



/** CO is reported in mg/m³, everything else in µg/m³; one decimal is enough. */
private fun formatConcentration(value: Double): String =
    String.format(Locale.getDefault(), "%.1f", value)
