package org.compactpocketapps.tramwatcher.service

import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.format.char
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

internal val cityTimeZone = TimeZone.of("Asia/Yekaterinburg")

private val departureTimeFormat =
    LocalTime.Format {
        hour()
        char(':')
        minute()
    }

internal fun Instant.cityTime(): String = departureTimeFormat.format(toLocalDateTime(cityTimeZone).time)
