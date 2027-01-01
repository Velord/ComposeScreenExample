plugins {
    alias(libs.plugins.convention.multiplatform.library)
    alias(libs.plugins.ksp)
}

kotlin {
    android {
        namespace = "com.velord.data.billing"
    }

    sourceSets {
        commonMain.dependencies {
            // Module Model
            api(projects.model)
            // Kotlin Coroutine
            api(libs.kotlin.coroutine.core)
            // Koin
            implementation(libs.koin.core)
            api(libs.koin.annotation)
        }

        androidMain.dependencies {
            // Module Infrastructure
            implementation(projects.infrastructure.config)
            // Google Play Billing
            implementation(libs.google.play.billing)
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
