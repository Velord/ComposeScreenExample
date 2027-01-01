@file:Suppress("MatchingDeclarationName")

package com.velord.data.backend

import com.velord.data.backend.ktor.movie.MovieHttpClient
import org.koin.core.annotation.ComponentScan
import org.koin.core.annotation.Module
import org.koin.dsl.module
import org.koin.dsl.onClose

val httpModule = module {
    single { MovieHttpClient() } onClose { it?.close() }
}

@Module
@ComponentScan("com.velord.data.backend.ktor")
class BackendModule
