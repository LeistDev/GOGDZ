package io.github.leistdev.gogdz.app.navigation

import java.util.Base64

/** Кодирует идентификаторы источника (содержат слэши и двоеточия) в безопасный сегмент маршрута. */
object RouteCodec {
    fun encode(value: String): String =
        Base64.getUrlEncoder().withoutPadding().encodeToString(value.toByteArray(Charsets.UTF_8))

    fun decode(value: String): String =
        try {
            String(Base64.getUrlDecoder().decode(value), Charsets.UTF_8)
        } catch (_: Exception) {
            value
        }
}

object Routes {
    const val HOME = "home"
    const val FAVORITES = "favorites"
    const val SETTINGS = "settings"
    const val DOWNLOADS = "downloads"
    const val ABOUT = "about"

    const val ARG_SOURCE_ID = "sourceId"
    const val ARG_GRADE_ID = "gradeId"
    const val ARG_SUBJECT_ID = "subjectId"
    const val ARG_TEXTBOOK_ID = "textbookId"
    const val ARG_TASK_ID = "taskId"

    const val GRADES = "grades/{$ARG_SOURCE_ID}"
    const val SUBJECTS = "subjects/{$ARG_SOURCE_ID}/{$ARG_GRADE_ID}"
    const val TEXTBOOKS = "textbooks/{$ARG_SOURCE_ID}/{$ARG_GRADE_ID}/{$ARG_SUBJECT_ID}"
    const val TEXTBOOK = "textbook/{$ARG_TEXTBOOK_ID}"
    const val TASK = "task/{$ARG_TEXTBOOK_ID}/{$ARG_TASK_ID}"

    fun grades(sourceId: String): String = "grades/$sourceId"

    fun subjects(sourceId: String, gradeId: String): String = "subjects/$sourceId/$gradeId"

    fun textbooks(sourceId: String, gradeId: String, subjectId: String): String =
        "textbooks/$sourceId/$gradeId/$subjectId"

    fun textbook(textbookId: String): String = "textbook/${RouteCodec.encode(textbookId)}"

    fun task(textbookId: String, taskId: String): String =
        "task/${RouteCodec.encode(textbookId)}/${RouteCodec.encode(taskId)}"
}
