package com.velord.infrastructure.konsist.codestyle

import com.velord.infrastructure.konsist.ActiveProjectSource.projectFileRoster
import kotlin.test.Test

private val COMMENT_PREFIXES = listOf("//", "/*", "*")
private val EXPRESSION_SUFFIXES = listOf("+", "-", "&&", "||", "?:", "(")
private val CONTINUATION_PREFIXES = listOf(".", "?.", "?:", "+", "&&", "||")
private val PROPERTY_REGEX = Regex("""(?:^| )va[lr] """)
private val EXPRESSION_BODY_OPERATOR_MULTILINE_CALL_REGEX = Regex(
    """=\s+.+\s[+\-*/]\s+[A-Za-z_][A-Za-z0-9_]*\("""
)

class ExpressionBodyCodeStyleTest {

    @Test
    fun `expression-bodied when declarations should keep = and when on the same line`() {
        projectFileRoster.assertLinePair { line, next ->
            line.trimEnd().endsWith("=") && next.trimStart().startsWith("when {")
        }
    }

    @Test
    fun `expression-bodied declarations should keep = call on same line when it fits`() {
        projectFileRoster.assertLinePair(::isSplitExpressionBodyOpeningCall)
    }

    @Test
    fun `expression-bodied functions should split parameters before wrapping opening call after =`() {
        projectFileRoster.assertLinePair(::isInlineParameterFunctionWithWrappedOpeningCall)
    }

    @Test
    fun `expression-bodied declarations should not put multiline calls after operators`() {
        projectFileRoster.assertLineStyle(requiredLines = 1) { lines, index ->
            isExpressionBodyOperatorBeforeMultilineCall(lines[index])
        }
    }

    @Test
    fun `block-bodied property getter openings should stay on one line when they fit`() {
        projectFileRoster.assertLinePair(::isSplitBlockBodyPropertyGetterOpening)
    }

    @Test
    fun `single return functions should use expression bodies when they fit`() {
        projectFileRoster.assertLinePair(::isSingleReturnBlockFunction)
    }

    @Test
    fun `declarations should not wrap rhs when two-line form fits within 100 chars`() {
        projectFileRoster.assertLineStyle { lines, index ->
            isShortWrappedDeclaration(
                currentLine = lines[index],
                nextLine = lines[index + 1],
                thirdLine = lines.getOrNull(index + 2),
            )
        }
    }

    @Test
    fun `short elvis expressions should stay on one line when they fit`() {
        projectFileRoster.assertLinePair(::isSplitShortElvisExpression)
    }
}

private fun isShortWrappedDeclaration(
    currentLine: String,
    nextLine: String,
    thirdLine: String?,
): Boolean {
    if (currentLine.trimEnd().endsWith("=").not()) return false

    val nextLineTrimmed = nextLine.trimStart()
    if (nextLineTrimmed.isBlank()) return false
    if (COMMENT_PREFIXES.any(nextLineTrimmed::startsWith)) return false
    if (EXPRESSION_SUFFIXES.any(nextLineTrimmed::endsWith)) return false

    val thirdLineTrimmed = thirdLine?.trimStart().orEmpty()
    if (CONTINUATION_PREFIXES.any(thirdLineTrimmed::startsWith)) return false

    return joinLine(currentLine, nextLine).length <= HARD_WRAP
}

private fun isSplitShortElvisExpression(
    currentLine: String,
    nextLine: String,
): Boolean {
    val currentLineTrimmed = currentLine.trimEnd()
    val currentLineStartTrimmed = currentLine.trimStart()
    val nextLineTrimmed = nextLine.trimStart()
    if (currentLineStartTrimmed.startsWith(".")) return false
    if (currentLineStartTrimmed.startsWith("?.")) return false
    if (currentLineTrimmed.contains("=").not()) return false
    if (nextLineTrimmed.startsWith("?:").not()) return false

    return joinLine(currentLine, nextLine).length <= HARD_WRAP
}

private fun isSingleReturnBlockFunction(
    currentLine: String,
    nextLine: String,
): Boolean {
    val currentLineTrimmed = currentLine.trimEnd()
    val nextLineTrimmed = nextLine.trimStart()
    if (currentLineTrimmed.contains("fun ").not()) return false
    if (currentLineTrimmed.endsWith("{").not()) return false
    if (nextLineTrimmed.startsWith("return ").not()) return false

    return joinLine(
        currentLine = currentLineTrimmed.removeSuffix("{").trimEnd(),
        nextLine = nextLineTrimmed.removePrefix("return ").trimStart(),
    ).length <= HARD_WRAP
}

private fun isSplitExpressionBodyOpeningCall(
    currentLine: String,
    nextLine: String,
): Boolean {
    val currentLineTrimmed = currentLine.trimEnd()
    val nextLineTrimmed = nextLine.trimStart()
    if (currentLineTrimmed.endsWith("=").not()) return false
    if (nextLineTrimmed.startsWith("when ") ||
        nextLineTrimmed.startsWith("when{")
    ) {
        return false
    }
    if (nextLineTrimmed.contains("(").not()) return false
    if (nextLineTrimmed.startsWith(".") ||
        nextLineTrimmed.startsWith("?.") ||
        nextLineTrimmed.startsWith("?:")
    ) {
        return false
    }

    return joinLine(currentLine, nextLine).length <= HARD_WRAP
}

private fun isInlineParameterFunctionWithWrappedOpeningCall(
    currentLine: String,
    nextLine: String,
): Boolean {
    val currentLineTrimmed = currentLine.trimEnd()
    val nextLineTrimmed = nextLine.trimStart()
    if (currentLineTrimmed.contains("fun ").not()) return false
    if (currentLineTrimmed.endsWith("=").not()) return false
    if (nextLineTrimmed.contains("(").not()) return false
    if (nextLineTrimmed.startsWith(".") || nextLineTrimmed.startsWith("?.")) return false
    if (nextLineTrimmed.endsWith("(").not() &&
        nextLineTrimmed.endsWith("{").not() &&
        nextLineTrimmed.endsWith("[").not()
    ) {
        return false
    }

    val parameterStart = currentLineTrimmed.indexOf('(')
    val parameterEnd = currentLineTrimmed.lastIndexOf(')')
    if (parameterStart < 0 || parameterEnd <= parameterStart + 1) return false

    val declarationClose = currentLineTrimmed.substring(parameterEnd).removeSuffix("=").trimEnd()
    val joinedClosingLine = currentLine.takeWhile(Char::isWhitespace) +
        declarationClose + " = " + nextLineTrimmed

    return joinedClosingLine.length <= HARD_WRAP
}

private fun isSplitBlockBodyPropertyGetterOpening(
    currentLine: String,
    nextLine: String,
): Boolean {
    val currentLineStartTrimmed = currentLine.trimStart()
    val currentLineTrimmed = currentLine.trimEnd()
    val nextLineTrimmed = nextLine.trimStart()
    if (nextLineTrimmed.startsWith("get() {").not()) return false
    if (currentLineTrimmed.endsWith("{") || currentLineTrimmed.endsWith("=")) return false
    if (PROPERTY_REGEX.containsMatchIn(currentLineStartTrimmed).not()) return false

    return joinLine(currentLine, nextLine).length <= HARD_WRAP
}

private fun isExpressionBodyOperatorBeforeMultilineCall(line: String): Boolean {
    val lineTrimmed = line.trimEnd()
    if (lineTrimmed.endsWith("(").not()) return false
    if (lineTrimmed.contains("=").not()) return false

    return EXPRESSION_BODY_OPERATOR_MULTILINE_CALL_REGEX.containsMatchIn(lineTrimmed)
}
