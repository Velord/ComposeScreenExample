package com.velord.infrastructure.konsist.architecture

import com.velord.infrastructure.konsist.ActiveProjectSource
import com.velord.infrastructure.konsist.ActiveProjectSource.repoRoot
import com.velord.infrastructure.konsist.BUILD_FILE_NAME
import com.velord.infrastructure.konsist.SOURCE_FOLDER_NAME
import com.velord.infrastructure.konsist.codestyle.assertNoKotlinViolations
import com.velord.infrastructure.konsist.codestyle.lineNumberAt
import com.velord.infrastructure.konsist.projectPath
import org.jetbrains.kotlin.psi.KtDotQualifiedExpression
import org.jetbrains.kotlin.psi.KtFile
import org.jetbrains.kotlin.psi.psiUtil.collectDescendantsOfType
import org.w3c.dom.Element
import java.io.File
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.test.Test
import kotlin.test.assertEquals

private const val HOST_MODULE = "app/android"
private const val RESOURCE_MODULE = "core/core-resource"
private const val TEXT_ROOT = "$RESOURCE_MODULE/src/androidMain/res/values"
private val WIDGET_MODULES = setOf("ui/widget-counter", "ui/widget-refreshableimage")
private val RESOURCE_MODULES = setOf(
    HOST_MODULE,
    RESOURCE_MODULE,
    "infrastructure/navigation",
    "ui/feature-bottomnavigation",
) + WIDGET_MODULES
private val UI_RESOURCE_IMPORT = Regex("""(?:^|\.)ui\.res(?:\.|$)""")
private val ENABLED_ANDROID_RESOURCES = Regex("""androidResources\s*\{[^}]*\benable\s*=\s*true\b""")
private val ANDROID_R_IMPORT = Regex("""(?:^|\.)R\.(\w+)""")
private val PLATFORM_REFERENCE_TYPES = setOf("id", "layout", "navigation")
private val ANDROID_TEXT_TYPES = setOf("string", "plurals", "string-array", "array")
private val STRING_REFERENCE = Regex("""@string/(\w+)""")
private val LAUNCHER_LABEL = Regex("""android:label\s*=\s*"([^"]+)"""")
private val LABEL_PLACEHOLDER = Regex("""\$\{(\w+)}""")

class AndroidResourceTest {

    @Test
    fun `Kotlin should use shared content resources`() {
        assertNoKotlinViolations(KtFile::androidLookupLineRoster)
    }

    @Test
    fun `Android resources should be confined to platform integrations`() {
        val modules = ActiveProjectSource.moduleDirectoryRoster
        assertEquals(emptySet(), RESOURCE_MODULES - modules, "Resource modules must be active.")

        val violations = modules.filter { module ->
            val directory = repoRoot.resolve(module)
            val gradleFile = directory.resolve(BUILD_FILE_NAME)
            val gradle = if (gradleFile.isFile) gradleFile.readText() else ""
            val resources = directory.androidResourceDirectoryRoster()
            val enabled = ENABLED_ANDROID_RESOURCES.containsMatchIn(gradle)
            module !in RESOURCE_MODULES && (enabled || resources.isNotEmpty())
        }
        assertEquals(emptyList(), violations, "Use shared resources in these modules.")
    }

    @Test
    fun `Android text resources should be limited to launcher and widget fallbacks`() {
        val parser = DocumentBuilderFactory.newInstance().apply {
            setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "")
            setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "")
        }.newDocumentBuilder()
        val modules = ActiveProjectSource.moduleDirectoryRoster.map(repoRoot::resolve)
        val resourceFiles = modules
            .flatMap { module -> module.androidResourceDirectoryRoster() }
            .flatMap { directory ->
                directory.walkTopDown().filter { it.isFile && it.extension == "xml" }
            }
        val labelRoster = repoRoot.resolve(HOST_MODULE).launcherLabelRoster()
        val widgetXml = resourceFiles.filter { file ->
            val directory = file.parentFile.name
            val path = file.projectPath()
            val isWidget = path.substringBefore("/src/") in WIDGET_MODULES
            isWidget && (directory.startsWith("layout") || directory.startsWith("xml") &&
                file.readText().contains("<appwidget-provider"))
        }
        val textReferences = (labelRoster + widgetXml.map { it.readText() })
            .flatMap { text -> STRING_REFERENCE.findAll(text).map { it.groupValues[1] } }
            .toSet()
        val violations = resourceFiles
            .filter { file -> file.parentFile.name.startsWith("values") }
            .flatMap { file ->
                val path = file.projectPath()
                val elements = parser.parse(file).documentElement.childNodes
                (0 until elements.length)
                    .mapNotNull { index -> elements.item(index) as? Element }
                    .filter { element -> element.resourceType() in ANDROID_TEXT_TYPES }
                    .filterNot { element ->
                        element.resourceType() == "string" &&
                            path.substringBeforeLast('/') == TEXT_ROOT &&
                            element.getAttribute("name") in textReferences
                    }
                    .map { element -> "$path:${element.getAttribute("name")}" }
            }
        assertEquals(emptyList(), violations, "Use shared localization for app text.")
    }
}

private fun File.sourceSetRoster() = resolve(SOURCE_FOLDER_NAME).listFiles().orEmpty()

private fun File.androidResourceDirectoryRoster(): List<File> = sourceSetRoster()
    .map { sourceSet -> sourceSet.resolve("res") }
    .filter(File::isDirectory)

private fun File.launcherLabelRoster(): List<String> = sourceSetRoster()
    .map { it.resolve("AndroidManifest.xml") }
    .filter(File::isFile)
    .mapNotNull { file ->
        val manifest = file.readText()
        if (manifest.contains("android.intent.category.LAUNCHER").not()) return@mapNotNull null
        val label = LAUNCHER_LABEL
            .find(manifest)?.groupValues
            ?.get(1)
            ?: return@mapNotNull null
        val id = LABEL_PLACEHOLDER
            .matchEntire(label)?.groupValues
            ?.get(1)
            ?: return@mapNotNull label

        val gradle = resolve(BUILD_FILE_NAME).readText()
        val binding = Regex("""manifestPlaceholders\["$id"]\s*=\s*"([^"]+)"""")
        binding.find(gradle)?.groupValues?.get(1)
    }

private fun Element.resourceType(): String =
    if (tagName == "item") getAttribute("type") else tagName

private fun KtFile.androidLookupLineRoster(): List<Int> {
    val androidRNameRoster = importDirectives
        .filter { it.importedFqName?.shortName()?.asString() == "R" }
        .mapNotNull { it.aliasName }
        .toSet() + "R"
    val imports = importDirectives.filter { directive ->
        val path = directive.importedFqName?.asString().orEmpty()
        val resourceType = ANDROID_R_IMPORT.find(path)?.groupValues?.get(1)
        UI_RESOURCE_IMPORT.containsMatchIn(path) ||
            resourceType != null && resourceType !in PLATFORM_REFERENCE_TYPES
    }
    val lookups = collectDescendantsOfType<KtDotQualifiedExpression>().filter { expression ->
        val receiver = expression.receiverExpression.text.substringAfterLast('.')
        receiver in androidRNameRoster &&
            expression.selectorExpression?.text !in PLATFORM_REFERENCE_TYPES
    }

    return (imports + lookups)
        .map { reference -> text.lineNumberAt(reference.textOffset) }
        .distinct()
}
