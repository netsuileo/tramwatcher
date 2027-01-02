package org.compactpocketapps.tramwatcher.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlin.math.roundToInt

private const val DEGREES_PER_SECTOR = 45
private val compassPoints = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
private val compassNames = listOf("North", "Northeast", "East", "Southeast", "South", "Southwest", "West", "Northwest")

private fun compassSector(degrees: Int): Int {
    val sector = (degrees.toDouble() / DEGREES_PER_SECTOR).roundToInt()
    return sector.mod(compassPoints.size)
}

@Serializable
internal data class Station(
    val id: String,
    val name: String,
    val direction: Int? = null,
) {
    // The portal uses this ID threshold for its icons, not a guaranteed stop type.
    @Transient
    val isTramStop = id.toInt() >= 10_000

    val compassPoint: String?
        get() = direction?.let { compassPoints[compassSector(it)] }

    @Transient
    val subtitle = direction?.let { "${compassNames[compassSector(it)]} · #$id" } ?: "#$id"

    val compassDegrees: Int?
        get() = direction?.let { compassSector(it) * DEGREES_PER_SECTOR }
}

internal class StationCatalog(
    stations: List<Station>,
) {
    private val stops =
        stations.sortedWith(
            compareByDescending<Station> { it.isTramStop }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name },
        )

    fun search(query: String): List<Station> {
        val text = query.trim()
        return stops.filter { it.name.contains(text, ignoreCase = true) }
    }
}
