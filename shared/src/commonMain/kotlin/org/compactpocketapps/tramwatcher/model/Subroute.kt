package org.compactpocketapps.tramwatcher.model

import kotlinx.serialization.Serializable

@Serializable
internal data class Subroute(
    val id: Int,
    val name: String,
    val isMain: Boolean,
    val stations: List<Station>,
)
