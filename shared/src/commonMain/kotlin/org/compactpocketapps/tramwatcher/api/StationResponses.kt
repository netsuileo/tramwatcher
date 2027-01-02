package org.compactpocketapps.tramwatcher.api

import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.JsonTransformingSerializer
import kotlinx.serialization.json.intOrNull

@Serializable
internal data class StationRouteResponse(
    @Serializable(with = RouteNumberSerializer::class) val number: String,
    val routeTypeId: Int,
    val id: Int? = null,
    val name: String? = null,
)

@Serializable
internal data class StationForecastResponse(
    val routeTypeId: Int,
    @Serializable(with = RouteNumberSerializer::class) val routeNumber: String? = null,
    val arrivalTimeInSec: Int? = null,
    val whereGo: String? = null,
    val routeId: Int? = null,
    val subrouteId: Int? = null,
)

@Serializable
internal data class StationScheduleResponse(
    val points: List<SchedulePointResponse>? = null,
)

@Serializable
internal data class SchedulePointResponse(
    val time: String,
    val subroute: ScheduleSubrouteResponse? = null,
)

@Serializable
internal data class ScheduleSubrouteResponse(
    val lastStation: ScheduleDestinationResponse? = null,
)

@Serializable
internal data class ScheduleDestinationResponse(
    val name: String? = null,
)

// The portal sends route numbers as either JSON integers or strings.
private object RouteNumberSerializer : JsonTransformingSerializer<String>(String.serializer()) {
    override fun transformDeserialize(element: JsonElement): JsonElement =
        if (element is JsonPrimitive && !element.isString && element.intOrNull != null) {
            JsonPrimitive(element.content)
        } else {
            element
        }
}
