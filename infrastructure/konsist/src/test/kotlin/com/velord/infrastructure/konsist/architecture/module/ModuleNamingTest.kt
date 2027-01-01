package com.velord.infrastructure.konsist.architecture.module

import com.lemonappdev.konsist.api.declaration.KoFileDeclaration
import com.lemonappdev.konsist.api.verify.assertTrue
import com.velord.infrastructure.konsist.ActiveProjectSource
import com.velord.infrastructure.konsist.ActiveProjectSource.projectFileRoster
import com.velord.infrastructure.konsist.ActiveProjectSource.repoRoot
import com.velord.infrastructure.konsist.BUILD_LOGIC_MODULE_PATH
import com.velord.infrastructure.konsist.NETWORK_MODULE_SOURCE_ROOT
import com.velord.infrastructure.konsist.SOURCE_FOLDER_NAME
import com.velord.infrastructure.konsist.codestyle.governanceFileRoster
import com.velord.infrastructure.konsist.codestyle.lineNumberAt
import com.velord.infrastructure.konsist.codestyle.kotlinSourceByFile
import com.velord.infrastructure.konsist.projectPath
import org.jetbrains.kotlin.psi.KtClass
import org.jetbrains.kotlin.psi.KtEnumEntry
import org.jetbrains.kotlin.psi.psiUtil.collectDescendantsOfType
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val APP_MODULE_PATH = ":app"
private const val MODEL_MODULE_PATH = ":model"
private const val SHARED_VIEW_MODEL_MODULE_PATH = ":ui:sharedviewmodel"
private const val BUILD_LOGIC_PACKAGE_ROOT = "com.velord.buildlogic"
private const val APP_PACKAGE_ROOT = "com.velord.composescreenexample"
private const val MODEL_PACKAGE_ROOT = "com.velord.model"
private const val SHARED_VIEW_MODEL_PACKAGE_ROOT = "com.velord.ui.sharedviewmodel"
private const val KOTLIN_FOLDER_NAME = "kotlin"
private const val JAVA_FOLDER_NAME = "java"
private const val VERSION_CATALOG_PATH = "gradle/libs.versions.toml"
private const val PLUGIN_SECTION_HEADER = "[plugins]"
private const val ANDROID_PLUGIN_SECTION = "# Android"
private const val MULTIPLATFORM_PLUGIN_SECTION = "# Multiplatform"
private const val KOTLIN_PLUGIN_SECTION = "# Kotlin"
private const val STANDALONE_PLUGIN_SECTION = "# Standalone"
private const val GOOGLE_PLUGIN_SECTION = "# Google"
private const val CONVENTION_PLUGIN_SECTION = "# Convention"
private const val UTIL_SOURCE_ROOT = "infrastructure/util/src/"
private const val MODULE_LEAF_PATTERN = "[a-z0-9]+(?:-[a-z0-9]+)*"
private val NETWORK_CLASS_NAME_REGEX = Regex(
    """^(?:Request|Response)(?:[\p{Lu}\d_].*)?$|.*(?:Request|Response)$""",
)
private val LOWER_CASE_LEAF_REGEX = Regex(MODULE_LEAF_PATTERN)
private val USE_CASE_REGEX = Regex("usecase-$MODULE_LEAF_PATTERN")
private val CORE_REGEX = Regex("core-$MODULE_LEAF_PATTERN")
private val FEATURE_REGEX = Regex("feature-$MODULE_LEAF_PATTERN")
private val WIDGET_REGEX = Regex("widget-$MODULE_LEAF_PATTERN")
private val PACKAGE_DIRECTIVE_REGEX = Regex("""(?m)^\uFEFF?package\s+([A-Za-z0-9_.]+)\s*$""")
private val PLUGIN_DECLARATION_REGEX = Regex("""^[a-z0-9-]+\s*=\s*\{.+}$""")
private val PLUGIN_PREFIX_BY_SECTION = mapOf(
    STANDALONE_PLUGIN_SECTION to null,
    ANDROID_PLUGIN_SECTION to "android-",
    MULTIPLATFORM_PLUGIN_SECTION to "multiplatform-",
    KOTLIN_PLUGIN_SECTION to "kotlin-",
    GOOGLE_PLUGIN_SECTION to "google-",
    CONVENTION_PLUGIN_SECTION to "convention-",
)

class ModuleNamingTest {

    @Test
    fun `kotlin file should live under an allowed module naming family`() {
        projectFileRoster.assertTrue { file ->
            val module = ModulePath(file.moduleName)
            if (module.matchesNamingFamily()) return@assertTrue true

            println("${file.name}: module '$module' does not match an allowed naming family.")
            false
        }
    }

    @Test
    fun `kotlin file package root should match its module path`() {
        projectFileRoster.assertTrue { file ->
            val module = ModulePath(file.moduleName)
            val root = module.expectedPackageRoot() ?: return@assertTrue false
            val name = file.declaredPackageName() ?: return@assertTrue false
            if (name == root || name.startsWith("$root.")) return@assertTrue true

            println("${file.name}: package '$name' in '$module' should start with '$root'.")
            false
        }
    }

    @Test
    fun `package directive should match kotlin file location`() {
        projectFileRoster.assertTrue { file ->
            val expected = expectedPackageNameOrNull(file.path) ?: return@assertTrue true
            val name = file.declaredPackageName()
            if (name == expected) return@assertTrue true

            println("${file.name}: package '$name' does not match directory '$expected'.")
            false
        }
    }

    @Test
    fun `request and response class names should be limited to network code`() {
        val violationRoster = kotlinSourceByFile.asSequence()
            .filterNot { (file, _) -> file.projectPath().startsWith(NETWORK_MODULE_SOURCE_ROOT) }
            .flatMap { (file, source) ->
                val path = file.projectPath()
                source.collectDescendantsOfType<KtClass>()
                    .filterNot { declaration ->
                        declaration.isInterface() || declaration is KtEnumEntry
                    }
                    .filter { declaration ->
                        NETWORK_CLASS_NAME_REGEX.matches(declaration.name.orEmpty())
                    }
                    .filterNot { type -> isTransportPayload(path, type) }
                    .map { type ->
                        val line = source.text.lineNumberAt(type.textOffset)
                        "${path}:$line ${type.name}"
                    }
            }
            .sorted()
            .toList()
        val message = violationRoster.joinToString(
            "\n",
            "Reserve Request and Response class names for network code.\n",
        )
        assertTrue(violationRoster.isEmpty(), message)
    }

    @Test
    fun `module naming governance should centralize core module path and package root literals`() {
        val literalRoster = listOf(
            BUILD_LOGIC_MODULE_PATH,
            APP_MODULE_PATH,
            MODEL_MODULE_PATH,
            SHARED_VIEW_MODEL_MODULE_PATH,
            BUILD_LOGIC_PACKAGE_ROOT,
            APP_PACKAGE_ROOT,
            MODEL_PACKAGE_ROOT,
            SHARED_VIEW_MODEL_PACKAGE_ROOT,
        )

        val violationRoster = governanceFileRoster.flatMap { file ->
            literalRoster.mapNotNull { literal ->
                val count = file.text.split("\"$literal\"").size - 1
                if (count > 1) "${file.name}: $literal" else null
            }
        }
        assertTrue(violationRoster.isEmpty(), violationRoster.joinToString())
    }

    @Test
    fun `plugin aliases should match concern sections`() {
        val violationRoster = pluginDeclarationBySection().filter { (section, declaration) ->
            val alias = declaration.substringBefore("=").trim()
            if (section !in PLUGIN_PREFIX_BY_SECTION ||
                alias.matches(LOWER_CASE_LEAF_REGEX).not()
            ) {
                return@filter true
            }

            val prefix = PLUGIN_PREFIX_BY_SECTION[section]
            if (prefix == null) {
                PLUGIN_PREFIX_BY_SECTION.values.filterNotNull().any(alias::startsWith)
            } else {
                alias.startsWith(prefix).not()
            }
        }

        assertEquals(emptyList(), violationRoster)
    }

    @Test
    fun `plugin declarations should stay on one line`() {
        val violationRoster = pluginDeclarationRoster().filterNot { declaration ->
            declaration.matches(PLUGIN_DECLARATION_REGEX)
        }

        assertEquals(emptyList(), violationRoster)
    }

    private fun isTransportPayload(path: String, type: KtClass): Boolean {
        val name = type.name ?: return false
        if (isTransportErrorPath(path).not()) return false

        val packageName = type.containingKtFile.packageFqName.asString()
        val escaped = Regex.escape(name)
        val payload = Regex("""\b(?:val|var)\s+\w+\s*:\s*$escaped\s*=.*\b\w+Body\b""")
        return projectFileRoster.any { file ->
            val location = ActiveProjectSource.relativePathOrNull(file.path) ?: return@any false
            isTransportErrorPath(location) &&
                file.declaredPackageName() == packageName &&
                payload.containsMatchIn(file.text)
        }
    }

    private fun isTransportErrorPath(path: String): Boolean =
        path.startsWith(UTIL_SOURCE_ROOT) && "/exception/" in path

    private fun pluginDeclarationRoster(): List<String> = pluginSectionLineRoster().filter { line ->
        line.isNotBlank() && line.startsWith("#").not()
    }

    private fun pluginDeclarationBySection(): List<Pair<String, String>> {
        var section: String? = null
        return pluginSectionLineRoster().mapNotNull { line ->
            if (line.startsWith("#")) {
                section = line
                return@mapNotNull null
            }
            if (line.isBlank()) return@mapNotNull null

            (section ?: error("Plugin declaration '$line' has no concern section")) to line
        }
    }

    private fun pluginSectionLineRoster(): List<String> {
        val lineRoster = repoRoot.resolve(VERSION_CATALOG_PATH).readLines()
        val pluginSectionIndex = lineRoster.indexOf(PLUGIN_SECTION_HEADER)
        if (pluginSectionIndex == -1) error("$PLUGIN_SECTION_HEADER not found")

        return lineRoster.drop(pluginSectionIndex + 1).takeWhile { line ->
            line.startsWith("[").not()
        }
    }

    private fun expectedPackageNameOrNull(filePath: String): String? {
        val pathSegmentRoster = File(filePath).invariantSeparatorsPath.split('/')
        val sourceIndex = pathSegmentRoster.indexOf(SOURCE_FOLDER_NAME)
        if (sourceIndex == -1) return null

        val sourceRootIndex = pathSegmentRoster.indexOfFirst { segment ->
            segment == KOTLIN_FOLDER_NAME || segment == JAVA_FOLDER_NAME
        }
        if (sourceRootIndex <= sourceIndex) return null
        if (sourceRootIndex >= pathSegmentRoster.lastIndex) return null

        return pathSegmentRoster
            .subList(sourceRootIndex + 1, pathSegmentRoster.lastIndex)
            .joinToString(".")
    }

    private fun KoFileDeclaration.declaredPackageName(): String? {
        // Konsist 0.18.1 misses the package when a UTF-8 BOM precedes the directive.
        if (text.startsWith('\uFEFF').not()) return packagee?.name

        return PACKAGE_DIRECTIVE_REGEX.find(text)?.groupValues?.get(1)
    }
}

private class ModulePath(moduleName: String) {

    private val segmentRoster = moduleName.split(File.separatorChar)
    private val leafName = segmentRoster.last()
    private val value = if (moduleName == BUILD_LOGIC_MODULE_PATH) {
        moduleName
    } else {
        ":" + segmentRoster.joinToString(":")
    }

    fun matchesNamingFamily(): Boolean = when {
        value == BUILD_LOGIC_MODULE_PATH || value == MODEL_MODULE_PATH -> true
        value == APP_MODULE_PATH || value.startsWith(":app:") -> true
        value == SHARED_VIEW_MODEL_MODULE_PATH -> true
        segmentRoster.size != 2 -> false
        value.startsWith(":domain:") -> leafName.matches(USE_CASE_REGEX)
        value.startsWith(":data:") || value.startsWith(":infrastructure:") ->
            leafName.matches(LOWER_CASE_LEAF_REGEX)
        value.startsWith(":core:") -> leafName.matches(CORE_REGEX)
        value.startsWith(":ui:") ->
            leafName.matches(FEATURE_REGEX) || leafName.matches(WIDGET_REGEX)
        else -> false
    }

    fun expectedPackageRoot(): String? = when {
        value == BUILD_LOGIC_MODULE_PATH -> BUILD_LOGIC_PACKAGE_ROOT
        value == APP_MODULE_PATH || value.startsWith(":app:") -> APP_PACKAGE_ROOT
        value == MODEL_MODULE_PATH -> MODEL_PACKAGE_ROOT
        value == SHARED_VIEW_MODEL_MODULE_PATH -> SHARED_VIEW_MODEL_PACKAGE_ROOT
        value.startsWith(":domain:usecase-") ->
            "com.velord.usecase.${leafName.removePrefix("usecase-").replace('-', '.')}"
        value.startsWith(":data:") -> "com.velord.data.${leafName.replace('-', '.')}"
        value.startsWith(":core:core-") ->
            "com.velord.core.${leafName.removePrefix("core-").replace('-', '.')}"
        value.startsWith(":infrastructure:") ->
            "com.velord.infrastructure.${leafName.replace('-', '.')}"
        value.startsWith(":ui:feature-") ->
            "com.velord.ui.feature.${leafName.removePrefix("feature-").replace('-', '.')}"
        value.startsWith(":ui:widget-") ->
            "com.velord.ui.widget.${leafName.removePrefix("widget-").replace('-', '.')}"
        else -> null
    }

    override fun toString(): String = value
}
