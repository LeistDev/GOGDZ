package io.github.leistdev.gogdz.data.source.pomogalka

import io.github.leistdev.gogdz.data.source.SourceException
import io.github.leistdev.gogdz.data.source.SourceText
import io.github.leistdev.gogdz.domain.model.Grade
import io.github.leistdev.gogdz.domain.model.Subject
import io.github.leistdev.gogdz.domain.model.Textbook
import org.jsoup.Jsoup

object PomogalkaCatalogParser {
    private val gradePathRegex = Regex("^/(\\d{1,2})-klass/?$")
    private val subjectPathRegex = Regex("^/(\\d{1,2})-klass/([a-z0-9_\\-]+)/?$")
    private val bookPathRegex = Regex("^/(\\d{1,2})-klass/([a-z0-9_\\-]+)/([a-z0-9_\\-]+)/?$")

    fun parseGrades(html: String): List<Grade> {
        val doc = Jsoup.parse(html, PomogalkaUrls.BASE_URL)
        val numbers = sortedSetOf<Int>()
        for (link in doc.select("a[href]")) {
            val path = PomogalkaUrls.path(link.attr("href")) ?: continue
            val match = gradePathRegex.matchEntire(path) ?: continue
            val number = match.groupValues[1].toIntOrNull() ?: continue
            if (number in 1..11) numbers += number
        }
        if (numbers.isEmpty()) throw SourceException.ParseError("Не удалось найти классы в каталоге")
        return numbers.map { number ->
            Grade(id = "grade-$number", number = number, title = "$number класс")
        }
    }

    fun parseSubjects(html: String, grade: Grade): List<Subject> {
        val doc = Jsoup.parse(html, PomogalkaUrls.BASE_URL)
        val result = LinkedHashMap<String, Subject>()
        for (row in doc.select(".tableLessons li")) {
            if (row.hasClass("table-head")) continue
            val titleEl = row.selectFirst(".td-title") ?: continue
            val title = SourceText.cleanInline(titleEl.text())
            if (title.isEmpty() || title.equals("Предметы", ignoreCase = true)) continue
            for (link in row.select("a[href]")) {
                val path = PomogalkaUrls.path(link.attr("href")) ?: continue
                val match = subjectPathRegex.matchEntire(path) ?: continue
                if (match.groupValues[1].toIntOrNull() != grade.number) continue
                val slug = match.groupValues[2]
                if (slug !in result) {
                    result[slug] = Subject(id = slug, title = title)
                }
            }
        }
        if (result.isEmpty()) throw SourceException.ParseError("Не удалось найти предметы класса")
        return result.values.toList()
    }

    fun parseTextbooks(html: String, grade: Grade, subject: Subject): List<Textbook> {
        val pageUrl = PomogalkaUrls.subjectUrl(grade.number, subject.id)
        val doc = Jsoup.parse(html, pageUrl)
        val cards = doc.select(".books__col")
        if (cards.isEmpty() && doc.selectFirst(".books__cont, .books__list, .books") == null) {
            throw SourceException.ParseError("Не удалось найти список учебников")
        }
        val result = LinkedHashMap<String, Textbook>()
        for (card in cards) {
            val link = card.selectFirst("a.books__item__link[href]")
                ?: card.selectFirst("a.books__desc[href]")
                ?: continue
            val path = PomogalkaUrls.path(link.attr("href")) ?: continue
            val match = bookPathRegex.matchEntire(path) ?: continue
            if (match.groupValues[1].toIntOrNull() != grade.number) continue
            if (match.groupValues[2] != subject.id) continue
            if (!PomogalkaUrls.isBookUrl(link.attr("href"))) continue
            val id = PomogalkaUrls.textbookId(path)
            if (id in result) continue

            val authorText = SourceText.cleanInline(
                card.selectFirst(".books__desc__author")?.text()
                    ?: card.selectFirst("img")?.attr("alt"),
            )
            val authors = authorText.split(',')
                .map { SourceText.cleanInline(it) }
                .filter { it.isNotEmpty() }
                .distinct()
            val (publisher, year) = parsePublisherAndYear(
                SourceText.cleanInline(card.selectFirst(".books__desc__izd")?.text()),
            )
            val cover = PomogalkaUrls.assetUrl(card.selectFirst("img")?.attr("src"))

            result[id] = Textbook(
                id = id,
                sourceId = PomogalkaUrls.SOURCE.id,
                gradeNumber = grade.number,
                subjectTitle = subject.title,
                title = "${subject.title} ${grade.title}",
                authors = authors,
                year = year,
                editionLabel = year,
                bookType = null,
                part = null,
                publisher = publisher,
                series = null,
                coverUrl = cover,
                url = PomogalkaUrls.pageUrl(path),
            )
        }
        return result.values.toList()
    }

    private fun parsePublisherAndYear(raw: String): Pair<String?, String?> {
        if (raw.isEmpty()) return null to null
        val comma = raw.lastIndexOf(',')
        if (comma < 0) return raw.trim('«', '»', '"', ' ').ifEmpty { null } to null
        val publisherPart = raw.substring(0, comma).trim(' ', '«', '»', '"').ifEmpty { null }
        val yearPart = raw.substring(comma + 1).trim()
        val year = yearPart.takeIf { Regex("^\\d{4}(\\s*[-–]\\s*\\d{4})?$").matches(it) }
        return if (year != null) publisherPart to year else raw to null
    }
}
