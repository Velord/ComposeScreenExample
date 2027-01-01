package com.velord.infrastructure.konsist

import com.velord.infrastructure.konsist.ActiveProjectSource.repoRoot
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private val INCLUDE_CALL_REGEX = Regex("""^\s*include\s*\(""")

class ActiveProjectSourceTest {

    @Test
    fun `every included module source and build file remains governed`() {
        val includeCallCount = File(repoRoot, SETTINGS_FILE_NAME)
            .readLines()
            .count { line -> INCLUDE_CALL_REGEX.containsMatchIn(line) }
        val moduleDirectoryRoster = ActiveProjectSource.moduleDirectoryRoster
        assertTrue(moduleDirectoryRoster.isNotEmpty())
        assertEquals(includeCallCount, moduleDirectoryRoster.size)

        val sourceFileRoster = moduleDirectoryRoster.flatMap { directory ->
            val moduleDirectory = File(repoRoot, directory)
            val buildFile = File(moduleDirectory, BUILD_FILE_NAME)
            assertTrue(buildFile.isFile, buildFile.path)
            assertTrue(ActiveProjectSource.containsBuildFile(buildFile.path), buildFile.path)
            assertTrue(ActiveProjectSource.containsGradleScript(buildFile.path), buildFile.path)

            moduleDirectory.kotlinSources()
        }
        assertTrue(sourceFileRoster.isNotEmpty())
        val governedSourcePathRoster = ActiveProjectSource.projectFileRoster
            .map { file -> File(file.path).canonicalPath }
            .toSet()
        sourceFileRoster.forEach { file ->
            assertTrue(ActiveProjectSource.containsSource(file.path), file.path)
            assertTrue(file.canonicalPath in governedSourcePathRoster, file.path)
        }
    }

    @Test
    fun `root and standalone builds stay outside active module source`() {
        val rootBuildFile = File(repoRoot, BUILD_FILE_NAME)
        assertFalse(ActiveProjectSource.containsSource(rootBuildFile.path))
        assertFalse(ActiveProjectSource.containsBuildFile(rootBuildFile.path))
        assertTrue(ActiveProjectSource.containsGradleScript(rootBuildFile.path))

        val standaloneBuildRoster = repoRoot.walkTopDown()
            .onEnter { directory -> directory.name !in SKIPPED_DIRECTORY_NAMES }
            .filter { file -> file.isFile && file.name == BUILD_FILE_NAME }
            .filter { file -> file.parentFile != repoRoot }
            .filterNot { file -> ActiveProjectSource.containsBuildFile(file.path) }
            .toList()

        standaloneBuildRoster.forEach { buildFile ->
            assertFalse(ActiveProjectSource.containsGradleScript(buildFile.path), buildFile.path)
            buildFile.parentFile.kotlinSources().forEach { file ->
                assertFalse(ActiveProjectSource.containsSource(file.path), file.path)
            }
        }
    }
}

private fun File.kotlinSources() = resolve(SOURCE_FOLDER_NAME)
    .walkTopDown()
    .filter { file -> file.isFile && file.extension == "kt" }
