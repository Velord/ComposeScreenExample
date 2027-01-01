package com.velord.infrastructure.konsist.codestyle

import com.lemonappdev.konsist.api.declaration.KoFileDeclaration
import com.lemonappdev.konsist.api.verify.assertTrue
import com.velord.infrastructure.konsist.ActiveProjectSource
import com.velord.infrastructure.konsist.ActiveProjectSource.projectFileRoster
import org.jetbrains.kotlin.CoreEnvironmentDeprecation
import org.jetbrains.kotlin.cli.create
import org.jetbrains.kotlin.cli.jvm.compiler.EnvironmentConfigFiles
import org.jetbrains.kotlin.cli.jvm.compiler.KotlinCoreEnvironment
import org.jetbrains.kotlin.com.intellij.openapi.util.Disposer
import org.jetbrains.kotlin.com.intellij.psi.PsiComment
import org.jetbrains.kotlin.com.intellij.psi.PsiWhiteSpace
import org.jetbrains.kotlin.config.CompilerConfiguration
import org.jetbrains.kotlin.psi.KtBlockExpression
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtDotQualifiedExpression
import org.jetbrains.kotlin.psi.KtFile
import org.jetbrains.kotlin.psi.KtLambdaArgument
import org.jetbrains.kotlin.psi.KtNamedDeclaration
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtProperty
import org.jetbrains.kotlin.psi.KtPsiFactory
import org.jetbrains.kotlin.psi.KtUserType
import org.jetbrains.kotlin.psi.KtValueArgument
import org.jetbrains.kotlin.psi.psiUtil.allChildren
import org.jetbrains.kotlin.psi.psiUtil.collectDescendantsOfType
import org.jetbrains.kotlin.psi.psiUtil.parents
import java.io.File
import kotlin.test.assertEquals

internal const val COMPOSABLE = "Composable"
internal const val MODIFIER = "Modifier"
internal const val VIEW_MODEL_SUFFIX = "VM"
internal const val SCREEN_SUFFIX = "Screen"
private const val SCREEN_FILE_SUFFIX = "$SCREEN_SUFFIX.kt"
internal const val GOVERNANCE_SOURCE_ROOT = "infrastructure/konsist/src/"
internal const val HARD_WRAP = 100
private const val DEPENDENCIES = "dependencies"
private val WHITESPACE_REGEX = Regex("\\s+")

internal val projectClassRoster by lazy { projectFileRoster.flatMap { it.classes() } }
internal val screenFileRoster by lazy {
    projectFileRoster.filter { file -> file.path.endsWith(SCREEN_FILE_SUFFIX) }
}
internal val governanceFileRoster = projectFileRoster.filter { file ->
    ActiveProjectSource.relativePathOrNull(file.path)?.startsWith(GOVERNANCE_SOURCE_ROOT) == true
}

@OptIn(CoreEnvironmentDeprecation::class)
internal val kotlinSourceByFile by lazy {
    val disposable = Disposer.newDisposable()
    Runtime.getRuntime().addShutdownHook(Thread { Disposer.dispose(disposable) })
    val environment = KotlinCoreEnvironment.createForProduction(
        disposable,
        CompilerConfiguration.create(),
        EnvironmentConfigFiles.JVM_CONFIG_FILES,
    )
    val factory = KtPsiFactory(environment.project)
    ActiveProjectSource.projectKotlinFileRoster.associateWith { file ->
        val text = file.readText().removePrefix("\uFEFF").replace("\r\n", "\n")
        factory.createFile(file.name, text)
    }
}

internal val gradleDependencySectionsByFile by lazy {
    ActiveProjectSource.gradleScriptRoster.associateWith { file ->
        val source = kotlinSourceByFile.getValue(file)
        val blocks = source.collectDescendantsOfType<KtCallExpression> { call ->
            val name = call.calleeExpression?.text
            val receiver = (call.parent as? KtDotQualifiedExpression)?.receiverExpression
            name == DEPENDENCIES ||
                name == "apply" && receiver?.text?.substringAfterLast('.') == DEPENDENCIES
        }
        val sections = mutableMapOf<PsiComment?, MutableList<KtCallExpression>>()
        for (block in blocks) {
            val lambda = block.lambdaArguments.singleOrNull()?.getLambdaExpression()
            val body = lambda?.bodyExpression ?: continue
            var header: PsiComment? = null
            for (node in body.allChildren) {
                if (node is PsiWhiteSpace && node.text.count { it == '\n' } > 1) header = null
                if (node is PsiComment && node.text.startsWith("//")) {
                    if (node.prevSibling?.textContains('\n') == false) continue

                    header = node
                    sections[header] = mutableListOf()
                }

                val call = (node as? KtDotQualifiedExpression)?.selectorExpression ?: node
                if (call is KtCallExpression) {
                    sections.getOrPut(header) { mutableListOf() }.add(call)
                }
            }
        }

        sections
    }
}

internal val KoFileDeclaration.kotlinSource: KtFile
    get() = kotlinSourceByFile.getValue(File(path))

internal fun List<KoFileDeclaration>.assertLineStyle(
    requiredLines: Int = 2,
    isViolation: (List<String>, Int) -> Boolean,
) {
    assertTrue { file ->
        val lineRoster = file.text.lines()
        val violation = (0..(lineRoster.size - requiredLines)).firstOrNull { index ->
            isViolation(lineRoster, index)
        }
        if (violation != null) {
            println("${file.path}:${violation + 1}")
        }

        violation == null
    }
}

internal fun List<KoFileDeclaration>.assertLinePair(isViolation: (String, String) -> Boolean) {
    assertLineStyle { lines, index -> isViolation(lines[index], lines[index + 1]) }
}

internal fun List<KoFileDeclaration>.assertThreeLines(
    isViolation: (String, String, String) -> Boolean,
) {
    assertLineStyle(requiredLines = 3) { lines, index ->
        isViolation(lines[index], lines[index + 1], lines[index + 2])
    }
}

internal fun joinLine(currentLine: String, nextLine: String): String = compactWhitespace(
    "${currentLine.trimEnd()} ${nextLine.trimStart()}",
)

internal fun compactWhitespace(value: String): String = value
    .replace(WHITESPACE_REGEX, " ")
    .trim()

internal fun assertNoKotlinViolations(findLines: (KtFile) -> List<Int>) {
    val violations = projectFileRoster.flatMap { file ->
        findLines(file.kotlinSource).map { line -> "${file.path}:$line" }
    }
    assertEquals(emptyList(), violations)
}

internal val composeNamesByPath by lazy {
    val files = projectFileRoster.map { it.kotlinSource }
    projectFileRoster.map { it.path }.zip(files.composeCallNameRoster()).toMap()
}

private fun List<KtFile>.composeCallNameRoster(): List<Set<String>> {
    val declarations = flatMap { file -> file.declarations.filterIsInstance<KtNamedDeclaration>() }
    val names = declarations.mapNotNull { it.fqName?.asString() }.toSet()
    val functions = declarations.filterIsInstance<KtNamedFunction>()
        .filter { function -> function.isComposable() }
        .mapNotNull { it.fqName?.asString() }
        .toSet()

    return map { file -> file.composeCallNameRoster(functions, names) }
}

internal fun KtNamedFunction.isComposable() = annotationEntries.any { entry ->
    entry.shortName?.asString() == COMPOSABLE
}

private fun KtFile.composeCallNameRoster(
    functions: Set<String>,
    declared: Set<String>,
): Set<String> {
    val local = packageFqName.asString()
    val names = functions.asSequence()
        .filter { it.substringBeforeLast('.') == local }
        .map { it.substringAfterLast('.') }
        .toMutableSet()
    val external = mutableSetOf<String>()
    importDirectives.forEach { directive ->
        val path = directive.importedFqName?.asString() ?: return@forEach
        val name = directive.aliasName ?: path.substringAfterLast('.')
        if (directive.isAllUnder) {
            functions.filter { it.substringBeforeLast('.') == path }.forEach { function ->
                names += function.substringAfterLast('.')
            }
        } else if (path in functions) {
            names += name
        } else {
            names.remove(name)
            if (path !in declared && name.firstOrNull()?.isUpperCase() == true) external += name
        }
    }

    return names + externalUiStatements(external)
}

private fun KtFile.externalUiStatements(imports: Set<String>): Set<String> {
    if (imports.isEmpty()) return emptySet()

    val types = collectDescendantsOfType<KtUserType>().mapNotNull { type -> type.referencedName }

    return collectDescendantsOfType<KtCallExpression>().mapNotNull { call ->
        val name = call.calleeExpression?.text ?: return@mapNotNull null
        if (name !in imports || name in types) return@mapNotNull null
        if (call.parent !is KtBlockExpression) return@mapNotNull null

        val scope = call.parents.takeWhile { it !is KtNamedFunction }
        val assigned = scope.any { node ->
            node is KtProperty || node is KtValueArgument && node !is KtLambdaArgument
        }
        val owner = call.parents.filterIsInstance<KtNamedFunction>().firstOrNull()
        name.takeIf { assigned.not() && owner?.isComposable() == true }
    }.toSet()
}

internal fun String.lineNumberAt(offset: Int): Int =
    (0 until offset).count { index -> this[index] == '\n' } + 1

internal fun topLevelArgumentCount(argumentText: String): Int {
    if (argumentText.isBlank()) return 0

    var depth = 0
    var count = 1
    argumentText.forEach { char ->
        if (char == '(' || char == '[' || char == '{') depth++
        if (char == ')' || char == ']' || char == '}') depth--
        if (char == ',' && depth == 0) count++
    }

    return count
}
