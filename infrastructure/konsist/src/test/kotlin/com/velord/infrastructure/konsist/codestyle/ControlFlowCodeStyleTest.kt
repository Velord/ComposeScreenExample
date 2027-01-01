package com.velord.infrastructure.konsist.codestyle

import com.velord.infrastructure.konsist.ActiveProjectSource.projectFileRoster
import com.velord.infrastructure.konsist.projectPath
import org.jetbrains.kotlin.com.intellij.psi.PsiWhiteSpace
import org.jetbrains.kotlin.lexer.KtTokens
import org.jetbrains.kotlin.psi.KtBinaryExpression
import org.jetbrains.kotlin.psi.KtBlockExpression
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtCallableDeclaration
import org.jetbrains.kotlin.psi.KtCatchClause
import org.jetbrains.kotlin.psi.KtClass
import org.jetbrains.kotlin.psi.KtDeclaration
import org.jetbrains.kotlin.psi.KtDeclarationContainer
import org.jetbrains.kotlin.psi.KtDotQualifiedExpression
import org.jetbrains.kotlin.psi.KtExpression
import org.jetbrains.kotlin.psi.KtFile
import org.jetbrains.kotlin.psi.KtForExpression
import org.jetbrains.kotlin.psi.KtFunction
import org.jetbrains.kotlin.psi.KtIfExpression
import org.jetbrains.kotlin.psi.KtLoopExpression
import org.jetbrains.kotlin.psi.KtNameReferenceExpression
import org.jetbrains.kotlin.psi.KtOperationReferenceExpression
import org.jetbrains.kotlin.psi.KtParameter
import org.jetbrains.kotlin.psi.KtParenthesizedExpression
import org.jetbrains.kotlin.psi.KtPrefixExpression
import org.jetbrains.kotlin.psi.KtProperty
import org.jetbrains.kotlin.psi.KtPropertyAccessor
import org.jetbrains.kotlin.psi.KtPsiUtil
import org.jetbrains.kotlin.psi.KtQualifiedExpression
import org.jetbrains.kotlin.psi.KtStringTemplateExpression
import org.jetbrains.kotlin.psi.KtWhenEntry
import org.jetbrains.kotlin.psi.KtWhenExpression
import org.jetbrains.kotlin.psi.psiUtil.anyDescendantOfType
import org.jetbrains.kotlin.psi.psiUtil.collectDescendantsOfType
import org.jetbrains.kotlin.psi.psiUtil.parents
import org.jetbrains.kotlin.psi.psiUtil.siblings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

internal val EQUALITY_TOKEN_ROSTER = setOf(
    KtTokens.EQEQ,
    KtTokens.EXCLEQ,
    KtTokens.EQEQEQ,
    KtTokens.EXCLEQEQEQ,
)

class ControlFlowCodeStyleTest {

    @Test
    fun `caught exception properties should not be compared to strings`() {
        val violationRoster = kotlinSourceByFile.flatMap { (file, source) ->
            val comparisons = source.collectDescendantsOfType<KtBinaryExpression> {
                it.operationToken == KtTokens.EQEQ && it.parents.any { p -> p is KtCatchClause }
            }
            comparisons.mapNotNull { comparison ->
                val left = KtPsiUtil.deparenthesize(comparison.left)
                val right = KtPsiUtil.deparenthesize(comparison.right)
                val value = when {
                    left.isCaughtProperty() -> right
                    right.isCaughtProperty() -> left
                    else -> null
                } ?: return@mapNotNull null
                if (value.isStringValue().not()) return@mapNotNull null

                val line = source.text.lineNumberAt(value.textOffset)
                "${file.projectPath()}:$line"
            }
        }
        assertEquals(emptyList(), violationRoster)
    }

    @Test
    fun `boolean negation should use not`() {
        val violationRoster = kotlinSourceByFile.asSequence()
            .flatMap { (file, source) ->
                val path = file.projectPath()
                source.unaryNegationLineRoster().map { line -> "${path}:$line" }
            }
            .sorted()
            .toList()
        val message = violationRoster.joinToString("\n", "Replace unary ! with .not():\n")
        assertTrue(violationRoster.isEmpty(), message)
    }

    @Test
    fun `fixed enum entry comparisons should use enum predicates`() {
        val violationRoster = projectFileRoster.flatMap { file ->
            EnumEntryIndex.violationRoster(file.kotlinSource).map { "${file.path}: $it" }
        }
        assertEquals(emptyList(), violationRoster)
    }

    @Test
    fun `assigned multiline if else expressions should brace both branch bodies`() {
        assertNoKotlinViolations(KtFile::unbracedIfElseLineRoster)
    }

    @Test
    fun `if statements should keep opening condition on the same line when it fits`() {
        projectFileRoster.assertLinePair(::isSplitIfOpeningCondition)
    }

    @Test
    fun `guard return series should be followed by one blank line before final return`() {
        projectFileRoster.assertLinePair(::isMissingBlankLineAfterGuardReturns)
    }

    @Test
    fun `when branches should not be separated by blank lines`() {
        assertNoKotlinViolations { file ->
            file.collectDescendantsOfType<KtWhenExpression>()
                .flatMap { it.entries.drop(1) }
                .filter { entry ->
                    entry.siblings(forward = false, withItself = false)
                        .takeWhile { it !is KtWhenEntry }
                        .any { it is PsiWhiteSpace && it.text.count { c -> c == '\n' } > 1 }
                }
                .map { file.text.lineNumberAt(it.textOffset) }
        }
    }

    @Test
    fun `single expression when branches should not use braces`() {
        assertNoKotlinViolations { file ->
            file.collectDescendantsOfType<KtWhenEntry> { it.hasUnnecessaryBraces() }
                .map { file.text.lineNumberAt(it.textOffset) }
        }
    }
}

private fun KtExpression?.isCaughtProperty(): Boolean {
    if (this !is KtQualifiedExpression) return false
    if (selectorExpression !is KtNameReferenceExpression) return false

    val receiver = KtPsiUtil.deparenthesize(receiverExpression) as? KtNameReferenceExpression
    val parameter = receiver?.visibleDeclaration() as? KtParameter ?: return false

    return parameter.parents.any { it is KtCatchClause && it.catchParameter == parameter }
}

// PSI alone cannot reliably infer a property's type or resolve imported constants and call results.
// Check the other operand for string syntax. This check does not follow exception aliases.
private fun KtExpression.isStringValue(): Boolean {
    if (this is KtStringTemplateExpression) return true
    if (this !is KtNameReferenceExpression) return false

    val declaration = visibleDeclaration() ?: return false

    val type = declaration.typeReference?.text?.removeSuffix("?")
    if (type != null) return type.removePrefix("kotlin.") == "String"

    return (declaration as? KtProperty)?.initializer is KtStringTemplateExpression
}

private fun KtNameReferenceExpression.visibleDeclaration(): KtCallableDeclaration? {
    val name = getReferencedName()

    // shortcut: follow local vals within their block, use analysis for cross-function data flow.
    return parents.firstNotNullOfOrNull { scope ->
        when (scope) {
            is KtCatchClause -> scope.catchParameter?.takeIf { it.name == name }
            is KtFunction -> scope.valueParameters.firstOrNull { it.name == name }
            is KtForExpression -> scope.loopParameter?.takeIf { it.name == name }
            is KtBlockExpression -> scope.statements.filterIsInstance<KtProperty>().lastOrNull {
                it.name == name && it.textRange.endOffset <= textOffset
            }
            is KtClass -> scope.primaryConstructorParameters.firstOrNull { it.name == name }
            is KtDeclarationContainer -> scope.declarations.filterIsInstance<KtProperty>()
                .firstOrNull { it.name == name }
            else -> null
        }
    }
}

private fun KtFile.unaryNegationLineRoster(): List<Int> = this
    .collectDescendantsOfType<KtPrefixExpression>()
    .filter { expression -> expression.operationToken == KtTokens.EXCL }
    .map { expression -> text.lineNumberAt(expression.textOffset) }

private fun KtFile.unbracedIfElseLineRoster(): List<Int> = this
    .collectDescendantsOfType<KtIfExpression>()
    .filter { expression ->
        if (expression.isAssignedToVariable().not()) return@filter false
        val elseBranch = expression.`else` ?: return@filter false
        val isMultiline = '\n' in expression.text
        val hasUnbracedThen = expression.then !is KtBlockExpression
        val hasUnbracedElse = elseBranch !is KtBlockExpression && elseBranch !is KtIfExpression
        isMultiline && (hasUnbracedThen || hasUnbracedElse)
    }
    .map { expression -> text.lineNumberAt(expression.textOffset) }

private fun KtIfExpression.isAssignedToVariable(): Boolean {
    var valueExpression: KtExpression = this
    while (valueExpression.parent is KtParenthesizedExpression) {
        valueExpression = valueExpression.parent as KtParenthesizedExpression
    }

    return when (val owner = valueExpression.parent) {
        is KtProperty -> owner.initializer == valueExpression
        is KtPropertyAccessor -> owner.bodyExpression == valueExpression
        is KtBinaryExpression -> owner.operationToken == KtTokens.EQ &&
                owner.right == valueExpression
        else -> false
    }
}

private fun isSplitIfOpeningCondition(
    currentLine: String,
    nextLine: String,
): Boolean {
    val currentLineTrimmed = currentLine.trimEnd()
    val nextLineTrimmed = nextLine.trimStart()
    if (currentLineTrimmed.endsWith("if (").not()) return false
    if (nextLineTrimmed.isBlank()) return false

    return joinLine(currentLine, nextLine).length <= HARD_WRAP
}

private fun isMissingBlankLineAfterGuardReturns(
    currentLine: String,
    nextLine: String,
): Boolean {
    val currentLineTrimmed = currentLine.trim()
    val nextLineTrimmed = nextLine.trimStart()
    val isGuardReturnLine = currentLineTrimmed == "}" ||
            currentLineTrimmed.contains(" return ") ||
            currentLineTrimmed.startsWith("if (") &&
            currentLineTrimmed.endsWith("return false") ||
            currentLineTrimmed.startsWith("if (") &&
            currentLineTrimmed.endsWith("return null")
    if (isGuardReturnLine.not()) return false
    if (nextLineTrimmed.startsWith("return ").not()) return false

    return nextLine.isBlank().not()
}

private fun KtWhenEntry.hasUnnecessaryBraces(): Boolean {
    val block = expression as? KtBlockExpression ?: return false
    val statement = block.statements.singleOrNull() ?: return false
    if (statement is KtDeclaration || statement is KtLoopExpression) return false
    if (statement is KtIfExpression && statement.`else` == null) return false

    val hasMutation = block.anyDescendantOfType<KtOperationReferenceExpression> {
        val token = it.getReferencedNameElementType()
        token in KtTokens.ALL_ASSIGNMENTS || token in KtTokens.INCREMENT_AND_DECREMENT
    }
    if (hasMutation) return false

    // shortcut: allow multiline callbacks, use semantic analysis to distinguish state updates.
    val call = (statement as? KtQualifiedExpression)?.selectorExpression ?: statement
    return call !is KtCallExpression || call.lambdaArguments.none { it.textContains('\n') }
}

private object EnumEntryIndex {

    private val entryOwnerByName = projectClassRoster
        .filter { it.hasEnumModifier }
        .flatMap { it.enumConstants }
        .mapNotNull { it.fullyQualifiedName }
        .associateWith { it.substringBeforeLast('.') }

    fun violationRoster(file: KtFile): List<String> = file
        .collectDescendantsOfType<KtBinaryExpression>()
        .filter { it.operationToken in EQUALITY_TOKEN_ROSTER }
        .mapNotNull { comparison ->
            val owner = fixedEntryOwner(comparison.left, file) ?:
                fixedEntryOwner(comparison.right, file) ?: return@mapNotNull null
            val containingEnum = comparison.parents
                .filterIsInstance<KtClass>()
                .firstOrNull { it.isEnum() }
                ?.fqName
                ?.asString()
            if (containingEnum == owner) return@mapNotNull null

            val line = file.text.lineNumberAt(comparison.textOffset)
            "line $line: ${comparison.text}"
        }

    private fun fixedEntryOwner(expression: KtExpression?, file: KtFile): String? {
        val reference = expression?.referencePath() ?: return null
        val candidateRoster = buildList {
            add(reference)
            add("${file.packageFqName}.$reference")
            file.importDirectives.forEach { directive ->
                val path = directive.importedFqName?.asString() ?: return@forEach
                val importedName = directive.aliasName ?: path.substringAfterLast('.')
                when {
                    directive.isAllUnder -> add("$path.$reference")
                    reference == importedName -> add(path)
                    reference.startsWith("$importedName.") -> add(
                        path + reference.removePrefix(importedName),
                    )
                }
            }
        }

        return candidateRoster.firstNotNullOfOrNull { entryOwnerByName[it] }
    }

    private fun KtExpression.referencePath(): String? = when (this) {
        is KtNameReferenceExpression -> getReferencedName()
        is KtParenthesizedExpression -> expression?.referencePath()
        is KtDotQualifiedExpression -> {
            val receiver = receiverExpression.referencePath()
            val selector = selectorExpression?.referencePath()
            if (receiver != null && selector != null) "$receiver.$selector" else null
        }
        else -> null
    }
}
