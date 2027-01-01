package com.velord.infrastructure.di

import org.koin.core.annotation.KoinExperimentalAPI
import org.koin.core.module.Module
import org.koin.test.verify.verify

internal actual fun createGraphTestModuleRoster(): List<Module> = createCommonAppModuleRoster()

@OptIn(KoinExperimentalAPI::class)
internal actual fun Module.verifyPlatformGraph() {
    verify()
}
