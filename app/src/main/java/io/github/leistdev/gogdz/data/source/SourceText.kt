package io.github.leistdev.gogdz.data.source

import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode

/**
 * Общие helpers для текстовых парсеров источников: чистка пробелов и извлечение
 * текста с сохранением переносов строк.
 */
internal object SourceText {
    private val inlineSpaces = Regex("[\\t \\u00A0]+")

    fun cleanInline(text: String?): String =
        text.orEmpty().replace('\u00A0', ' ').replace(inlineSpaces, " ").trim()

    fun extractWithLineBreaks(element: Element): String {
        val sb = StringBuilder()
        appendNode(element, sb)
        return normalizeLines(sb.toString())
    }

    private fun appendNode(node: Node, sb: StringBuilder) {
        when (node) {
            is TextNode -> sb.append(node.wholeText.replace('\u00A0', ' '))
            is Element -> when (node.normalName()) {
                "br" -> sb.append('\n')
                "script", "style", "noscript", "svg" -> Unit
                "p", "div", "li", "tr", "section", "article", "figcaption",
                "h1", "h2", "h3", "h4", "h5", "h6",
                -> {
                    sb.append('\n')
                    node.childNodes().forEach { appendNode(it, sb) }
                    sb.append('\n')
                }
                "td", "th" -> {
                    node.childNodes().forEach { appendNode(it, sb) }
                    sb.append(' ')
                }
                else -> node.childNodes().forEach { appendNode(it, sb) }
            }
            else -> Unit
        }
    }

    fun normalizeLines(text: String): String =
        text.replace("\r\n", "\n").replace('\r', '\n')
            .split('\n')
            .map { line -> line.replace('\u00A0', ' ').replace(inlineSpaces, " ").trim() }
            .filter { it.isNotEmpty() }
            .joinToString("\n")

    fun stripLabel(fullText: String, labelText: String): String {
        val cleanFull = cleanInline(fullText)
        val cleanLabel = cleanInline(labelText)
        if (cleanLabel.isEmpty() || !cleanFull.startsWith(cleanLabel)) return cleanFull
        return cleanFull.removePrefix(cleanLabel).trimStart(':', ' ', '\u00A0').trim()
    }
}
