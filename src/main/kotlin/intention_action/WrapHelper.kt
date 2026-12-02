package intention_action

import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile

object WrapHelper {
    @JvmStatic
    fun callExpressionFinder(psiElement: PsiElement): PsiElement? {
        val call = generateSequence(psiElement) { it.parent }
            .takeWhile { it !is PsiFile }
            .firstOrNull { it.kind() in setOf("CALL_EXPRESSION", "NEW_EXPRESSION") }
            ?: return null

        // The parent constant context would still contain the generated non-const wrapper.
        val inConstantContext = generateSequence(call.parent) { it.parent }
            .takeWhile { it !is PsiFile }
            .any { parent -> generateSequence(parent.firstChild) { it.nextSibling }.any { it.kind() == "const" } }
        return call.takeUnless { inConstantContext }
    }

    @JvmStatic
    fun isSelectionValid(start: Int, end: Int): Boolean = start >= 0 && end > start

    private fun PsiElement.kind(): String? = node?.elementType?.toString()?.substringAfterLast(':')
}
