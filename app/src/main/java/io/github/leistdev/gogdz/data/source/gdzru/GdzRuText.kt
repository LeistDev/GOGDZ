package io.github.leistdev.gogdz.data.source.gdzru

import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode

internal object GdzRuText {
    private val inlineSpaces = Regex("[\\t \\u00A0]+")

    fun cleanInline(text: String?): String =
        text.orEmpty().replace('\u00A0', ' ').replace(inlineSpaces, " ").trim()

    /**
     * Достаёт текст с сохранением переносов строк: <br> и блочные элементы становятся переводами строк,
     * лишние пробелы внутри строки схлопываются, пустые строки по краям убираются.
     */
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
                "p", "div", "li", "tr", "h1", "h2", "h3", "h4", "h5", "h6" -> {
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

    fun normalizeLines(text: String): String {
        val lines = text.replace("\r\n", "\n").replace('\r', '\n')
            .split('\n')
            .map { line -> line.replace('\u00A0', ' ').replace(inlineSpaces, " ").trim() }
        val result = mutableListOf<String>()
        var previousBlank = false
        for (line in lines) {
            if (line.isEmpty()) {
                if (result.isNotEmpty() && !previousBlank) {
                    result += ""
                    previousBlank = true
                }
            } else {
                result += line
                previousBlank = false
            }
        }
        while (result.lastOrNull() == "") result.removeAt(result.lastIndex)
        return result.joinToString("\n")
    }

    fun stripLabel(fullText: String, labelText: String): String {
        val cleanFull = cleanInline(fullText)
        val cleanLabel = cleanInline(labelText)
        if (cleanLabel.isEmpty() || !cleanFull.startsWith(cleanLabel)) return cleanFull
        return cleanFull.removePrefix(cleanLabel).trimStart(':', ' ', '\u00A0').trim()
    }
}
