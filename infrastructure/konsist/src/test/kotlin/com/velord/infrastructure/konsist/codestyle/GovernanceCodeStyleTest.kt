package com.velord.infrastructure.konsist.codestyle

import com.lemonappdev.konsist.api.declaration.KoAnnotationDeclaration
import com.lemonappdev.konsist.api.declaration.KoImportDeclaration
import com.lemonappdev.konsist.api.declaration.KoPackageDeclaration
import com.lemonappdev.konsist.api.declaration.KoPropertyDeclaration
import com.lemonappdev.konsist.api.verify.assertFalse
import com.velord.infrastructure.konsist.ActiveProjectSource.gradleScriptRoster
import com.velord.infrastructure.konsist.ActiveProjectSource.repoRoot
import com.velord.infrastructure.konsist.kotlinSourceFileRoster
import com.velord.infrastructure.konsist.projectPath
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtDotQualifiedExpression
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val TEMPLATE_SECTION_COMMENT = "// Template"
private const val TEMPLATE_DEPENDENCY_ALIAS = "libs.bundles."

class GovernanceCodeStyleTest {

    @Test
    fun `governance covers every Kotlin source in the test module`() {
        val sourceRoot = repoRoot.resolve(GOVERNANCE_SOURCE_ROOT)
        val expected = sourceRoot.kotlinSourceFileRoster().map { it.canonicalPath }.toSet()
        val actual = governanceFileRoster.map { file -> File(file.path).canonicalPath }.toSet()
        assertTrue(expected.isNotEmpty())
        assertEquals(expected, actual)
    }

    @Test
    fun `governed kotlin files should not exceed hard wrap`() {
        governanceFileRoster.assertLineStyle(requiredLines = 1) { lines, index ->
            val line = lines[index]
            line.length > HARD_WRAP && isAllowedHardWrapTestName(line).not()
        }
    }

    @Test
    fun `governance const declarations should stay top level after imports`() {
        governanceFileRoster
            .flatMap { file ->
                file.declarations(includeNested = true, includeLocal = false)
                    .dropWhile {
                        it is KoPackageDeclaration ||
                            it is KoImportDeclaration ||
                            it is KoAnnotationDeclaration
                    }
                    .dropWhile {
                        it is KoPropertyDeclaration && it.isTopLevel && it.hasConstModifier
                    }
                    .filterIsInstance<KoPropertyDeclaration>()
            }
            .assertFalse { it.hasConstModifier }
    }

    @Test
    fun `gradle test dependencies should use version catalog aliases`() {
        val violation = gradleScriptRoster
            .firstOrNull { file -> file.readText().contains("kotlin(\"test\")") }

        if (violation != null) {
            val msg = "Name: ${violation.name}. FAILED. " +
                "Use libs.kotlin.test instead of kotlin(\"test\")."
            println(msg)
        }

        assertEquals(violation, null)
    }

    @Test
    fun `template gradle dependencies should use version catalog bundles`() {
        val violation = gradleDependencySectionsByFile.firstNotNullOfOrNull { (file, sections) ->
            val call = sections.asSequence()
                .filter { (header, _) -> header?.text?.trimEnd() == TEMPLATE_SECTION_COMMENT }
                .flatMap { (_, calls) -> calls }
                .firstOrNull { it.usesTemplateBundle().not() }

            call?.let { file to it.containingKtFile.text.lineNumberAt(it.textOffset) }
        }

        if (violation != null) {
            val msg = "Name: ${violation.first.projectPath()}. FAILED. " +
                "Only libs.bundles.* is allowed under // Template at line ${violation.second}."
            println(msg)
        }

        assertEquals(violation, null)
    }

    @Test
    fun `konsist test classes should contain several related tests`() {
        governanceFileRoster.flatMap { it.classes() }.assertFalse { type ->
            val memberRoster = type.functions(includeNested = false, includeLocal = false)
            memberRoster.count { it.hasAnnotationWithName(Test::class.simpleName.orEmpty()) } == 1
        }
    }
}

private fun isAllowedHardWrapTestName(
    line: String
): Boolean = line.trimStart().startsWith("fun `") && line.trimEnd().endsWith("`() {")

private fun KtCallExpression.usesTemplateBundle(): Boolean {
    val argument = valueArgumentList?.arguments?.lastOrNull()?.getArgumentExpression()

    return argument is KtDotQualifiedExpression &&
        argument.text.startsWith(TEMPLATE_DEPENDENCY_ALIAS)
}
