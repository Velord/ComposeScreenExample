package com.velord.infrastructure.konsist.codestyle

import com.lemonappdev.konsist.api.declaration.KoClassDeclaration
import com.lemonappdev.konsist.api.declaration.KoPropertyDeclaration
import com.lemonappdev.konsist.api.provider.modifier.KoAbstractModifierProvider
import com.lemonappdev.konsist.api.verify.assertFalse
import com.lemonappdev.konsist.api.verify.assertTrue
import com.velord.infrastructure.konsist.ActiveProjectSource.projectFileRoster
import org.jetbrains.kotlin.lexer.KtTokens
import org.jetbrains.kotlin.psi.KtClass
import org.jetbrains.kotlin.psi.KtClassOrObject
import org.jetbrains.kotlin.psi.KtDeclaration
import org.jetbrains.kotlin.psi.KtEnumEntry
import org.jetbrains.kotlin.psi.KtFile
import org.jetbrains.kotlin.psi.KtProperty
import org.jetbrains.kotlin.psi.psiUtil.collectDescendantsOfType
import kotlin.test.Test

private val VIEW_MODEL_PARENT_NAME_ROSTER = setOf("ViewModel", "CoroutineScopeVM")

private val companionRoster by lazy { projectFileRoster.flatMap { it.companionObjects() } }

class DeclarationCodeStyleTest {

    @Test
    fun `function bodies should not start with a blank line`() {
        projectFileRoster.assertThreeLines(::isBlankLineAfterFunctionOpeningBrace)
    }

    @Test
    fun `single parameter class constructors should stay on one line when they fit`() {
        projectFileRoster.assertLineStyle { lines, index ->
            isSplitSingleParameterClassHeader(
                currentLine = lines[index],
                nextLine = lines[index + 1],
                thirdLine = lines.getOrNull(index + 2),
            )
        }
    }

    @Test
    fun `compact class headers should be followed by one blank line`() {
        assertNoKotlinViolations { it.classHeaderViolationLineRoster(singleLine = false) }
    }

    @Test
    fun `compact class headers before single one-line members should not have blank line`() {
        assertNoKotlinViolations { it.classHeaderViolationLineRoster(singleLine = true) }
    }

    @Test
    fun `compact abstract class headers before abstract member should not be followed by a blank line`() {
        projectClassRoster.filter { it.hasAbstractModifier }.assertFalse { type ->
            val first = type.declarations(includeNested = false, includeLocal = false).firstOrNull {
                it !is KoPropertyDeclaration || it.isConstructorDefined.not()
            }
            first is KoAbstractModifierProvider && first.hasAbstractModifier &&
                type.hasBlankLineAfterCompactHeader()
        }
    }

    @Test
    fun `compact sealed headers before one-line members should not be followed by a blank line`() {
        assertNoKotlinViolations { it.sealedHeaderViolationLineRoster(withBody = false) }
    }

    @Test
    fun `compact sealed headers before nested bodies should keep a blank line`() {
        assertNoKotlinViolations { it.sealedHeaderViolationLineRoster(withBody = true) }
    }

    @Test
    fun `compact enum headers should not be followed by a blank line before first entry`() {
        projectClassRoster
            .filter { it.hasEnumModifier && it.hasEnumConstants() }
            .assertFalse { it.hasBlankLineAfterCompactHeader() }
    }

    @Test
    fun `companion objects should not start with a blank line`() {
        companionRoster.assertFalse { it.text.hasBlankLineAfterOpeningBrace() }
    }

    @Test
    fun `companion default value declarations should use DEFAULT name`() {
        companionRoster
            .flatMap { it.properties(includeNested = false) }
            .filter { it.name.substringBefore('_').equals("DEFAULT", ignoreCase = true) }
            .assertTrue { it.name == it.name.uppercase() }
    }

    @Test
    fun `view model classes and files should use VM suffix`() {
        projectClassRoster
            .filter { declaration ->
                declaration.hasParentWithName(
                    names = VIEW_MODEL_PARENT_NAME_ROSTER,
                    indirectParents = true,
                )
            }
            .assertTrue { declaration ->
                declaration.name.endsWith(VIEW_MODEL_SUFFIX) &&
                    declaration.containingFile.name == declaration.name
            }
    }
}

private fun isBlankLineAfterFunctionOpeningBrace(
    currentLine: String,
    nextLine: String,
    thirdLine: String,
): Boolean {
    val currentLineTrimmed = currentLine.trimEnd()
    if (currentLineTrimmed.contains("fun ").not()) return false
    if (currentLineTrimmed.endsWith("{").not()) return false
    if (nextLine.isBlank().not()) return false

    return thirdLine.isNotBlank() && thirdLine.trimStart() != "}"
}

private fun isSplitSingleParameterClassHeader(
    currentLine: String,
    nextLine: String,
    thirdLine: String?,
): Boolean {
    val currentLineTrimmed = currentLine.trimEnd()
    val nextLineTrimmed = nextLine.trim()
    val thirdLineTrimmed = thirdLine?.trim().orEmpty()
    if (currentLineTrimmed.contains("class ").not()) return false
    if (currentLineTrimmed.endsWith("(").not()) return false
    if (nextLineTrimmed.startsWith("val ").not() &&
        nextLineTrimmed.startsWith("var ").not()) {
        return false
    }
    if (nextLineTrimmed.endsWith(",").not()) return false
    if (thirdLineTrimmed != ") {") return false

    return joinLine(
        currentLine = currentLineTrimmed.removeSuffix("("),
        nextLine = "$nextLineTrimmed ) {",
    ).length <= HARD_WRAP
}

private fun KtFile.classHeaderViolationLineRoster(singleLine: Boolean): List<Int> {
    val classRoster = collectDescendantsOfType<KtClass> {
        it !is KtEnumEntry && it.isEnum().not() && it.isInterface().not() &&
            it.isSealed().not() && it.hasModifier(KtTokens.ABSTRACT_KEYWORD).not()
    }

    return classRoster.mapNotNull { owner ->
        val first = owner.declarations.firstOrNull() ?: return@mapNotNull null
        val isRegularProperty = first is KtProperty &&
            first.hasModifier(KtTokens.OVERRIDE_KEYWORD).not()
        val isSingleLine = owner.declarations.size == 1 && isRegularProperty.not() &&
            first.textContains('\n').not()
        if (isSingleLine != singleLine) return@mapNotNull null

        owner.compactHeaderViolationLine(first, blankLine = singleLine.not())
    }
}

private fun KtFile.sealedHeaderViolationLineRoster(withBody: Boolean): List<Int> {
    val sealedClassRoster = collectDescendantsOfType<KtClass> {
        it.isSealed() && it.isInterface().not()
    }

    return sealedClassRoster.mapNotNull { owner ->
        val first = owner.declarations.firstOrNull() as? KtClassOrObject ?: return@mapNotNull null
        if (first is KtClass && first.isInterface()) return@mapNotNull null
        val hasBody = first.body != null
        if (hasBody != withBody) return@mapNotNull null
        if (withBody.not() && first.textContains('\n')) return@mapNotNull null

        owner.compactHeaderViolationLine(first, blankLine = withBody)
    }
}

private fun KtClass.compactHeaderViolationLine(first: KtDeclaration, blankLine: Boolean): Int? {
    val brace = body?.lBrace ?: return null
    val source = containingKtFile.text
    if ('\n' in source.substring(textOffset, brace.textOffset)) return null

    val gap = source.substring(brace.textRange.endOffset, first.textRange.startOffset)
    if (gap.isBlank().not() || '\n' !in gap) return null
    val expectedBreakCount = if (blankLine) 2 else 1
    if (gap.count { it == '\n' } == expectedBreakCount) return null

    return source.lineNumberAt(brace.textOffset)
}

private fun KoClassDeclaration.hasBlankLineAfterCompactHeader(): Boolean {
    val header = text.substringBefore('{').substringAfterLast('\n')
    return name in header && text.hasBlankLineAfterOpeningBrace()
}

private fun String.hasBlankLineAfterOpeningBrace(): Boolean {
    val gap = substringAfter('{', "").takeWhile { it.isWhitespace() }
    return gap.count { it == '\n' } > 1
}
