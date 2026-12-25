package com.bloo.bluelink.testing

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.TextLayoutResult

/** Reads the words of a laid-out screen the way a person does and lists what does not fit: a word broken in the middle, a text cut off. */
internal object LayoutAudit {
    /** Everything wrong under [root] (the UNMERGED tree). [mayShorten] names the texts that may end in an ellipsis (a name somebody typed). */
    fun problems(root: SemanticsNode, mayShorten: Set<String> = emptySet()): List<String> {
        val out = mutableListOf<String>()
        fun walk(node: SemanticsNode) {
            textLayout(node)?.let { layout ->
                val words = layout.layoutInput.text.text
                brokenWord(layout)?.let { out += "\"$words\" breaks inside a word: $it" }
                // A pixel or two of rounding in a rolling digit's slot is not a cut.
                val cut = layout.didOverflowHeight && layout.size.height - node.size.height > 2 ||
                    (0 until layout.lineCount).any { layout.isLineEllipsized(it) } ||
                    // Text past the last line with no ellipsis: maxLines dropped the rest without a mark.
                    layout.lineCount > 0 && layout.getLineEnd(layout.lineCount - 1) < words.trimEnd().length
                if (cut && words !in mayShorten) out += "\"$words\" is cut off"
            }
            node.children.forEach(::walk)
        }
        walk(root)
        return out.distinct()
    }

    private fun textLayout(node: SemanticsNode): TextLayoutResult? {
        val read = node.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action ?: return null
        val results = mutableListOf<TextLayoutResult>()
        read(results)
        return results.firstOrNull()
    }

    /** The two halves of the first word a line break falls inside, or null. Ideographs may break anywhere. */
    private fun brokenWord(layout: TextLayoutResult): String? {
        val text = layout.layoutInput.text.text
        for (line in 0 until layout.lineCount - 1) {
            val at = layout.getLineEnd(line)
            if (at !in 1 until text.length || !inWord(text[at - 1]) || !inWord(text[at])) continue
            return text.substring(layout.getLineStart(line), at).trim() + " / " + text.substring(at, layout.getLineEnd(line + 1)).trim()
        }
        return null
    }

    private fun inWord(c: Char): Boolean = !Character.isIdeographic(c.code) &&
        (c.isLetterOrDigit() || c.category == CharCategory.NON_SPACING_MARK || c.category == CharCategory.COMBINING_SPACING_MARK)
}
