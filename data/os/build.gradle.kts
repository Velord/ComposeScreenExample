plugins {
    alias(libs.plugins.convention.multiplatform.library)
    alias(libs.plugins.ksp)
}

kotlin {
    android {
        namespace = "com.velord.data.os"
    }

    sourceSets {
        commonMain.dependencies {
            // Module Infrastructure
            implementation(projects.infrastructure.config)
            // Module Model
            implementation(projects.model)
            // Kotlin
            implementation(libs.kotlin.coroutine.core)
            // Kamera
            implementation(libs.kamera.core)
            // Koin
            implementation(libs.koin.core)
            api(libs.koin.annotation)
            // Logging
            implementation(libs.kermit)
        }

        androidMain.dependencies {
            // AndroidX
            implementation(libs.androidx.lifecycle.process)
            // Firebase
            implementation(project.dependencies.platform(libs.google.firebase.bom))
            implementation(libs.google.firebase.crashlytic)
        }

        // Koin reads the generated expect .module extension to emit Android and Desktop actuals.
        named("commonMain").configure {
            kotlin.srcDir("build/generated/ksp/metadata/commonMain/kotlin")
        }
    }
}

dependencies {
    // KSP
    add("kspCommonMainMetadata", libs.koin.ksp)
    add("kspAndroid", libs.koin.ksp)
    add("kspDesktop", libs.koin.ksp)
}

tasks.matching {
    it.name.startsWith("ksp") &&
        it.name != "kspCommonMainKotlinMetadata"
}.configureEach {
    dependsOn("kspCommonMainKotlinMetadata")
}
