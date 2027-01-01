package com.velord.infrastructure.di

import android.content.Context
import android.content.ContextWrapper
import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.test.verify.verify

internal actual fun createGraphTestModuleRoster(): List<Module> {
    val contextModule = module { single<Context> { ContextWrapper(null) } }
    return createCommonAppModuleRoster() + contextModule
}

@OptIn(KoinExperimentalAPI::class)
internal actual fun Module.verifyPlatformGraph() {
    verify()
}
