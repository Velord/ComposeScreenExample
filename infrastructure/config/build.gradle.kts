import com.codingfeline.buildkonfig.compiler.FieldSpec.Type.BOOLEAN
import com.codingfeline.buildkonfig.compiler.FieldSpec.Type.STRING
import com.velord.buildlogic.model.BuildEnvironment
import com.velord.buildlogic.model.BuildType
import java.util.Properties

private val buildConfigPackage = "com.velord.infrastructure.config"
private val buildConfigObject = "ProjectBuildConfig"
private val debugNavigationLib = "Nav3"
private val releaseNavigationLib = "Nav3"
private val googleWebClientIdProperty = "firebase.googleWebClientId"

val localProperties = Properties().apply {
    val localPropertiesFile = rootProject.file("local.properties")
    if (localPropertiesFile.exists()) {
        localPropertiesFile.inputStream().use { load(it) }
    }
}

val firebaseApiKey: String = localProperties.getProperty("firebase.apiKey").orEmpty()
val firebaseProjectId: String = localProperties.getProperty("firebase.projectId").orEmpty()
val firebaseAppId: String = localProperties.getProperty("firebase.appId").orEmpty()
val googleWebClientId = providers.gradleProperty(googleWebClientIdProperty).orNull
    ?: localProperties.getProperty(googleWebClientIdProperty).orEmpty()
val playProductId = localProperties.getProperty("play.productId").orEmpty()

plugins {
    alias(libs.plugins.convention.build.config)
}

kotlin {
    android {
        namespace = "com.velord.infrastructure.config"
    }
}

buildkonfig {
    packageName = buildConfigPackage
    objectName = buildConfigObject

    defaultConfigs {
        buildConfigField(STRING, "googleWebClientId", googleWebClientId)
        buildConfigField(STRING, "buildEnvironment", BuildEnvironment.Production.name)
        buildConfigField(BOOLEAN, "isLoggingEnabled", "true")
        buildConfigField(STRING, "navigationLib", debugNavigationLib)
        buildConfigField(STRING, "firebaseApiKey", firebaseApiKey)
        buildConfigField(STRING, "firebaseProjectId", firebaseProjectId)
        buildConfigField(STRING, "firebaseAppId", firebaseAppId)
        buildConfigField(STRING, "playProductId", playProductId)
    }

    BuildEnvironment.entries.forEach { environment ->
        val flavor = environment.variantName(BuildType.Debug)
        defaultConfigs(flavor) {
            buildConfigField(STRING, "buildEnvironment", environment.name)
            buildConfigField(BOOLEAN, "isLoggingEnabled", "true")
            buildConfigField(STRING, "navigationLib", debugNavigationLib)
            buildConfigField(STRING, "firebaseApiKey", firebaseApiKey)
            buildConfigField(STRING, "firebaseProjectId", firebaseProjectId)
            buildConfigField(STRING, "firebaseAppId", firebaseAppId)
        }
    }

    BuildEnvironment.entries.forEach { environment ->
        val flavor = environment.variantName(BuildType.Release)
        defaultConfigs(flavor) {
            buildConfigField(STRING, "buildEnvironment", environment.name)
            buildConfigField(BOOLEAN, "isLoggingEnabled", "false")
            buildConfigField(STRING, "navigationLib", releaseNavigationLib)
            buildConfigField(STRING, "firebaseApiKey", firebaseApiKey)
            buildConfigField(STRING, "firebaseProjectId", firebaseProjectId)
            buildConfigField(STRING, "firebaseAppId", firebaseAppId)
        }
    }
}
