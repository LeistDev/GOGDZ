package io.github.leistdev.gogdz.data.source

sealed class SourceException(message: String? = null, cause: Throwable? = null) : Exception(message, cause) {
    class NetworkUnavailable(message: String? = null, cause: Throwable? = null) : SourceException(message, cause)
    class HttpError(val code: Int, message: String? = null) : SourceException(message ?: "HTTP $code")
    class Blocked(message: String? = null) : SourceException(message)
    class ParseError(message: String? = null, cause: Throwable? = null) : SourceException(message, cause)
    class NotFound(message: String? = null) : SourceException(message)
}
