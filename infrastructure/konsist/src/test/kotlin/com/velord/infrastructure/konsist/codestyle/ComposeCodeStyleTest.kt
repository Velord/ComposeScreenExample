package com.velord.infrastructure.konsist.codestyle

import com.lemonappdev.konsist.api.declaration.KoFileDeclaration
import com.lemonappdev.konsist.api.declaration.KoFunctionDeclaration
import com.lemonappdev.konsist.api.verify.assertFalse
import com.lemonappdev.konsist.api.verify.assertTrue
import com.velord.infrastructure.konsist.ActiveProjectSource.projectFileRoster
import com.velord.infrastructure.konsist.COMMON_SOURCE_SET
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtExpression
import org.jetbrains.kotlin.psi.KtLambdaExpression
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtProperty
import org.jetbrains.kotlin.psi.KtPsiUtil
import org.jetbrains.kotlin.psi.KtQualifiedExpression
import org.jetbrains.kotlin.psi.psiUtil.collectDescendantsOfType
import org.jetbrains.kotlin.psi.psiUtil.getStrictParentOfType
import kotlin.test.Test
import kotlin.test.assertTrue

private const val PREVIEW = "Preview"
private const val PREVIEW_COMBINED = "${PREVIEW}Combined"
private const val COMPOSABLE_ANNOTATION = "@$COMPOSABLE"
private const val PREVIEW_FUNCTION = "private fun ${PREVIEW}() {"
private const val STATE_SUFFIX = "State"
private const val STATE_FACTORY_SUFFIX = "${STATE_SUFFIX}Of"

private val EMPTY_MODIFIER_ARGUMENT_REGEX = Regex("""(?m)^\s*modifier\s*=\s*$MODIFIER\s*,\s*$""")

private val composeScreenFileRoster by lazy {
    projectFileRoster.filter { file ->
        file.hasFunction {
            it.isTopLevel && it.name.removeSuffix("Impl").endsWith(SCREEN_SUFFIX) &&
                it.hasAnnotationWithName(COMPOSABLE)
        }
    }
}

private val screenPreviewRoster by lazy {
    screenFileRoster.union(composeScreenFileRoster)
        .flatMap { it.functions() }
        .filter { it.hasAnnotationWithName(PREVIEW, PREVIEW_COMBINED) }
}

class ComposeCodeStyleTest {

    @Test
    fun `compose screen roster should not be empty`() {
        assertTrue(screenFileRoster.isNotEmpty())
        assertTrue(composeScreenFileRoster.isNotEmpty())
    }

    @Test
    fun `screen preview declarations should use project preview shape`() {
        composeScreenFileRoster.assertTrue { file ->
            screenPreviewRoster.any { it.path == file.path }
        }
        screenPreviewRoster.assertTrue { function ->
            val annotation = function.annotations.first()
            val header = "${annotation.text}\n$COMPOSABLE_ANNOTATION\n$PREVIEW_FUNCTION\n"
            function.isTopLevel && function.text.startsWith(header)
        }
    }

    @Test
    fun `common screen previews should use PreviewCombined`() {
        screenPreviewRoster
            .filter { it.sourceSetName == COMMON_SOURCE_SET }
            .assertFalse { it.hasAnnotationWithName(PREVIEW) }
    }

    @Test
    fun `compose state declarations should use State suffixed vals without delegation`() {
        assertNoKotlinViolations { source ->
            source.collectDescendantsOfType<KtProperty>()
                .filter { it.violatesComposeStateRule() }
                .map { source.text.lineNumberAt(it.textOffset) }
        }
    }

    @Test
    fun `compose calls with several parameters should use one parameter per line`() {
        projectFileRoster.assertTrue { file ->
            val calls = composeNamesByPath.getValue(file.path)
            val violation = file.text.lines().withIndex().firstOrNull { (_, line) ->
                isCompactComposeCallWithSeveralParameters(calls, line)
            }

            if (violation != null) {
                val msg = "Name: ${file.name}. FAILED. " +
                    "Compose call at line ${violation.index + 1} " +
                    "should use one parameter per line."
                println(msg)
            }

            violation == null
        }
    }

    @Test
    fun `empty Modifier arguments should be omitted`() {
        projectFileRoster.assertTrue { file ->
            val violation = EMPTY_MODIFIER_ARGUMENT_REGEX.find(file.text)

            if (violation != null) {
                val lineNumber = file.text.lineNumberAt(violation.range.first)
                val msg = "Name: ${file.name}. FAILED. " +
                    "Empty Modifier argument at line $lineNumber should be omitted."
                println(msg)
            }

            violation == null
        }
    }

    @Test
    fun `default Modifier parameters should be used by callers`() {
        val callsByFile = projectFileRoster.associateWith { file ->
            file.kotlinSource.collectDescendantsOfType<KtCallExpression>()
        }
        projectFileRoster
            .flatMap { it.functions() }
            .filter { it.hasPrivateModifier || it.hasInternalModifier }
            .filter { it.hasAnnotationWithName(COMPOSABLE) }
            .assertTrue { function ->
                val index = function.parameters.indexOfFirst {
                    it.type.bareSourceType == MODIFIER && it.defaultValue == MODIFIER
                }
                if (index < 0) return@assertTrue true

                val name = function.parameters[index].name
                callsByFile.any { (file, callRoster) ->
                    val callee = file.callNameFor(function) ?: return@any false

                    callRoster.any { call ->
                        call.calleeExpression?.text == callee && call.hasCustomModifier(name, index)
                    }
                }
            }
    }
}

private fun KtProperty.violatesComposeStateRule(): Boolean {
    if (isLocal.not()) return false
    if (getStrictParentOfType<KtNamedFunction>()?.isComposable() != true) return false
    if (hasDelegate()) return true
    if (isVar.not() && name?.endsWith(STATE_SUFFIX) == true) return false

    return initializer?.createsState() == true
}

// PSI checks the factory name and a wrapper's final lambda expression, without inferring types.
private fun KtExpression.createsState(): Boolean {
    val expression = KtPsiUtil.deparenthesize(this)
    val selector = (expression as? KtQualifiedExpression)?.selectorExpression ?: expression
    val call = selector as? KtCallExpression ?: return false
    if (call.calleeExpression?.text?.endsWith(STATE_FACTORY_SUFFIX) == true) return true

    val lambda = call.valueArguments.lastOrNull()?.getArgumentExpression() as? KtLambdaExpression
    return lambda?.bodyExpression?.statements?.lastOrNull()?.createsState() == true
}

private fun isCompactComposeCallWithSeveralParameters(
    composeCallNameRoster: Set<String>,
    line: String,
): Boolean {
    val lineTrimmed = line.trimStart()
    if (lineTrimmed.firstOrNull()?.isUpperCase() != true) return false
    if (lineTrimmed.contains("(").not()) return false
    if (lineTrimmed.contains(")").not()) return false
    if (lineTrimmed.endsWith("{")) return false

    val callName = lineTrimmed.substringBefore("(")
    if (callName.contains(".")) return false
    if (composeCallNameRoster.contains(callName).not()) return false

    val argumentText = lineTrimmed
        .substringAfter("(")
        .substringBeforeLast(")")

    return topLevelArgumentCount(argumentText) > 1
}

// shortcut: Match visible names. Use type resolution if overloaded composables need disambiguation.
private fun KoFileDeclaration.callNameFor(function: KoFunctionDeclaration): String? {
    if (path == function.path) return function.name
    if (function.hasPrivateModifier || moduleName != function.moduleName) return null

    val imported = imports.firstOrNull { it.name == function.fullyQualifiedName }
    if (imported != null) return imported.alias?.name ?: function.name

    val owner = function.packagee?.name
    if (packagee?.name == owner) return function.name

    return function.name.takeIf { imports.any { it.isWildcard && it.name == owner } }
}

private fun KtCallExpression.hasCustomModifier(name: String, index: Int): Boolean {
    val arguments = valueArgumentList?.arguments ?: return false
    val argument = arguments.firstOrNull { it.getArgumentName()?.asName?.asString() == name }
        ?: arguments.getOrNull(index)?.takeUnless { it.isNamed() }
        ?: return false

    val value = KtPsiUtil.deparenthesize(argument.getArgumentExpression()) ?: return false

    return value.text != MODIFIER
}
