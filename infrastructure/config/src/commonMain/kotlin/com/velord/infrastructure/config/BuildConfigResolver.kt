package com.velord.infrastructure.config

interface BuildConfigResolver {
    fun getBuildEnvironment(): BuildEnvironment
    fun getNavigationLib(): NavigationLib
    fun isDevelopDebug(): Boolean
    fun isLoggingEnabled(): Boolean
    fun getFirebaseApiKey(): String
    fun getFirebaseProjectId(): String
    fun getFirebaseAppId(): String
    fun getGoogleWebClientId(): String
    fun getPlayProductId(): String
}

