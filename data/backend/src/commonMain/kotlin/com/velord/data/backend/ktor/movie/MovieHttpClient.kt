package com.velord.data.backend.ktor.movie

import com.velord.data.backend.ktor.BaseHttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logger
import io.ktor.client.plugins.logging.Logging
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.URLProtocol
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json
import kotlin.time.Clock

private const val MOVIE_HOST = "api.themoviedb.org"
private const val DEVICE_TIME_HEADER = "deviceTime"
private const val REQUEST_TIMEOUT_MILLIS = 2_000L

private val defaultLogger = object : Logger {

    override fun log(message: String) {
        println(message)
    }
}

internal class MovieHttpClient : BaseHttpClient(
    configure = {
        install(Logging) {
            logger = defaultLogger
            level = LogLevel.BODY
            filter { request ->
                request.url.host.contains(MOVIE_HOST)
            }
        }
        expectSuccess = true
        install(HttpTimeout) {
            requestTimeoutMillis = REQUEST_TIMEOUT_MILLIS
        }
        install(ContentNegotiation) {
            json(
                json = Json {
                    ignoreUnknownKeys = true
                    isLenient = true
                    allowStructuredMapKeys = true
                    prettyPrint = true
                    useArrayPolymorphism = true
                },
            )
        }
        defaultRequest {
            contentType(ContentType.Application.Json)

            url.protocol = URLProtocol.HTTPS
            url.host = MOVIE_HOST

            header(DEVICE_TIME_HEADER, Clock.System.now().toEpochMilliseconds().toString())
        }
    },
) {

    suspend fun get(block: HttpRequestBuilder.() -> Unit): HttpResponse = client.get(block = block)
}
