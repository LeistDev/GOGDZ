package io.github.leistdev.gogdz.data.source.euroki

import io.github.leistdev.gogdz.data.source.SourceException
import io.github.leistdev.gogdz.data.source.SourceText
import io.github.leistdev.gogdz.domain.model.Grade
import io.github.leistdev.gogdz.domain.model.Subject
import io.github.leistdev.gogdz.domain.model.Textbook
import org.jsoup.Jsoup
import org.jsoup.nodes.Element

object EurokiCatalogParser {
    private val subjectLinkRegex = Regex("^/gdz/ru/([a-z0-9_\\-]+)/(\\d{1,2})_klass$")

    fun parseGrades(html: String): List<Grade> {
        val doc = Jsoup.parse(html, EurokiUrls.BASE_URL)
        val numbers = sortedSetOf<Int>()
        for (link in doc.select("a[href]")) {
            val path = EurokiUrls.path(link.attr("href")) ?: continue
            val match = subjectLinkRegex.matchEntire(path) ?: continue
            val slug = match.groupValues[1]
            if (slug == "vse") continue
            val number = match.groupValues[2].toIntOrNull() ?: continue
            if (number in 1..11) numbers += number
        }
        if (numbers.isEmpty()) throw SourceException.ParseError("Не удалось найти классы в каталоге")
        return numbers.map { number ->
            Grade(id = "grade-$number", number = number, title = "$number класс")
        }
    }

    fun parseSubjects(html: String, grade: Grade): List<Subject> {
        val doc = Jsoup.parse(html, EurokiUrls.BASE_URL)
        val result = LinkedHashMap<String, Subject>()
        for (link in doc.select("a[href]")) {
            val path = EurokiUrls.path(link.attr("href")) ?: continue
            val match = subjectLinkRegex.matchEntire(path) ?: continue
            val slug = match.groupValues[1]
            val number = match.groupValues[2].toIntOrNull()
            if (slug == "vse" || number != grade.number) continue
            val title = SourceText.cleanInline(link.text())
                .ifEmpty { SourceText.cleanInline(link.attr("title")) }
            if (title.isNotEmpty() && slug !in result) {
                result[slug] = Subject(id = slug, title = title)
            }
        }
        if (result.isEmpty()) throw SourceException.ParseError("Не удалось найти предметы класса")
        return result.values.toList()
    }

    fun parseTextbooks(html: String, grade: Grade, subject: Subject): List<Textbook> {
        val pageUrl = EurokiUrls.subjectUrl(subject.id, grade.number)
        val doc = Jsoup.parse(html, pageUrl)
        val cards = doc.select("a.book-grid-card")
        if (cards.isEmpty() && doc.selectFirst(".books-grid, .books-catalog") == null) {
            throw SourceException.ParseError("Не удалось найти список учебников")
        }
        val prefix = "/gdz/ru/${subject.id}/${grade.number}_klass/"
        val result = LinkedHashMap<String, Textbook>()
        for (card in cards) {
            val href = card.attr("href")
            if (!EurokiUrls.isBookUrl(href)) continue
            val path = EurokiUrls.path(href) ?: continue
            if (!path.startsWith(prefix)) continue
            val id = EurokiUrls.textbookId(path)
            if (id in result) continue

            val title = SourceText.cleanInline(card.selectFirst(".book-grid-card__title")?.text())
                .ifEmpty { "${subject.title} ${grade.title}" }
            val meta = parseMeta(card)
            val sectionType = sectionType(card)
            val cover = EurokiUrls.coverUrl(card.selectFirst("img.book-grid-card__image")?.attr("src"))

            result[id] = Textbook(
                id = id,
                sourceId = EurokiUrls.SOURCE.id,
                gradeNumber = grade.number,
                subjectTitle = subject.title,
                title = title,
                authors = meta.authors,
                year = meta.year,
                editionLabel = meta.year,
                bookType = meta.bookType ?: sectionType,
                part = meta.part,
                publisher = meta.publisher,
                series = meta.series,
                coverUrl = cover,
                url = EurokiUrls.pageUrl(path),
            )
        }
        return result.values.toList()
    }

    private data class BookMeta(
        val authors: List<String> = emptyList(),
        val year: String? = null,
        val bookType: String? = null,
        val part: String? = null,
        val publisher: String? = null,
        val series: String? = null,
    )

    private fun parseMeta(card: Element): BookMeta {
        var authors: List<String> = emptyList()
        var year: String? = null
        var bookType: String? = null
        var part: String? = null
        var publisher: String? = null
        var series: String? = null
        for (line in card.select(".book-grid-card__meta-line")) {
            val labelElement = line.selectFirst("strong")
            val rawLabel = SourceText.cleanInline(labelElement?.text()).trimEnd(':', ' ').lowercase()
            val value = SourceText.cleanInline(
                line.selectFirst("span")?.text() ?: SourceText.stripLabel(line.text(), labelElement?.text().orEmpty()),
            )
            when {
                rawLabel.startsWith("автор") -> {
                    val authorElement = line.selectFirst("[itemprop=author]")
                    val source = SourceText.cleanInline(authorElement?.text() ?: value)
                    authors = source.split(',')
                        .map { SourceText.cleanInline(it) }
                        .filter { it.isNotEmpty() }
                        .distinct()
                }
                rawLabel.startsWith("год") -> year = value.ifEmpty { null }
                rawLabel.startsWith("серия") -> series = value.ifEmpty { null }
                rawLabel.startsWith("част") -> part = value.ifEmpty { null }
                rawLabel.startsWith("издательств") -> publisher = value.ifEmpty { null }
                rawLabel.startsWith("тип") -> bookType = value.ifEmpty { null }
            }
        }
        return BookMeta(
            authors = authors,
            year = year,
            bookType = bookType,
            part = part,
            publisher = publisher,
            series = series,
        )
    }

    private fun sectionType(card: Element): String? {
        val section = card.parents().firstOrNull { it.hasClass("books-section") } ?: return null
        val title = SourceText.cleanInline(section.selectFirst(".books-section__title")?.text()).lowercase()
        return when {
            title.contains("рабоч") -> "Рабочая тетрадь"
            title.contains("контрольн") || title.contains("самостоятельн") -> "Контрольные и самостоятельные"
            title.contains("тест") -> "Тесты"
            title.contains("учебник") -> "Учебник"
            else -> null
        }
    }
}
