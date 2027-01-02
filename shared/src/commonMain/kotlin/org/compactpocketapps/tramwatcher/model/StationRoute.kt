package org.compactpocketapps.tramwatcher.model

import kotlinx.serialization.Required
import kotlinx.serialization.Serializable

@Serializable
internal data class StationRoute(
    val type: Transport?,
    val number: String,
    // Reject legacy cache entries without an ID field, but allow an explicit null.
    @Required val id: Int? = null,
    val name: String? = null,
)
