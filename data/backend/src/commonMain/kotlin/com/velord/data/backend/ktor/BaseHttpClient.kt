package com.velord.data.backend.ktor

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.HttpClientEngineFactory

internal expect fun platformHttpClientEngineFactory(): HttpClientEngineFactory<*>

internal abstract class BaseHttpClient(configure: HttpClientConfig<*>.() -> Unit) {

    protected val client = HttpClient(platformHttpClientEngineFactory(), configure)

    fun close() = client.close()
}
