package com.velord.infrastructure.konsist.architecture.module

import com.lemonappdev.konsist.api.declaration.KoTypeAliasDeclaration
import com.lemonappdev.konsist.api.declaration.combined.KoClassAndInterfaceAndObjectDeclaration
import com.lemonappdev.konsist.api.provider.KoReceiverTypeProvider
import com.lemonappdev.konsist.api.verify.assertFalse
import com.lemonappdev.konsist.api.verify.assertTrue
import com.velord.infrastructure.konsist.ActiveProjectSource
import com.velord.infrastructure.konsist.ActiveProjectSource.moduleBuildFileRoster
import com.velord.infrastructure.konsist.ActiveProjectSource.projectFileRoster
import com.velord.infrastructure.konsist.COMMON_SOURCE_SET
import com.velord.infrastructure.konsist.codestyle.gradleDependencySectionsByFile
import com.velord.infrastructure.konsist.codestyle.lineNumberAt
import com.velord.infrastructure.konsist.codestyle.projectClassRoster
import com.velord.infrastructure.konsist.projectPath
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val UI_FOLDER_NAME = "ui"
private const val DATA_GATEWAY_COMMON_PATH = "data/gateway/src/$COMMON_SOURCE_SET/kotlin/"
private const val GATEWAY_SUFFIX = "Gateway"
private const val DI_SOURCE_ROOT = "infrastructure/di/src/"
private val DATA_PROJECT_ACCESSOR_REGEX = Regex("""projects\.data\.[A-Za-z][A-Za-z0-9]*""")
private val DATA_PROJECT_PATH_REGEX = Regex("""project\(\s*["']:data:[^"']+["']\s*\)""")
private val APP_EVENT_REFERENCE_REGEX = Regex("""\bAppEvent\.""")
private val USE_CASE_CONSTRUCTOR_CALL_REGEX = Regex("""\b[A-Za-z][A-Za-z0-9]*UC\s*\(""")
private val USE_CASE_CONSTRUCTOR_LAMBDA_REGEX = Regex("""\b[A-Za-z][A-Za-z0-9]*UC\s*\{""")
private val USE_CASE_IMPORT_REGEX = Regex("""(?m)^import\s+com\.velord\.usecase\.""")
private val USE_CASE_BINDING_REGEX = Regex("""<\s*(?:\w+\.)*\w+UC\s*>\s*[({]""")

class ModuleDependencyTest {

    private val diFileRoster = projectFileRoster.filter { file ->
        val path = ActiveProjectSource.relativePathOrNull(file.path)
        path?.startsWith(DI_SOURCE_ROOT) == true && file.sourceSetName.endsWith("Main")
    }

    @Test
    fun `ui modules should not depend directly on data modules`() {
        val violationRoster = moduleBuildFileRoster
            .filter { file -> file.projectPath().startsWith("$UI_FOLDER_NAME/") }
            .flatMap { file ->
                file.readLines().withIndex().mapNotNull { (lineIndex, line) ->
                    line.takeIf(::isDirectDataDependency)?.let {
                        "${file.projectPath()}:${lineIndex + 1}"
                    }
                }
            }

        assertEquals(emptyList(), violationRoster)
    }

    @Test
    fun `project owned types should not have extensions in their owning target`() {
        projectFileRoster
            .flatMap { it.declarations() }
            .filterIsInstance<KoReceiverTypeProvider>()
            .assertFalse { extension ->
                val receiver = extension.receiverType ?: return@assertFalse false
                val owner = when (val type = receiver.sourceDeclaration) {
                    is KoClassAndInterfaceAndObjectDeclaration -> type.containingFile
                    is KoTypeAliasDeclaration -> type.containingFile
                    else -> return@assertFalse false
                }

                receiver.moduleName == owner.moduleName &&
                    receiver.sourceSetName == owner.sourceSetName
            }
    }

    @Test
    fun `gateway constructors should depend only on data sources or gateways`() {
        projectClassRoster
            .filter { it.name.endsWith(GATEWAY_SUFFIX) }
            .filter { gateway ->
                val path = ActiveProjectSource.relativePathOrNull(gateway.path)
                path?.startsWith(DATA_GATEWAY_COMMON_PATH) == true
            }
            .flatMap { it.constructors }
            .flatMap { it.parameters }
            .assertTrue { parameter ->
                val type = parameter.type.bareSourceType
                parameter.type.isFunctionType.not() &&
                    (type.endsWith(GATEWAY_SUFFIX) || type.endsWith("DataSource"))
            }
    }

    @Test
    fun `di modules should bind use cases to callable references`() {
        val violationRoster = diFileRoster
            .flatMap { file ->
                file.text.lines().withIndex().mapNotNull { (lineIndex, line) ->
                    val hasLambdaConstructor = USE_CASE_CONSTRUCTOR_LAMBDA_REGEX
                        .containsMatchIn(line)
                    val hasCallConstructor = USE_CASE_CONSTRUCTOR_CALL_REGEX.containsMatchIn(line)
                    val hasCallableReference = line.contains("::")
                    if (hasLambdaConstructor ||
                        hasCallConstructor && hasCallableReference.not()
                    ) {
                        "${file.name}:${lineIndex + 1}"
                    } else {
                        null
                    }
                }
            }

        assertEquals(emptyList(), violationRoster)
    }

    @Test
    fun `shared DI modules should not construct app events`() {
        val violationRoster = diFileRoster
            .filter { file -> file.sourceSetName == COMMON_SOURCE_SET }
            .flatMap { file ->
                file.text.lines().withIndex().mapNotNull { (lineIndex, line) ->
                    if (APP_EVENT_REFERENCE_REGEX.containsMatchIn(line)) {
                        "${file.name}:${lineIndex + 1}"
                    } else {
                        null
                    }
                }
            }

        assertEquals(emptyList(), violationRoster)
    }

    @Test
    fun `platform modules should not bind domain use cases`() {
        val violationRoster = diFileRoster
            .filter { file -> file.sourceSetName != COMMON_SOURCE_SET }
            .flatMap { file ->
                listOf(USE_CASE_IMPORT_REGEX, USE_CASE_BINDING_REGEX).mapNotNull { pattern ->
                    pattern.find(file.text)?.let { match ->
                        "${file.name}:${file.text.lineNumberAt(match.range.first)}"
                    }
                }
            }

        assertEquals(emptyList(), violationRoster)
    }

    @Test
    fun `DI checks cover shared and platform sources`() {
        assertTrue(diFileRoster.any { file -> file.sourceSetName == COMMON_SOURCE_SET })
        assertTrue(diFileRoster.any { file -> file.sourceSetName != COMMON_SOURCE_SET })
    }

    @Test
    fun `gradle build files dependencies must be grouped under section comments`() {
        val violationRoster = moduleBuildFileRoster.flatMap { file ->
            val sections = gradleDependencySectionsByFile.getValue(file)
            val path = file.projectPath()
            sections.flatMap { (header, calls) ->
                when {
                    header == null -> calls.map { call ->
                        val line = call.containingKtFile.text.lineNumberAt(call.textOffset)
                        "$path:$line -> ${call.text}"
                    }
                    header.text.trimEnd().endsWith('s', ignoreCase = true) -> {
                        val line = header.containingFile.text.lineNumberAt(header.textOffset)
                        listOf("$path:$line -> Section header must not end in 's': ${header.text}")
                    }
                    else -> emptyList()
                }
            }
        }

        assertEquals(emptyList(), violationRoster)
    }

    private fun isDirectDataDependency(line: String): Boolean {
        if (line.trimStart().startsWith("//")) return false

        return DATA_PROJECT_ACCESSOR_REGEX.containsMatchIn(line) ||
            DATA_PROJECT_PATH_REGEX.containsMatchIn(line)
    }
}
