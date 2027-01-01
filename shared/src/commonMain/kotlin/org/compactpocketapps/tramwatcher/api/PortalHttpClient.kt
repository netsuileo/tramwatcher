package org.compactpocketapps.tramwatcher.api

import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.content.TextContent
import io.ktor.http.isSuccess
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.io.IOException

// Use the ASCII form of маршрут.екатеринбург.рф for the Java HTTP engine.
private const val PORTAL_API_URL = "https://xn--80axnakf7a.xn--80acgfbsl1azdqr.xn--p1ai/php/apiRequest.php"
private const val PORTAL_TOKEN_URL = "https://s3.spb.sprinthost.ru/s3-918546/its.time.to.take.that.tram.txt"
private const val CONNECT_TIMEOUT_MILLIS = 12_000L
private const val REQUEST_TIMEOUT_MILLIS = 20_000L

private val PORTAL_CONTENT_TYPE = ContentType.parse("text/plain;charset=UTF-8")
private val sessionTokenCache = PortalTokenCache()

internal class PortalHttpClient(
    private val client: HttpClient = createHttpClient(),
    private val tokenCache: PortalTokenCache = sessionTokenCache,
) {
    suspend fun getToken(): String = tokenCache.getOrFetch { fetchToken() }

    suspend fun postCommand(
        command: String,
        body: String,
    ): String {
        // The portal uses a bare query string and expects JSON sent as plain text.
        val response =
            client.post("$PORTAL_API_URL?$command") {
                setBody(TextContent(body, PORTAL_CONTENT_TYPE))
            }
        if (!response.status.isSuccess()) {
            throw PortalApiException("Portal returned HTTP ${response.status.value}.")
        }
        return response.bodyAsText()
    }

    fun close() = client.close()

    private suspend fun fetchToken(): String =
        try {
            val response = client.get(PORTAL_TOKEN_URL)
            if (!response.status.isSuccess()) {
                throw PortalApiException("Token server returned HTTP ${response.status.value}.")
            }
            response.bodyAsText().trim().ifEmpty {
                throw PortalApiException("Token server returned an empty token.")
            }
        } catch (_: IOException) {
            throw PortalApiException("Could not reach the portal token server. Try again.")
        }
}

private fun createHttpClient(): HttpClient =
    HttpClient {
        followRedirects = false
        install(HttpTimeout) {
            connectTimeoutMillis = CONNECT_TIMEOUT_MILLIS
            requestTimeoutMillis = REQUEST_TIMEOUT_MILLIS
        }
    }

internal class PortalTokenCache {
    private val mutex = Mutex()
    private var token: String? = null

    suspend fun getOrFetch(fetch: suspend () -> String): String =
        mutex.withLock {
            token ?: fetch().also { token = it }
        }
}
