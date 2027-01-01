pluginManagement {
    includeBuild("build-logic")

    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
    id("com.autonomousapps.build-health") version "3.21.0"
    id("org.jetbrains.kotlin.android") version "2.5.0" apply false
    id("org.jetbrains.kotlin.jvm") version "2.5.0" apply false
    id("org.jetbrains.kotlin.multiplatform") version "2.5.0" apply false
    id("com.android.application") version "9.5.3" apply false
    id("com.android.library") version "9.5.3" apply false
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google {
            content {
                includeGroupAndSubgroups("androidx")
                includeGroupAndSubgroups("com.android")
                includeGroupAndSubgroups("com.google")
            }
        }
        maven("https://androidx.dev/storage/compose-compiler/repository") {
            name = "Compose Compiler Snapshots"
            content { includeGroup("androidx.compose.compiler") }
        }
        mavenCentral()
        // Does not work
//        exclusiveContent {
//            forRepository { maven("https://jitpack.io") { name = "JitPack" } }
//            filter { includeGroup("com.github") }
//        }
        maven("https://oss.sonatype.org/content/repositories/snapshots/") {
            name = "Sonatype snapshots"
            mavenContent {
                snapshotsOnly()
            }
        }
        maven {
            setUrl("https://jitpack.io")
        }
    }
}

rootProject.name = "ComposeScreenExample"
// App
include(":app:android")
include(":app:desktop")
// Model
include(":model")
// Infrastructure
include(":infrastructure:util")
include(":infrastructure:navigation")
include(":infrastructure:di")
include(":infrastructure:config")
include(":infrastructure:konsist")
// Core
include(":core:core-ui")
include(":core:core-navigation")
include(":core:core-resource")
// Data Source
include(":data:backend")
include(":data:auth")
include(":data:billing")
include(":data:datastore")
include(":data:appstate")
include(":data:db")
include(":data:localization")
include(":data:gateway")
include(":data:os")
// Domain
include(":domain:usecase-setting")
include(":domain:usecase-movie")
include(":domain:usecase-camera")
include(":domain:usecase-event")
include(":domain:usecase-auth")
include(":domain:usecase-billing")
// UI
include(":ui:sharedviewmodel")
// UI Feature
include(":ui:feature-splash")
include(":ui:feature-camerarecording")
include(":ui:feature-bottomnavigation")
include(":ui:feature-demo-hintphonenumber")
include(":ui:feature-demo")
include(":ui:feature-demo-account")
include(":ui:feature-demo-shape")
include(":ui:feature-demo-modifier")
include(":ui:feature-demo-morph")
include(":ui:feature-demo-horizon")
include(":ui:feature-demo-dialog")
include(":ui:feature-flowsummator")
include(":ui:feature-setting")
include(":ui:feature-movie")
// UI Widget
include(":ui:widget-refreshableimage")
include(":ui:widget-counter")
