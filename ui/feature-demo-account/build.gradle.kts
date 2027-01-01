plugins {
    alias(libs.plugins.convention.multiplatform.library)
    alias(libs.plugins.multiplatform.compose)
    alias(libs.plugins.kotlin.compose)
}

kotlin {
    android {
        namespace = "com.velord.ui.feature.demo.account"
    }

    sourceSets {
        commonMain.dependencies {
            // Module Model
            implementation(projects.model)
            // Module Domain
            implementation(projects.domain.usecaseAuth)
            implementation(projects.domain.usecaseBilling)
            implementation(projects.domain.usecaseEvent)
            // Module Core
            implementation(projects.core.coreResource)
            implementation(projects.core.coreUi)
            // Module UI
            implementation(projects.ui.sharedviewmodel)
            // Kotlin
            implementation(libs.kotlin.coroutine.core)
            // Compose
            implementation(libs.compose.foundation)
            implementation(libs.compose.material3)
            implementation(libs.compose.runtime)
            implementation(libs.compose.ui)
            // AndroidX
            implementation(libs.androidx.lifecycle.runtime.compose)
        }

        androidMain.dependencies {
            // AndroidX
            implementation(libs.androidx.activity.compose)
        }
    }
}
