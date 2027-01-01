package com.velord.infrastructure.konsist.architecture

import com.lemonappdev.konsist.api.declaration.KoFileDeclaration
import com.lemonappdev.konsist.api.verify.assertFalse
import com.velord.infrastructure.konsist.ActiveProjectSource
import com.velord.infrastructure.konsist.ActiveProjectSource.projectFileRoster
import com.velord.infrastructure.konsist.codestyle.COMPOSABLE
import com.velord.infrastructure.konsist.codestyle.HARD_WRAP
import com.velord.infrastructure.konsist.codestyle.MODIFIER
import com.velord.infrastructure.konsist.codestyle.SCREEN_SUFFIX
import com.velord.infrastructure.konsist.codestyle.VIEW_MODEL_SUFFIX
import com.velord.infrastructure.konsist.codestyle.compactWhitespace
import com.velord.infrastructure.konsist.codestyle.isComposable
import com.velord.infrastructure.konsist.codestyle.kotlinSource
import com.velord.infrastructure.konsist.codestyle.screenFileRoster
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtWhenEntry
import org.jetbrains.kotlin.psi.psiUtil.collectDescendantsOfType
import kotlin.test.Test
import kotlin.test.assertEquals

private const val INLINE_UI_ACTION_BRANCH_EXTRA_INDENT = 8
private const val COMPONENT_IMPORT_SEGMENT = ".component."
private const val CONTENT_NAME = "Content"
private const val LIFECYCLE_COLLECTION = "collectAsStateWithLifecycle"
private const val UI_PACKAGE_PREFIX = "com.velord.ui."
private const val UI_FEATURE_IMPORT_PREFIX = "import ${UI_PACKAGE_PREFIX}feature."
private const val ANDROID_TOAST_TYPE = "android.widget.Toast"
private const val TOAST_CONFIG_TYPE = "ToastConfig"
private const val UI_CONTRACT_EXEMPT_ANNOTATION = "@UiContractExempt("
private const val UI_STATE_FLOW_PROPERTY = "val uiStateFlow"
private const val UI_ACTION_SUFFIX = "UiAction"
private const val UI_ACTION_BRANCH_PATTERN =
    """(?:is\s+)?[A-Za-z][A-Za-z0-9]*$UI_ACTION_SUFFIX\.([A-Za-z][A-Za-z0-9]*)\s*->"""
private const val UI_ACTION_COLLECTION_PATTERN = """actionFlow\.collect(?:Latest)?\s*\{"""
private const val UI_STATE_SUFFIX = "UiState"
private val HARDCODED_MESSAGE_REGEX =
    Regex("""(?:\bval\s+\w*[Mm]essage\w*\s*=\s*|message\s*=\s*)"[^"]+"""")
private val VIEW_MODEL_PARAMETER_REGEX =
    Regex("""\b(\w+)\s*(?::\s*|=\s*\w+<)\w+$VIEW_MODEL_SUFFIX\b""")
private val FLOW_COLLECTION_REGEX = Regex("""\b(\w+)\.\w+\.$LIFECYCLE_COLLECTION\(""")
private val MUTABLE_STATE_FLOW_DECLARATION_REGEX =
    Regex("""\bval\s+[A-Za-z][A-Za-z0-9]*\s*(?::[^=]+)?=\s*MutableStateFlow""")
private val UI_ENTRY_REGEX =
    Regex("""(?m)^\s*(?:(?:public|internal)\s+)?fun\s+on[A-Z][A-Za-z0-9]*\s*\(""")
private val UI_ACTION_PARAMETER_REGEX =
    Regex("""\bfun\s+onAction\(action:\s*(\w+$UI_ACTION_SUFFIX)\)""")
private val UI_ACTION_BRANCH_REGEX = Regex(UI_ACTION_BRANCH_PATTERN)
private val UI_ACTION_DELEGATE_REGEX = Regex(
    UI_ACTION_BRANCH_PATTERN +
        """\s*([A-Za-z][A-Za-z0-9]*)\s*\("""
)
private val UI_ACTION_HANDLER_REGEX = Regex(
    """private\s+(?:suspend\s+)?fun\s+handleUiAction\s*""" +
        """\(\s*action\s*:\s*\w+$UI_ACTION_SUFFIX\s*\)\s*\{"""
)
private val UI_ACTION_COLLECTION_DELEGATE_REGEX = Regex(
    """$UI_ACTION_COLLECTION_PATTERN\s*action\s*->""" +
        """\s*handleUiAction\(action\)\s*}"""
)
private val UI_ACTION_INLINE_DISPATCH_REGEX = Regex(
    """$UI_ACTION_COLLECTION_PATTERN\s*(?:\w+\s*->\s*)?""" +
        """when\s*\(\s*\w+\s*\)\s*\{"""
)
private val UI_ACTION_COLLECTION_REGEX = Regex(UI_ACTION_COLLECTION_PATTERN)

class UiArchitectureTest {

    private val viewModelFileRoster = projectFileRoster.filter { file ->
        file.name.endsWith(VIEW_MODEL_SUFFIX)
    }

    @Test
    fun `screen lifecycle state collection should be direct from view model`() {
        screenFileRoster.forEach { file ->
            val viewModelNameRoster = VIEW_MODEL_PARAMETER_REGEX.findAll(file.text)
                .map { it.groupValues[1] }
                .toSet()
            val violation = file.text.lines().withIndex().firstOrNull { (_, line) ->
                val direct = FLOW_COLLECTION_REGEX.find(line)
                val receiver = direct?.groupValues?.get(1).orEmpty()
                isLifecycleCollection(line) && receiver !in viewModelNameRoster
            }

            if (violation != null) {
                val msg = "Name: ${file.name}. FAILED. " +
                    "Lifecycle state collection at line ${violation.index + 1} " +
                    "must be direct from viewModel."
                println(msg)
            }

            assertEquals(violation, null)
        }
    }

    @Test
    fun `ui should not use Android Toast directly`() {
        projectFileRoster.assertFalse { file ->
            file.packagee?.name?.startsWith(UI_PACKAGE_PREFIX) == true &&
                file.text.lines().any(::containsAndroidToastUsage)
        }
    }

    @Test
    fun `toast messages should come from resources`() {
        projectFileRoster.assertFalse { file ->
            file.packagee?.name?.startsWith(UI_PACKAGE_PREFIX) == true &&
                file.text.contains(TOAST_CONFIG_TYPE) &&
                HARDCODED_MESSAGE_REGEX.containsMatchIn(file.text)
        }
    }

    @Test
    fun `view models with ui entry methods should use UiAction`() {
        viewModelFileRoster.assertFalse { file ->
            val hasInvalidContract = hasUiContractExemption(file.text) ||
                hasMatchingUiActionContract(file.name, file.text).not()
            hasUiEntry(file.text) && hasInvalidContract
        }
    }

    @Test
    fun `view models with mutable presentation state should use UiState`() {
        viewModelFileRoster.assertFalse { file ->
            hasMutablePresentationState(file.text) &&
                hasUiContractExemption(file.text).not() &&
                hasMatchingUiStateContract(file.name, file.text).not()
        }
    }

    @Test
    fun `ui action dispatch should extract only when inline branches exceed hard wrap`() {
        viewModelFileRoster.assertFalse { file ->
            hasUiActionCollection(file.text) &&
                hasInvalidUiActionDispatch(file)
        }
    }

    @Test
    fun `ui action branches should delegate to matching handlers`() {
        viewModelFileRoster.assertFalse { file ->
            hasInvalidUiActionBranch(file.text)
        }
    }

    @Test
    fun `ui contract exemptions should remain simple`() {
        viewModelFileRoster.assertFalse { file ->
            hasUiContractExemption(file.text) &&
                (hasUiEntry(file.text) || mutableStateFlowCount(file.text) > 1)
        }
    }

    @Test
    fun `extracted screen root composable should use Content name`() {
        screenFileRoster.assertFalse { file ->
            file.text.lineSequence().any { line ->
                isFeaturePrefixedRootContentImport(line)
            }
        }
    }

    @Test
    fun `UI screen Content should not expose Modifier`() {
        projectFileRoster
            .filter { ActiveProjectSource.relativePathOrNull(it.path)?.startsWith("ui/") == true }
            .flatMap { it.functions() }
            .filter { it.name == CONTENT_NAME && it.hasAnnotationWithName(COMPOSABLE) }
            .flatMap { it.parameters }
            .assertFalse { it.type.isFunctionType.not() && it.type.bareSourceType == MODIFIER }
    }

    private fun String.withoutLineComments() = lines().joinToString("\n") { line ->
        line.substringBefore("//")
    }

    private fun hasUiEntry(text: String): Boolean = UI_ENTRY_REGEX.containsMatchIn(text)

    private fun hasUiContractExemption(text: String): Boolean =
        text.contains(UI_CONTRACT_EXEMPT_ANNOTATION)

    private fun hasMatchingUiActionContract(viewModel: String, text: String): Boolean {
        val actionName = UI_ACTION_PARAMETER_REGEX.find(text)?.groupValues?.get(1) ?: return false
        val flow = Regex("""\bval\s+actionFlow\s*=\s*\w*Flow<$actionName>""")
        if (flow.containsMatchIn(text).not()) return false

        val declaration = Regex("""\b(?:interface|class)\s+$actionName\b""")
        if (projectFileRoster.none { file -> declaration.containsMatchIn(file.text) }) return false
        if (actionName == viewModel.removeSuffix(VIEW_MODEL_SUFFIX) + UI_ACTION_SUFFIX) return true

        val screen = actionName.removeSuffix(UI_ACTION_SUFFIX) + SCREEN_SUFFIX
        val functions = screenFileRoster.flatMap { file ->
            file.kotlinSource.declarations.filterIsInstance<KtNamedFunction>()
        }
        val shared = functions.any { function ->
            if (function.name != screen || function.isComposable().not()) return@any false

            function.valueParameters.any { parameter ->
                parameter.name == "onAction" &&
                    parameter.typeReference?.text == "($actionName) -> Unit"
            }
        }

        return shared && functions.any { function ->
            val receiver = function.valueParameters.firstOrNull { parameter ->
                parameter.typeReference?.text == viewModel
            }?.name ?: return@any false

            function.collectDescendantsOfType<KtCallExpression>().any { call ->
                call.calleeExpression?.text == screen && call.valueArguments.any { argument ->
                    argument.getArgumentName()?.asName?.asString() == "onAction" &&
                        argument.getArgumentExpression()?.text == "$receiver::onAction"
                }
            }
        }
    }

    private fun hasMutablePresentationState(text: String): Boolean = mutableStateFlowCount(text) > 0

    private fun mutableStateFlowCount(text: String): Int =
        MUTABLE_STATE_FLOW_DECLARATION_REGEX.findAll(text).count()

    private fun hasMatchingUiStateContract(fileName: String, text: String): Boolean {
        val stateName = fileName.removeSuffix(VIEW_MODEL_SUFFIX) + UI_STATE_SUFFIX
        val hasStateFlow = text.contains(UI_STATE_FLOW_PROPERTY) && text.contains(stateName)
        val hasStateType = projectFileRoster.any { file ->
            Regex("""(?:data\s+)?(?:class|interface)\s+$stateName\b""").containsMatchIn(file.text)
        }

        return hasStateFlow && hasStateType
    }

    private fun hasUiActionCollection(text: String): Boolean = text.contains("actionFlow.collect")

    private fun hasInvalidUiActionDispatch(file: KoFileDeclaration): Boolean {
        val code = file.text.withoutLineComments()
        val inlineIndent = inlineUiActionBranchIndent(code)
        val mustExtract = file.kotlinSource
            .collectDescendantsOfType<KtWhenEntry>()
            .any { entry ->
                val arrow = entry.arrow ?: return@any false
                val label = entry.text.take(arrow.textRange.endOffset - entry.textRange.startOffset)
                if (UI_ACTION_BRANCH_REGEX.containsMatchIn(label).not()) return@any false

                val branch = compactWhitespace(entry.text.withoutLineComments())
                inlineIndent + branch.length > HARD_WRAP
            }
        val hasHandler = UI_ACTION_HANDLER_REGEX.containsMatchIn(code)
        val hasDelegatedCollection = UI_ACTION_COLLECTION_DELEGATE_REGEX.containsMatchIn(code)
        val hasInlineDispatch = UI_ACTION_INLINE_DISPATCH_REGEX.containsMatchIn(code)

        return if (mustExtract) {
            hasHandler.not() || hasDelegatedCollection.not()
        } else {
            hasHandler || hasInlineDispatch.not()
        }
    }

    private fun inlineUiActionBranchIndent(text: String): Int {
        val collectorLine = text.lineSequence().first { line ->
            UI_ACTION_COLLECTION_REGEX.containsMatchIn(line)
        }
        val collectorIndent = collectorLine.indexOfFirst { char -> char.isWhitespace().not() }

        return collectorIndent + INLINE_UI_ACTION_BRANCH_EXTRA_INDENT
    }

    private fun hasInvalidUiActionBranch(text: String): Boolean {
        val code = text.withoutLineComments()
        val branchRoster = UI_ACTION_BRANCH_REGEX.findAll(code).toList()
        val delegateRoster = UI_ACTION_DELEGATE_REGEX.findAll(code).toList()
        if (branchRoster.size != delegateRoster.size) return true

        return delegateRoster.any { match ->
            val actionName = match.groupValues[1]
            val handlerName = match.groupValues[2]
            val handlerActionName = if (hasLegacyOnPrefix(actionName)) {
                actionName.removePrefix("On")
            } else {
                actionName
            }
            val expectedHandlerName = "on$handlerActionName"
            handlerName != expectedHandlerName || hasPrivateHandler(code, handlerName).not()
        }
    }

    private fun hasLegacyOnPrefix(actionName: String): Boolean =
        actionName.startsWith("On") && actionName.getOrNull(2)?.isUpperCase() == true

    private fun hasPrivateHandler(text: String, handlerName: String): Boolean =
        Regex("""private\s+(?:suspend\s+)?fun\s+$handlerName\s*\(""").containsMatchIn(text)

    private fun isLifecycleCollection(line: String): Boolean {
        val lineTrimmed = line.trimStart()
        return lineTrimmed.startsWith("import ").not() &&
            line.contains(LIFECYCLE_COLLECTION)
    }

    private fun containsAndroidToastUsage(line: String): Boolean {
        val code = line.substringBefore("//")
        return code.contains(ANDROID_TOAST_TYPE)
    }

    private fun isFeaturePrefixedRootContentImport(line: String): Boolean {
        val importedName = line
            .takeIf { it.startsWith("import ") }
            ?.substringAfterLast('.')
            ?.substringBefore(" as ")
            ?: return false

        return line.startsWith(UI_FEATURE_IMPORT_PREFIX) &&
            line.contains(COMPONENT_IMPORT_SEGMENT) &&
            importedName.endsWith(CONTENT_NAME) &&
            importedName != CONTENT_NAME
    }
}
