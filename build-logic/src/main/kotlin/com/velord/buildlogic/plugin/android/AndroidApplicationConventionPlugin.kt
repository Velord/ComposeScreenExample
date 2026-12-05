package com.velord.buildlogic.plugin.android

import com.android.build.api.dsl.ApplicationExtension
import com.velord.buildlogic.util.applyPlugin
import com.velord.buildlogic.util.configureCompileSdk
import com.velord.buildlogic.util.implementationBundle
import com.velord.buildlogic.util.javaVersion
import com.velord.buildlogic.util.minApi
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

class AndroidApplicationConventionPlugin : Plugin<Project> {

    override fun apply(target: Project) = with(target) {
        applyPlugin("android-application")
        implementationBundle("logging-kmp")

        extensions.configure<ApplicationExtension> {
            compileSdk { target.configureCompileSdk(this) }

            defaultConfig {
                minSdk = target.minApi
            }

            compileOptions {
                sourceCompatibility = target.javaVersion
                targetCompatibility = target.javaVersion
            }

            lint {
                lintConfig = rootProject.file("config/lint/lint.xml")
                abortOnError = true
                warningsAsErrors = false
                checkDependencies = true
                baseline = rootProject.file("config/lint/lint-baseline.xml")
            }
        }
    }
}
