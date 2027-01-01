plugins {
    alias(libs.plugins.convention.multiplatform.library)
}

kotlin {
    android {
        namespace = "com.velord.infrastructure.di"

        withHostTest {
            isReturnDefaultValues = true
        }
    }

    sourceSets {
        commonMain.dependencies {
            // Module Infrastructure
            implementation(projects.infrastructure.config)
            // Module Model
            implementation(projects.model)
            // Module Domain
            implementation(projects.domain.usecaseSetting)
            implementation(projects.domain.usecaseMovie)
            implementation(projects.domain.usecaseCamera)
            implementation(projects.domain.usecaseEvent)
            implementation(projects.domain.usecaseAuth)
            implementation(projects.domain.usecaseBilling)
            // Module Data Source
            implementation(projects.data.backend)
            implementation(projects.data.datastore)
            implementation(projects.data.appstate)
            implementation(projects.data.gateway)
            implementation(projects.data.db)
            implementation(projects.data.localization)
            implementation(projects.data.os)
            // Module UI
            implementation(projects.ui.sharedviewmodel)
            // Module UI Feature
            implementation(projects.ui.featureDemo)
            implementation(projects.ui.featureDemoAccount)
            implementation(projects.ui.featureCamerarecording)
            implementation(projects.ui.featureBottomnavigation)
            implementation(projects.ui.featureSetting)
            implementation(projects.ui.featureSplash)
            implementation(projects.ui.featureFlowsummator)
            implementation(projects.ui.featureMovie)
            implementation(projects.ui.featureDemoDialog)
            // Template
            implementation(libs.bundles.kotlin.all)
            // Koin
            implementation(libs.koin.core)
            implementation(libs.koin.compose.viewmodel)
        }
        androidMain.dependencies {
            // Module Core
            implementation(projects.core.coreUi)
        }
        commonTest.dependencies {
            // Kotlin Testing
            implementation(libs.kotlin.test)
            // Testing
            implementation(libs.koin.test)
        }
    }
}

tasks.named<Test>("desktopTest") {
    systemProperty("user.home", temporaryDir.absolutePath)
}

tasks.register("koinGraphTest") {
    group = "verification"
    description = "Runs Koin graph verification on Android and Desktop."
    dependsOn("testAndroidHostTest", "desktopTest")
}

tasks.named("check") {
    dependsOn("koinGraphTest")
}
