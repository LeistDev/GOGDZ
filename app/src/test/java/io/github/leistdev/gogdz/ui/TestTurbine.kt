package io.github.leistdev.gogdz.ui

import app.cash.turbine.ReceiveTurbine

suspend fun <T> ReceiveTurbine<T>.awaitUntil(predicate: (T) -> Boolean): T {
    repeat(50) {
        val item = awaitItem()
        if (predicate(item)) return item
    }
    throw AssertionError("Состояние не достигло ожидаемого значения")
}
