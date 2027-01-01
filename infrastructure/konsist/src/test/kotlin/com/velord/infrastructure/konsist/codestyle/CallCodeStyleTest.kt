package com.velord.infrastructure.konsist.codestyle

import com.lemonappdev.konsist.api.verify.assertTrue
import com.velord.infrastructure.konsist.ActiveProjectSource.projectFileRoster
import org.jetbrains.kotlin.lexer.KtTokens
import org.jetbrains.kotlin.psi.KtArrayAccessExpression
import org.jetbrains.kotlin.psi.KtBinaryExpression
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtDeclarationWithBody
import org.jetbrains.kotlin.psi.KtExpression
import org.jetbrains.kotlin.psi.KtFile
import org.jetbrains.kotlin.psi.KtFunction
import org.jetbrains.kotlin.psi.KtNameReferenceExpression
import org.jetbrains.kotlin.psi.KtParenthesizedExpression
import org.jetbrains.kotlin.psi.KtPostfixExpression
import org.jetbrains.kotlin.psi.KtProperty
import org.jetbrains.kotlin.psi.KtQualifiedExpression
import org.jetbrains.kotlin.psi.psiUtil.collectDescendantsOfType
import org.jetbrains.kotlin.psi.psiUtil.parents
import kotlin.test.Test

// TOOD: rid of it as it can be changed
private val EXPRESSION_BODY_MAPPING_CALL_REGEX = Regex(
    """\bfun\b.+?\(([^)]*)\)\s*:\s*([A-Z][A-Za-z0-9_]*)\s*=\s*\2\(""",
)

class CallCodeStyleTest {

    @Test
    fun `one or two argument calls should stay on one line when they fit`() {
        projectFileRoster.assertTrue { file ->
            val lineRoster = file.text.lines()
            val callbackLineRoster = file.kotlinSource.composableCallbackLineRoster()
            val violation = (0 until lineRoster.lastIndex).firstOrNull { lineIndex ->
                lineIndex !in callbackLineRoster && isSplitOneOrTwoArgumentCall(
                    composeCallNameRoster = composeNamesByPath.getValue(file.path),
                    currentLine = lineRoster[lineIndex],
                    nextLine = lineRoster.getOrNull(lineIndex + 1),
                    thirdLine = lineRoster.getOrNull(lineIndex + 2),
                    fourthLine = lineRoster.getOrNull(lineIndex + 3),
                )
            }

            if (violation != null) {
                val msg = "Name: ${file.path}. FAILED. " +
                    "One or two argument call at line ${violation + 1} should stay on one line."
                println(msg)
            }

            violation == null
        }
    }

    @Test
    fun `object mapping calls with several arguments should use multiline arguments`() {
        projectFileRoster.assertLineStyle(requiredLines = 1) { lines, index ->
            isInlineExpressionBodyObjectMapping(lines[index])
        }
    }

    @Test
    fun `single collection calls should stay with short receivers when they fit`() {
        assertNoKotlinViolations { it.callViolationLineRoster(single = true) }
    }

    @Test
    fun `call chains should use one-line form or one call per wrapped line`() {
        assertNoKotlinViolations { it.callViolationLineRoster(single = false) }
    }
}

private fun KtFile.composableCallbackLineRoster() = collectDescendantsOfType<KtCallExpression>()
    .filter { call ->
        val callee = call.calleeExpression as? KtNameReferenceExpression ?: return@filter false
        val name = callee.getReferencedName()
        val parameter = call.parents
            .filterIsInstance<KtFunction>()
            .firstNotNullOfOrNull { function ->
                function.valueParameters.firstOrNull { it.name == name }
            }
        parameter?.typeReference?.annotationEntries?.any { annotation ->
            annotation.shortName?.asString() == COMPOSABLE
        } == true
    }
    .map { call -> text.lineNumberAt(call.textOffset) - 1 }
    .toSet()

private fun isSplitOneOrTwoArgumentCall(
    composeCallNameRoster: Set<String>,
    currentLine: String,
    nextLine: String?,
    thirdLine: String?,
    fourthLine: String?,
): Boolean {
    val currentLineTrimmed = currentLine.trimEnd()
    val nextLineTrimmed = nextLine?.trim().orEmpty()
    val thirdLineTrimmed = thirdLine?.trim().orEmpty()
    val fourthLineTrimmed = fourthLine?.trim().orEmpty()
    if (currentLineTrimmed.endsWith("(").not()) return false
    if (isDeclarationOpening(currentLineTrimmed)) return false
    if (isComposeCallOpening(composeCallNameRoster, currentLineTrimmed)) return false
    if (mappingArgumentTextOrNull(currentLineTrimmed) != null) return false
    if (nextLineTrimmed.endsWith(",").not()) return false
    if (thirdLineTrimmed == ")") {
        val joinedLine = currentLineTrimmed.removeSuffix("(") +
            "(${nextLineTrimmed.removeSuffix(",")})"
        return joinedLine.length <= HARD_WRAP
    }
    if (thirdLineTrimmed.endsWith(",").not()) return false
    if (fourthLineTrimmed != ")") return false

    val joinedLine = currentLineTrimmed.removeSuffix("(") +
        "(${nextLineTrimmed.removeSuffix(",")}, ${thirdLineTrimmed.removeSuffix(",")})"
    return joinedLine.length <= HARD_WRAP
}

private fun isDeclarationOpening(line: String): Boolean {
    val lineTrimmed = line.trimStart()
    if (lineTrimmed.startsWith("@")) return true
    if (lineTrimmed.contains(" fun ")) return true
    if (lineTrimmed.startsWith("fun ")) return true
    if (lineTrimmed.contains(" class ")) return true
    if (lineTrimmed.startsWith("class ")) return true
    if (lineTrimmed.startsWith("data class ")) return true
    if (lineTrimmed.startsWith("sealed class ")) return true
    if (lineTrimmed.startsWith("abstract class ")) return true
    if (lineTrimmed.startsWith("interface ")) return true

    return lineTrimmed.startsWith("internal interface ")
}

private fun isComposeCallOpening(
    composeCallNameRoster: Set<String>,
    line: String,
): Boolean {
    val lineTrimmed = line.trimStart()
    if (lineTrimmed.firstOrNull()?.isUpperCase() != true) return false
    if (lineTrimmed.contains("(").not()) return false

    val callName = lineTrimmed
        .substringBefore("(")
        .substringAfter("=")
        .substringAfter("return ")
        .trim()
        .substringAfterLast(".")
    return composeCallNameRoster.contains(callName)
}

private fun mappingArgumentTextOrNull(line: String): String? {
    val match = EXPRESSION_BODY_MAPPING_CALL_REGEX.find(line) ?: return null
    if (topLevelArgumentCount(match.groupValues[1]) != 1) return null

    return line.substring(match.range.last + 1)
}

private fun isInlineExpressionBodyObjectMapping(line: String): Boolean {
    val argumentText = mappingArgumentTextOrNull(line) ?: return false
    if (argumentText.contains(")").not()) return false

    return topLevelArgumentCount(argumentText.substringBeforeLast(")")) > 1
}

private val wrappedCallsByFile by lazy {
    val sourceRoster = projectFileRoster.map { it.kotlinSource }
    sourceRoster.associateWith { file ->
        val chains = file.collectDescendantsOfType<KtQualifiedExpression> {
            it.outerExpression() !is KtQualifiedExpression && it.textContains('\n')
        }
        chains.map { it.callRoster() }.filter { it.isNotEmpty() }
    }
}

private fun KtQualifiedExpression.callRoster() = generateSequence(this) { link ->
    link.receiverExpression.unwrapped() as? KtQualifiedExpression
}
    .filter { it.selectorExpression is KtCallExpression }
    .toList()
    .asReversed()

private fun KtExpression.outerExpression() = parents.firstOrNull {
    it !is KtParenthesizedExpression && it !is KtArrayAccessExpression && it !is KtPostfixExpression
}

private fun KtExpression.unwrapped(): KtExpression? = when (this) {
    is KtParenthesizedExpression -> expression?.unwrapped()
    is KtArrayAccessExpression -> arrayExpression?.unwrapped()
    is KtPostfixExpression -> baseExpression?.unwrapped()
    else -> this
}

private fun KtFile.callViolationLineRoster(single: Boolean): List<Int> {
    val source = text

    return wrappedCallsByFile.getValue(this).mapNotNull { calls ->
        val first = calls.first()
        val receiver = first.receiverExpression
        val isSingle = calls.size == 1 && receiver.textContains('\n').not()
        if (isSingle != single) return@mapNotNull null
        if (calls.last().detachedReceiver(source)) {
            return@mapNotNull source.lineNumberAt(first.textOffset)
        }

        val violation = if (single) {
            first.takeIf { it.shouldJoin(source) }
        } else {
            calls.chainViolation(source)
        }
        violation?.let { source.lineNumberAt(it.operationTokenNode.startOffset) }
    }
}

private fun List<KtQualifiedExpression>.chainViolation(source: String): KtQualifiedExpression? {
    val first = first()
    val receiver = first.receiverExpression
    val inlineBase = receiver !is KtCallExpression && receiver.textContains('\n').not()
    val links = if (inlineBase && first.isSplit(source).not()) drop(1) else this
    if (links.any { it.isSplit(source) }) {
        if (links.size == 1) return links.first().takeIf { it.shouldJoin(source) }

        return links.firstOrNull { it.isSplit(source).not() }
    }

    return links.firstOrNull { link ->
        val offset = link.operationTokenNode.startOffset
        source.lineEndAt(offset) - source.lineStartAt(offset) > HARD_WRAP
    }
}

private fun KtQualifiedExpression.detachedReceiver(source: String): Boolean {
    val equals = when (val owner = parent) {
        is KtProperty -> owner.equalsToken
        is KtDeclarationWithBody -> owner.equalsToken
        else -> null
    } ?: return false

    return source.fits(equals.textRange.endOffset, textRange.startOffset, " ")
}

private fun KtQualifiedExpression.isSplit(source: String): Boolean {
    val end = receiverExpression.textRange.endOffset

    return '\n' in source.substring(end, operationTokenNode.startOffset)
}

private fun KtQualifiedExpression.shouldJoin(source: String): Boolean {
    val call = selectorExpression as KtCallExpression
    if (hasContinuation() || call.allowsWrap()) return false
    if (receiverExpression.textContains('\n')) {
        val receiver = receiverExpression
        val base = (receiver as? KtQualifiedExpression)?.selectorExpression ?: receiver
        if ((base as? KtCallExpression)?.valueArgumentList?.textContains('\n') != true) return false
    }

    return source.fits(receiverExpression.textRange.endOffset, call.textOffset, operationSign.value)
}

private fun String.fits(left: Int, right: Int, separator: String): Boolean {
    val gap = substring(left, right)
    if ('\n' !in gap || gap.trim() != separator.trim()) return false

    return left - lineStartAt(left) + separator.length + lineEndAt(right) - right <= HARD_WRAP
}

private fun String.lineStartAt(offset: Int): Int = lastIndexOf('\n', offset - 1) + 1

private fun String.lineEndAt(offset: Int): Int = indexOf('\n', offset).let {
    if (it < 0) length else it
}

private fun KtQualifiedExpression.hasContinuation(): Boolean {
    val next = outerExpression()
    if (next is KtQualifiedExpression) return true

    return next is KtBinaryExpression && next.operationToken == KtTokens.ELVIS &&
        next.left?.textRange?.contains(textRange) == true
}

private fun KtCallExpression.allowsWrap(): Boolean {
    if (valueArguments.size > 2 || valueArgumentList?.textContains('\n') == true) return true
    val lambda = lambdaArguments.singleOrNull()?.getLambdaExpression() ?: return false

    return lambda.valueParameters.isNotEmpty() && lambda.textContains('\n')
}
