package io.github.leistdev.gogdz.data.source.reshak

import io.github.leistdev.gogdz.data.source.SourceException
import io.github.leistdev.gogdz.data.source.SourceText
import io.github.leistdev.gogdz.domain.model.Grade
import io.github.leistdev.gogdz.domain.model.Subject
import io.github.leistdev.gogdz.domain.model.Textbook
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import org.jsoup.Jsoup

object ReshakCatalogParser {
    private val gradePathRegex = Regex("^/tag/(\\d{1,2})klass\\.html$")

    fun parseGrades(html: String): List<Grade> {
        val doc = Jsoup.parse(html, ReshakUrls.BASE_URL)
        val numbers = sortedSetOf<Int>()
        for (link in doc.select("a[href]")) {
            val path = ReshakUrls.path(link.attr("href")) ?: continue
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
        val doc = Jsoup.parse(html, ReshakUrls.pageUrl("/tag/${grade.number}klass.html"))
        val regex = Regex("^/tag/${grade.number}klass_([a-z0-9_\\-]+)\\.html$")
        val result = LinkedHashMap<String, Subject>()
        for (link in doc.select("a[href]")) {
            val path = ReshakUrls.path(link.attr("href")) ?: continue
            val match = regex.matchEntire(path) ?: continue
            val slug = match.groupValues[1]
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
        val doc = Jsoup.parse(html, ReshakUrls.pageUrl("/tag/${grade.number}klass_${subject.id}.html"))
        val cards = doc.select("article.main_gdz-div")
        if (cards.isEmpty() && doc.selectFirst(".list_gdz") == null) {
            throw SourceException.ParseError("Не удалось найти список учебников")
        }
        val result = LinkedHashMap<String, Textbook>()
        for (card in cards) {
            val link = card.selectFirst("a[href]") ?: continue
            val href = link.attr("href")
            if (!ReshakUrls.isBookUrl(href)) continue
            val path = ReshakUrls.path(href) ?: continue
            val id = ReshakUrls.textbookId(path)
            if (id in result) continue

            val primary = SourceText.cleanInline(card.selectFirst(".subjectName")?.text())
            val suffix = SourceText.cleanInline(card.selectFirst(".dopName")?.text())
            val title = listOf(primary, suffix)
                .filter { it.isNotEmpty() }
                .joinToString(" ")
                .ifEmpty { "${subject.title} ${grade.title}" }

            val filter = parseFilter(card.attr("data-filter"))
            val filterAuthors = filter?.get("authors")
                ?.let { it as? kotlinx.serialization.json.JsonArray }
                ?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
                ?.map { SourceText.cleanInline(it) }
                ?.filter { it.isNotEmpty() }
                .orEmpty()
            val authors = filterAuthors.ifEmpty {
                SourceText.cleanInline(card.selectFirst(".author")?.text())
                    .split(',')
                    .map { SourceText.cleanInline(it) }
                    .filter { it.isNotEmpty() }
                    .distinct()
            }
            val year = SourceText.cleanInline(card.selectFirst(".bookYear")?.text())
                .removePrefix("уч.")
                .trim()
                .ifEmpty { null }
            val filterType = filter?.string("type")
            val series = filter?.string("series")?.trim()?.ifEmpty { null }
            val coverUrl = ReshakUrls.assetUrl(card.selectFirst("img.tagImg")?.attr("src"))

            result[id] = Textbook(
                id = id,
                sourceId = ReshakUrls.SOURCE.id,
                gradeNumber = grade.number,
                subjectTitle = subject.title,
                title = title,
                authors = authors,
                year = year,
                editionLabel = year,
                bookType = mapBookType(filterType),
                part = null,
                publisher = null,
                series = series,
                coverUrl = coverUrl,
                url = ReshakUrls.pageUrl(path),
            )
        }
        return result.values.toList()
    }

    private fun mapBookType(type: String?): String? = when (type) {
        "textbook" -> "Учебник"
        "workbook" -> "Рабочая тетрадь"
        "extra" -> "Дополнительное пособие"
        "test" -> "Тесты"
        "didakt" -> "Дидактические материалы"
        else -> null
    }

    private fun parseFilter(raw: String?): JsonObject? {
        if (raw.isNullOrBlank()) return null
        return try {
            Json.parseToJsonElement(raw) as? JsonObject
        } catch (_: Exception) {
            null
        }
    }

    private fun JsonObject.string(key: String): String? =
        (this[key] as? JsonPrimitive)?.contentOrNull
}
