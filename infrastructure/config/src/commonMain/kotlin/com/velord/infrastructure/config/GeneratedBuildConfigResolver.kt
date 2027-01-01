package com.velord.infrastructure.config

class GeneratedBuildConfigResolver : BuildConfigResolver {

    override fun getBuildEnvironment(): BuildEnvironment =
        BuildEnvironment.valueOf(ProjectBuildConfig.buildEnvironment)

    override fun getNavigationLib(): NavigationLib {
        val navigationLibName = ProjectBuildConfig.navigationLib
        return NavigationLib.valueOf(navigationLibName)
    }

    override fun isDevelopDebug(): Boolean = getBuildEnvironment().isDevelop && isLoggingEnabled()

    override fun isLoggingEnabled(): Boolean = ProjectBuildConfig.isLoggingEnabled

    override fun getFirebaseApiKey(): String = ProjectBuildConfig.firebaseApiKey

    override fun getFirebaseProjectId(): String = ProjectBuildConfig.firebaseProjectId

    override fun getFirebaseAppId(): String = ProjectBuildConfig.firebaseAppId

    override fun getGoogleWebClientId(): String = ProjectBuildConfig.googleWebClientId

    override fun getPlayProductId(): String = ProjectBuildConfig.playProductId
}
