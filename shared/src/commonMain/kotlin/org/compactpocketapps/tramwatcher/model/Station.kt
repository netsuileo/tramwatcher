package org.compactpocketapps.tramwatcher.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlin.math.roundToInt

private const val DEGREES_PER_SECTOR = 45
private val compassPoints = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")

private fun compassSector(degrees: Int): Int {
    val sector = (degrees.toDouble() / DEGREES_PER_SECTOR).roundToInt()
    return sector.mod(compassPoints.size)
}

@Serializable
internal data class Station(val id: String, val name: String, val direction: Int? = null) {
    // The portal uses this ID threshold for its icons, not a guaranteed stop type.
    @Transient
    val isTramStop = id.toInt() >= 10_000

    @Transient
    val subtitle = if (direction == null) {
        "#$id"
    } else {
        "#$id ${compassPoints[compassSector(direction)]}"
    }

    val compassDegrees: Int?
        get() = direction?.let { compassSector(it) * DEGREES_PER_SECTOR }
}

internal class StationCatalog(stations: List<Station>) {
    private val stops = stations.distinctBy { it.id }

    fun search(query: String): List<Station> {
        val text = query.trim()
        return stops.filter { station ->
            station.name.contains(text, ignoreCase = true) || station.id.contains(text)
        }
    }
}
