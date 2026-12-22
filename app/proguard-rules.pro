# Kotlin serialization: сохраняем сгенерированные сериализаторы для моделей кэша и настроек.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**

-keepclassmembers class io.github.leistdev.gogdz.** {
    *** Companion;
}
-keepclasseswithmembers class io.github.leistdev.gogdz.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# OkHttp / Jsoup: стандартные предупреждения платформы.
-dontwarn okhttp3.**
-dontwarn org.jsoup.**
