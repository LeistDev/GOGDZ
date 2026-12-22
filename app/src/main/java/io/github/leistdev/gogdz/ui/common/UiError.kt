package io.github.leistdev.gogdz.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.leistdev.gogdz.R
import io.github.leistdev.gogdz.data.source.SourceException

enum class UiError {
    NETWORK,
    BLOCKED,
    PARSE,
    NOT_FOUND,
    UNKNOWN,
}

fun Throwable.toUiError(): UiError = when (this) {
    is SourceException.NetworkUnavailable -> UiError.NETWORK
    is SourceException.Blocked -> UiError.BLOCKED
    is SourceException.ParseError -> UiError.PARSE
    is SourceException.NotFound -> UiError.NOT_FOUND
    is SourceException.HttpError -> if (code >= 500 || code == 408) UiError.BLOCKED else UiError.UNKNOWN
    else -> UiError.UNKNOWN
}

@Composable
fun UiError.text(): String = stringResource(
    when (this) {
        UiError.NETWORK -> R.string.error_network
        UiError.BLOCKED -> R.string.error_source
        UiError.PARSE -> R.string.error_parse
        UiError.NOT_FOUND -> R.string.error_not_found
        UiError.UNKNOWN -> R.string.error_unknown
    },
)
