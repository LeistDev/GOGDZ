package io.github.leistdev.gogdz.data.source.euroki

import io.github.leistdev.gogdz.data.source.SourceText

/**
 * Облегчённый конвертер LaTeX из ответов euroki.org в читаемый текст
 * (без LaTeX-рендерера, как требует MVP).
 */
internal object EurokiText {
    private val symbols = mapOf(
        "cdot" to "·",
        "times" to "×",
        "div" to ":",
        "pm" to "±",
        "mp" to "∓",
        "le" to "≤",
        "leq" to "≤",
        "ge" to "≥",
        "geq" to "≥",
        "ne" to "≠",
        "neq" to "≠",
        "approx" to "≈",
        "equiv" to "≡",
        "infty" to "∞",
        "pi" to "π",
        "alpha" to "α",
        "beta" to "β",
        "gamma" to "γ",
        "delta" to "δ",
        "Delta" to "Δ",
        "angle" to "∠",
        "triangle" to "△",
        "parallel" to "∥",
        "perp" to "⊥",
        "in" to "∈",
        "notin" to "∉",
        "Rightarrow" to "⇒",
        "Leftarrow" to "⇐",
        "Leftrightarrow" to "⇔",
        "rightarrow" to "→",
        "to" to "→",
        "leftarrow" to "←",
        "cup" to "∪",
        "cap" to "∩",
        "subset" to "⊂",
        "emptyset" to "∅",
        "circ" to "°",
        "degree" to "°",
        "sin" to "sin",
        "cos" to "cos",
        "tg" to "tg",
        "ctg" to "ctg",
        "tan" to "tan",
        "log" to "log",
        "lg" to "lg",
        "ln" to "ln",
        "lim" to "lim",
        "max" to "max",
        "min" to "min",
        "sum" to "Σ",
        "int" to "∫",
        "ldots" to "…",
        "dots" to "…",
    )

    private val superscripts = mapOf(
        '0' to '⁰', '1' to '¹', '2' to '²', '3' to '³', '4' to '⁴',
        '5' to '⁵', '6' to '⁶', '7' to '⁷', '8' to '⁸', '9' to '⁹',
        '+' to '⁺', '-' to '⁻', '−' to '⁻', '=' to '⁼', '(' to '⁽', ')' to '⁾',
        'n' to 'ⁿ', 'i' to 'ⁱ',
    )

    private val subscripts = mapOf(
        '0' to '₀', '1' to '₁', '2' to '₂', '3' to '₃', '4' to '₄',
        '5' to '₅', '6' to '₆', '7' to '₇', '8' to '₈', '9' to '₉',
        '+' to '₊', '-' to '₋', '=' to '₌', '(' to '₍', ')' to '₎',
    )

    fun latexToPlain(raw: String): String {
        var source = raw.trim()
        source = source.replace("\\[", "").replace("\\]", "")
            .replace("\\(", "").replace("\\)", "")
        source = source.trim().removePrefix("$").removeSuffix("$")
        val converted = convert(source)
        return SourceText.normalizeLines(converted)
            .replace(Regex("[\\t ]+"), " ")
            .trim()
    }

    private fun convert(src: String): String {
        val out = StringBuilder()
        var i = 0
        while (i < src.length) {
            val c = src[i]
            when {
                c == '\\' -> {
                    if (i + 1 >= src.length) {
                        i++
                        continue
                    }
                    val next = src[i + 1]
                    if (!next.isLetter()) {
                        when (next) {
                            '\\' -> out.append('\n')
                            ',', ';', ':', '!', ' ' -> out.append(' ')
                            else -> out.append(next)
                        }
                        i += 2
                        continue
                    }
                    var start = i + 1
                    while (start < src.length && src[start].isLetter()) start++
                    val cmd = src.substring(i + 1, start)
                    i = start
                    if (i < src.length && src[i] == '*') i++
                    i = appendCommand(out, src, i, cmd)
                }
                c == '^' || c == '_' -> {
                    val (arg, nextIndex) = readArgument(src, i + 1)
                    i = nextIndex
                    out.append(formatScript(c, convert(arg)))
                }
                c == '{' || c == '}' -> i++
                c == '~' -> {
                    out.append(' ')
                    i++
                }
                else -> {
                    out.append(c)
                    i++
                }
            }
        }
        return out.toString()
    }

    private fun appendCommand(out: StringBuilder, src: String, index: Int, cmd: String): Int {
        var i = index
        when (cmd) {
            "text", "mathrm", "mathbf", "mathit", "textbf", "textit", "operatorname",
            "overline", "boxed", "underline", "underbrace",
            -> {
                val (arg, next) = readArgument(src, i)
                out.append(convert(arg))
                return next
            }
            "frac", "dfrac", "tfrac" -> {
                val (numRaw, next1) = readArgument(src, i)
                val (denRaw, next2) = readArgument(src, next1)
                if (out.isNotEmpty() && (out.last().isLetterOrDigit())) out.append(' ')
                out.append(convert(numRaw)).append('/').append(convert(denRaw))
                return next2
            }
            "sqrt" -> {
                var j = i
                while (j < src.length && src[j] == ' ') j++
                if (j < src.length && src[j] == '[') {
                    val close = src.indexOf(']', j)
                    if (close > j) j = close + 1
                }
                val (arg, next) = readArgument(src, j)
                out.append('√').append('(').append(convert(arg)).append(')')
                return next
            }
            "left", "right" -> {
                while (i < src.length && src[i] == ' ') i++
                if (i < src.length && src[i] == '.') i++
                return i
            }
            "quad", "qquad", ",", ";", ":", "!" -> {
                out.append(' ')
                return i
            }
            else -> {
                val mapped = symbols[cmd]
                if (mapped != null) {
                    out.append(mapped)
                } else {
                    out.append(cmd)
                }
                return i
            }
        }
    }

    private fun readArgument(src: String, start: Int): Pair<String, Int> {
        var i = start
        while (i < src.length && src[i].isWhitespace()) i++
        if (i >= src.length) return "" to i
        if (src[i] == '{') {
            var depth = 0
            val begin = i + 1
            while (i < src.length) {
                when (src[i]) {
                    '{' -> depth++
                    '}' -> {
                        depth--
                        if (depth == 0) return src.substring(begin, i) to (i + 1)
                    }
                }
                i++
            }
            return src.substring(begin) to src.length
        }
        if (src[i] == '\\') {
            val begin = i
            i++
            if (i < src.length && src[i].isLetter()) {
                while (i < src.length && src[i].isLetter()) i++
            } else if (i < src.length) {
                i++
            }
            return src.substring(begin, i) to i
        }
        return src.substring(i, i + 1) to (i + 1)
    }

    private fun formatScript(kind: Char, value: String): String {
        if (value.isEmpty()) return ""
        if (kind == '^' && (value == "°" || value.equals("circ", ignoreCase = true))) return "°"
        val table = if (kind == '^') superscripts else subscripts
        if (value.all { it in table }) return value.map { table.getValue(it) }.joinToString("")
        return if (kind == '^') "^$value" else "_$value"
    }
}
