# GOGDZ

Неофициальный open-source клиент ГДЗ для **Wear OS**. Часы работают самостоятельно. Телефон не нужен.

## Возможности

- Эталонный источник: **gdz.ru**. Также подключены **reshak.ru**, **euroki.org** и **pomogalka.me**. Без рекламы, трекеров и лишней вёрстки.
- Каталог устроен просто. Сначала выбираете решебник, потом класс с 1 по 11, предмет, учебник, задание и решение. У каждого источника свои классы и предметы: reshak.ru с 3 по 11, euroki.org с 2 по 11, pomogalka.me с 1 по 11.
- Условие и классические решения показываются нативно в Compose. AI-ответы и видеорешения не показываются.
- Есть избранное для учебников и заданий, история просмотров и блок «Продолжить».
- Офлайн-режим сохраняет просмотренное и избранные задания. Избранный или выбранный учебник скачивается целиком. В офлайн-копию входят все задания, условия и основное классическое решение с картинками.
- Оформление повторяет OpenCode Desktop 2.6.6. Используются слои, скругления и монохромные переключатели Desktop, шрифты OpenMono и Inter под лицензией SIL OFL 1.1. В одном APK есть два стиля: `OpenCode 2` по умолчанию и `Legacy`. Доступны тёмная, системная и светлая темы. Для новых установок по умолчанию включена тёмная тема.
- Аккаунтов, аналитики, рекламных SDK и собственного сервера нет.

## Требования

- JDK 17 или новее. Проверено на JDK 21.
- Android SDK с платформой **android-36** и build-tools **36.0.0**.
- Для проверок приложения нужны реальные часы **Samsung Galaxy Watch 7** с Wear OS 3.0 или новее и подключение по `adb`.
- Эмулятор, AVD и Gradle Managed Devices не используются. Ноутбук слабый, это правило проекта.

## Сборка и проверки

```powershell
# Windows (PowerShell)
.\gradlew.bat :app:testDebugUnitTest
.\gradlew.bat :app:lintDebug
.\gradlew.bat :app:assembleDebug
```

```bash
# Linux / macOS
./gradlew :app:testDebugUnitTest
./gradlew :app:lintDebug
./gradlew :app:assembleDebug
```

Debug APK лежит в `app/build/outputs/apk/debug/app-debug.apk`. Идентификатор приложения: `io.github.leistdev.gogdz.debug`.

> Debug-сборка Compose заметно медленнее release. В ней нет R8-оптимизации и AOT-профиля ART. На Galaxy Watch 7 холодный старт занимает около 2 с, а доля пропущенных кадров выше. Для оценки плавности и повседневного использования ставьте подписанную release-сборку `assembleRelease`.

### Проверка на реальных часах

```powershell
adb devices                       # должен появиться device
adb install -r app\build\outputs\apk\debug\app-debug.apk
adb shell am start -n io.github.leistdev.gogdz.debug/io.github.leistdev.gogdz.MainActivity
adb logcat
```

Сценарий проверки: первый запуск, выбор решебника, класса, предмета, учебника и задания. Затем избранное, офлайн, тёмная и светлая темы, круглый экран, поворотный безель и уведомление загрузки. Если `adb devices` не показывает часы в состоянии `device`, проверка на устройстве не выполнена. Эмулятор её не заменяет.

## Release

Релиз собирается в GitHub Actions по тегу `vX.Y.Z` в формате SemVer. Пример тега: `v0.1.0`.

- `VERSION_NAME` берётся из тега без `v`, а `VERSION_CODE` из номера запуска workflow.
- Подпись задаётся секретами репозитория: `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`.
- В GitHub Release прикрепляются файлы `gogdz-<версия>.apk` и `SHA256SUMS.txt`.
- Если секреты не заданы, workflow завершается ошибкой и не публикует неподписанный APK.

Локальная подпись задаётся файлом `keystore.properties` в корне. Этот файл есть в `.gitignore`.

```properties
storeFile=release.jks
storePassword=...
keyAlias=...
keyPassword=...
```

## Архитектура

Один модуль `:app`. Приложение написано на Kotlin с Jetpack Compose for Wear OS. Используются foundation и wear-compose-navigation без `MaterialTheme` и M3-дефолтов. DI ручной, через `AppContainer`.

```
io.github.leistdev.gogdz
├── GogdzApp.kt / MainActivity.kt
├── app/                 AppContainer, навигация (SwipeDismissableNavHost, string-маршруты с кодированием id)
├── domain/              модели и контракты репозиториев (чистый Kotlin)
├── data/
│   ├── source/          SourceAdapter, SourceRegistry, HtmlFetcher, gdzru/reshak/euroki/pomogalka-парсеры
│   ├── repository/      каталог, задания, избранное, история, офлайн, кэш
│   ├── local/           Room (кэш, офлайн-индекс, избранное, история), DataStore, файловый офлайн-стор
│   ├── offline/         сохранение заданий и логика полной загрузки учебника
│   ├── download/        WorkManager, foreground-уведомление, отмена загрузки
│   └── cache/           (онлайн-кэш в Room + дисковый кэш Coil)
└── ui/                  тема OpenCode, компоненты, экраны, ViewModel
```

- Парсеры и сетевой слой не зависят от Android UI. Их проверяют JVM-тесты на очищенных HTML-фикстурах и MockWebServer.
- Документация источников и `robots.txt` лежит в файлах [`docs/sources/gdzru.md`](docs/sources/gdzru.md), [`docs/sources/reshak.md`](docs/sources/reshak.md), [`docs/sources/euroki.md`](docs/sources/euroki.md), [`docs/sources/pomogalka.md`](docs/sources/pomogalka.md).
- У pomogalka.me есть ограничение. `robots.txt` запрещает `/img-res/`, поэтому картинки решений оттуда не загружаются. Текстовые решения и картинки из `/img/` работают.
- Правила разработки и дизайн-система лежат в [`AGENTS.md`](AGENTS.md).

## Технологии

AGP 9.5.3 со встроенным Kotlin и KGP 2.5.0, Gradle 9.6.0, Compose BOM 2026.06.01, Wear Compose 1.6.0, Navigation Compose 2.9.7, Room 2.8.5 с KSP, WorkManager 2.12.0, DataStore 1.3.0, OkHttp 5.4.0, Jsoup 1.24.1, Coil 3.5.0, kotlinx.serialization 1.13.0. Версии подобраны совместимыми с `compileSdk 36`.

## Лицензия и шрифты

- Проект распространяется по лицензии **MIT**. Текст лицензии лежит в [`LICENSE`](LICENSE).
- Шрифты **OpenMono** и **Inter** распространяются по SIL Open Font License 1.1. Тексты лицензий: [`licenses/OpenMono-OFL.txt`](licenses/OpenMono-OFL.txt), [`licenses/Inter-OFL.txt`](licenses/Inter-OFL.txt).

GOGDZ не аффилирован с gdz.ru и правообладателями. Материалы принадлежат их правообладателям. Приложение не хранит контент на сервере и показывает ссылку на оригинал.
