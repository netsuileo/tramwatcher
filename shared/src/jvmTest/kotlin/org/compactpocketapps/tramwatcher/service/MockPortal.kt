package org.compactpocketapps.tramwatcher.service

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpMethod
import io.ktor.http.content.TextContent
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.compactpocketapps.tramwatcher.api.PortalApi
import org.compactpocketapps.tramwatcher.api.PortalHttpClient
import org.compactpocketapps.tramwatcher.api.PortalTokenCache

internal fun portal(response: suspend (String, JsonObject) -> String): PortalApi {
    val client =
        HttpClient(MockEngine) {
            engine {
                addHandler { request ->
                    if (request.method == HttpMethod.Get) return@addHandler respond("test-token")
                    val body = (request.body as TextContent).text
                    val envelope = Json.parseToJsonElement(body).jsonObject
                    val command = envelope.getValue("cd").jsonPrimitive.content
                    respond(response(command, envelope.getValue("data").jsonObject))
                }
            }
        }
    return PortalApi(PortalHttpClient(client, PortalTokenCache()))
}
