plugins {
    alias(libs.plugins.convention.multiplatform.library)
    alias(libs.plugins.ksp)
}

kotlin {
    android {
        namespace = "com.velord.data.auth"
    }

    sourceSets {
        commonMain.dependencies {
            // Module Model
            api(projects.model)
            // Koin
            implementation(libs.koin.core)
            api(libs.koin.annotation)
        }

        androidMain.dependencies {
            // Module Infrastructure
            implementation(projects.infrastructure.config)
            // Firebase
            implementation(project.dependencies.platform(libs.google.firebase.bom))
            implementation(libs.google.firebase.auth)
            implementation(libs.bundles.google.firebase.appcheck)

            // Android Credential Manager
            implementation(libs.androidx.credentials)
            implementation(libs.androidx.credentials.below13)
            implementation(libs.google.identity.googleid)

            // Kotlin Coroutine
            implementation(libs.kotlin.coroutine.play.service)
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
