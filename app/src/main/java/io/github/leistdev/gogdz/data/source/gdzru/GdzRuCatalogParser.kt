package io.github.leistdev.gogdz.data.source.gdzru

import io.github.leistdev.gogdz.data.source.SourceException
import io.github.leistdev.gogdz.domain.model.Grade
import io.github.leistdev.gogdz.domain.model.Subject
import io.github.leistdev.gogdz.domain.model.Textbook
import org.jsoup.Jsoup
import org.jsoup.nodes.Element

object GdzRuCatalogParser {
    private val classPathRegex = Regex("^/class-(\\d{1,2})/?$")
    private val subjectPathRegex = Regex("^/class-(\\d{1,2})/([a-z0-9_\\-]+)/?$")

    fun parseGrades(html: String): List<Grade> {
        val doc = Jsoup.parse(html, GdzRuUrls.BASE_URL)
        val numbers = sortedSetOf<Int>()
        for (link in doc.select("a[href]")) {
            val path = GdzRuUrls.path(link.attr("href")) ?: continue
            val match = classPathRegex.matchEntire(path) ?: continue
            val number = match.groupValues[1].toIntOrNull() ?: continue
            if (number in 1..11) numbers += number
        }
        if (numbers.isEmpty()) throw SourceException.ParseError("Не удалось найти классы в каталоге")
        return numbers.map { number ->
            Grade(id = "grade-$number", number = number, title = "$number класс")
        }
    }

    fun parseSubjects(html: String, grade: Grade): List<Subject> {
        val doc = Jsoup.parse(html, GdzRuUrls.pageUrl("/class-${grade.number}/"))
        val result = LinkedHashMap<String, Subject>()
        for (link in doc.select("a.link-sub[href]")) {
            val path = GdzRuUrls.path(link.attr("href")) ?: continue
            val match = subjectPathRegex.matchEntire(path) ?: continue
            if (match.groupValues[1].toIntOrNull() != grade.number) continue
            val slug = match.groupValues[2]
            val title = GdzRuText.cleanInline(link.text())
            if (title.isNotEmpty() && slug !in result) {
                result[slug] = Subject(id = slug, title = title)
            }
        }
        if (result.isEmpty()) throw SourceException.ParseError("Не удалось найти предметы класса")
        return result.values.toList()
    }

    fun parseTextbooks(html: String, grade: Grade, subject: Subject): List<Textbook> {
        val doc = Jsoup.parse(html, GdzRuUrls.pageUrl("/class-${grade.number}/${subject.id}/"))
        val links = doc.select("a.book__link")
        if (links.isEmpty() && doc.selectFirst(".book__list") == null) {
            throw SourceException.ParseError("Не удалось найти список учебников")
        }
        val result = LinkedHashMap<String, Textbook>()
        for (link in links) {
            val path = GdzRuUrls.path(link.attr("href")) ?: continue
            if (!path.startsWith("/class-${grade.number}/")) continue
            val id = GdzRuUrls.textbookId(path)
            if (id in result) continue
            val title = GdzRuText.cleanInline(link.selectFirst(".book__title")?.text())
                .ifEmpty { GdzRuText.cleanInline(link.attr("title")) }
                .ifEmpty { "${subject.title} ${grade.title}" }
            val cover = link.selectFirst("img.book__cover") ?: link.selectFirst("img")
            val coverUrl = GdzRuUrls.coverUrl(
                cover?.attr("src")?.takeIf { it.isNotBlank() } ?: cover?.attr("data-src"),
            )
            val meta = parseMeta(link)
            result[id] = Textbook(
                id = id,
                sourceId = GdzRuUrls.SOURCE.id,
                gradeNumber = grade.number,
                subjectTitle = subject.title,
                title = title,
                authors = meta.authors,
                year = meta.year,
                editionLabel = meta.year,
                bookType = meta.bookType,
                part = meta.part,
                publisher = meta.publisher,
                series = meta.series,
                coverUrl = coverUrl,
                url = GdzRuUrls.pageUrl(path),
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

    private fun parseMeta(link: Element): BookMeta {
        var authors: List<String> = emptyList()
        var year: String? = null
        var bookType: String? = null
        var part: String? = null
        var publisher: String? = null
        var series: String? = null
        for (p in link.select("p.book__subtitle")) {
            val labelElement = p.selectFirst("b")
            val label = GdzRuText.cleanInline(labelElement?.text()).trimEnd(':', ' ').lowercase()
            val value = GdzRuText.stripLabel(p.text(), labelElement?.text().orEmpty())
            when {
                label.startsWith("автор") -> {
                    val authorText = p.selectFirst("[itemprop=author]")?.text() ?: value
                    authors = authorText.split(',')
                        .map { GdzRuText.cleanInline(it) }
                        .filter { it.isNotEmpty() }
                        .distinct()
                }
                label.startsWith("год") -> year = value.ifEmpty { null }
                label.startsWith("тип") -> {
                    bookType = p.attr("data-book-type").takeIf { it.isNotBlank() } ?: value.ifEmpty { null }
                }
                label.startsWith("част") -> part = value.ifEmpty { null }
                label.startsWith("издательств") -> {
                    publisher = p.attr("data-book-publisher").takeIf { it.isNotBlank() }
                        ?: p.selectFirst("[itemprop=publisher]")?.text()?.let { GdzRuText.cleanInline(it) }?.ifEmpty { null }
                        ?: value.ifEmpty { null }
                }
                label.startsWith("серия") -> {
                    series = p.attr("data-book-series").takeIf { it.isNotBlank() } ?: value.ifEmpty { null }
                }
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
}
