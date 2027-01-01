package com.velord.infrastructure.konsist

import com.lemonappdev.konsist.api.Konsist
import java.io.File

internal const val SETTINGS_FILE_NAME = "settings.gradle.kts"
internal const val BUILD_FILE_NAME = "build.gradle.kts"
internal const val BUILD_LOGIC_MODULE_PATH = "build-logic"
internal const val SOURCE_FOLDER_NAME = "src"
internal const val COMMON_SOURCE_SET = "commonMain"
internal const val NETWORK_MODULE_SOURCE_ROOT = "data/backend/src/"
private const val GRADLE_BUILD_FILE_SUFFIX = ".gradle.kts"
private val KOTLIN_EXTENSIONS = setOf("kt", "kts")
internal val SKIPPED_DIRECTORY_NAMES = setOf(".git", ".gradle", ".idea", "build")
private val SKIPPED_KOTLIN_DIRECTORIES = SKIPPED_DIRECTORY_NAMES + setOf(".android", ".kotlin")
private val INCLUDE_MODULE_REGEX = Regex("""(?m)^\s*include\("(:[^"]+)"\)\s*$""")

internal object ActiveProjectSource {

    val repoRoot = generateSequence(File(System.getProperty("user.dir")).absoluteFile) {
        currentDirectory -> currentDirectory.parentFile
    }.first { currentDirectory ->
        File(currentDirectory, SETTINGS_FILE_NAME).isFile
    }
    val moduleDirectoryRoster = INCLUDE_MODULE_REGEX
        .findAll(File(repoRoot, SETTINGS_FILE_NAME).readText())
        .map { match -> match.groupValues[1].removePrefix(":").replace(':', '/') }
        .toSet()
    val projectScope by lazy { Konsist.scopeFromProject() }
    val projectFileRoster by lazy {
        projectScope.files.filter { file -> containsSource(file.path) }
    }
    val projectKotlinFileRoster by lazy {
        repoRoot.kotlinSourceFileRoster()
            .filter { file -> containsSource(file.path) || containsGradleScript(file.path) }
            .toList()
    }
    val gradleScriptRoster by lazy {
        projectKotlinFileRoster.filter { file ->
            file.name.endsWith(GRADLE_BUILD_FILE_SUFFIX) && containsGradleScript(file.path)
        }
    }
    val moduleBuildFileRoster by lazy {
        gradleScriptRoster.filter { file -> containsBuildFile(file.path) }
    }

    fun containsSource(path: String): Boolean {
        val relativePath = relativePathOrNull(path) ?: return false

        return relativePath.startsWith("$BUILD_LOGIC_MODULE_PATH/$SOURCE_FOLDER_NAME/") ||
            moduleDirectoryRoster.any { directory ->
                relativePath.startsWith("$directory/$SOURCE_FOLDER_NAME/")
            }
    }

    fun containsBuildFile(path: String): Boolean =
        relativePathOrNull(path)?.let(::isModuleBuildFile) == true

    fun containsGradleScript(path: String): Boolean {
        val relativePath = relativePathOrNull(path) ?: return false

        return relativePath == BUILD_FILE_NAME || isModuleBuildFile(relativePath) ||
            relativePath.startsWith("$BUILD_LOGIC_MODULE_PATH/") &&
            relativePath.endsWith(GRADLE_BUILD_FILE_SUFFIX)
    }

    fun relativePathOrNull(path: String): String? {
        val relativePath = runCatching {
            File(path).absoluteFile.projectPath()
        }

        return relativePath.getOrNull()
    }

    private fun isModuleBuildFile(path: String): Boolean =
        path == "$BUILD_LOGIC_MODULE_PATH/$BUILD_FILE_NAME" || moduleDirectoryRoster.any { module ->
            path == "$module/$BUILD_FILE_NAME"
        }

}

internal fun File.projectPath() = relativeTo(ActiveProjectSource.repoRoot).invariantSeparatorsPath

internal fun File.kotlinSourceFileRoster(): Sequence<File> = walkTopDown()
    .onEnter { directory -> directory.name !in SKIPPED_KOTLIN_DIRECTORIES }
    .filter { file -> file.isFile && file.extension in KOTLIN_EXTENSIONS }
