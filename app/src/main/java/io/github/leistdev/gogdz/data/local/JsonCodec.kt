package io.github.leistdev.gogdz.data.local

import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json

object JsonCodec {
    val json: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    }
}

inline fun <reified T> Json.encode(value: T): String = encodeToString(value)
inline fun <reified T> Json.decode(text: String): T = decodeFromString(text)

fun <T> Json.encodeWith(serializer: KSerializer<T>, value: T): String = encodeToString(serializer, value)
