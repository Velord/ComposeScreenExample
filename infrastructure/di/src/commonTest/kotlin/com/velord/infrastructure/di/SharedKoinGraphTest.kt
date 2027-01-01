package com.velord.infrastructure.di

import org.koin.core.module.Module
import org.koin.dsl.module
import kotlin.test.Test

class SharedKoinGraphTest {

    @Test
    fun verifiesAppModuleGraph() {
        val appModule = module { includes(createGraphTestModuleRoster()) }
        appModule.verifyPlatformGraph()
    }
}

internal expect fun createGraphTestModuleRoster(): List<Module>

internal expect fun Module.verifyPlatformGraph()
