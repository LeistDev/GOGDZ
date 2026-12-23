# GOGDZ

Неофициальный open-source клиент ГДЗ для **Wear OS** (часы работают самостоятельно, телефон не нужен).

- Готовые решебники без рекламы, трекеров и лишней вёрстки. Подключённые источники:
  **gdz.ru** (эталон), **reshak.ru**, **euroki.org** (ОК ГДЗ) и **pomogalka.me**.
- Каталог: решебник → класс (1–11) → предмет → учебник → задания → решение.
  У каждого источника свои классы и предметы (например, reshak.ru — 3–11 классы, euroki.org — 2–11, pomogalka.me — 1–11).
- Условие и классические решения нативно в Compose; AI-ответы и видеорешения источника не показываются.
- Избранное (учебники и задания), история и «Продолжить».
- Офлайн: автокэш просмотренного, избранные задания и полное скачивание избранного/выбранного учебника (все задания, условия и основное классическое решение с картинками).
- Оформление в стиле реального OpenCode Desktop 2.6.6: слои, скругления и монохромные переключатели Desktop, шрифты OpenMono и Inter (SIL OFL 1.1). Доступны два стиля в одном APK — `OpenCode 2` (по умолчанию) и `Legacy` (прежний вид с острыми углами); тема — тёмная (по умолчанию для новых установок), системная или светлая.
- Без аккаунтов, аналитики, рекламных SDK и собственного сервера.

## Требования

- JDK 17+ (проверено на JDK 21).
- Android SDK с платформой **android-36** и build-tools **36.0.0**.
- Для проверок приложения — реальные часы **Samsung Galaxy Watch 7** (Wear OS 3.0+), подключённые по `adb`.
- **Эмулятор, AVD и Gradle Managed Devices не используются** (слабый ноутбук, правило проекта).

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

Debug APK: `app/build/outputs/apk/debug/app-debug.apk` (applicationId `io.github.leistdev.gogdz.debug`).

> Debug-сборка Compose заметно медленнее release (нет R8-оптимизации и AOT-профиля ART): на Galaxy Watch 7 холодный старт ~2 с и выше доля пропущенных кадров. Для оценки плавности и повседневного использования на часах ставьте подписанную release-сборку (`assembleRelease`).

### Проверка на реальных часах

```powershell
adb devices                       # должен появиться device
adb install -r app\build\outputs\apk\debug\app-debug.apk
adb shell am start -n io.github.leistdev.gogdz.debug/io.github.leistdev.gogdz.MainActivity
adb logcat
```

Сценарий: первый запуск → выбор решебника → класс → предмет → учебник → задание; избранное/офлайн; тёмная и светлая темы; круглый экран; поворотный безель; уведомление загрузки. Если `adb devices` не показывает часы в состоянии `device`, device-проверка не выполнена — эмулятор её не заменяет.

## Release

Релиз собирается GitHub Actions по тегу `vX.Y.Z` (SemVer, например `v0.1.0`):

- `VERSION_NAME` = тег без `v`, `VERSION_CODE` = номер запуска workflow;
- подпись из секретов репозитория: `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`;
- в GitHub Release прикрепляются `gogdz-<версия>.apk` и `SHA256SUMS.txt`;
- если секреты не заданы, workflow завершается ошибкой и не публикует неподписанный APK.

Локальная подпись: файл `keystore.properties` в корне (в `.gitignore`):

```properties
storeFile=release.jks
storePassword=...
keyAlias=...
keyPassword=...
```

## Архитектура

Один модуль `:app`, Kotlin + Jetpack Compose for Wear OS (foundation + wear-compose-navigation, без `MaterialTheme`/M3-дефолтов), ручной DI (`AppContainer`).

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

- Парсеры и сетевой слой не зависят от Android UI и тестируются JVM-тестами на очищенных HTML-фикстурах и MockWebServer.
- Детали источников и `robots.txt`: [`docs/sources/gdzru.md`](docs/sources/gdzru.md), [`docs/sources/reshak.md`](docs/sources/reshak.md), [`docs/sources/euroki.md`](docs/sources/euroki.md), [`docs/sources/pomogalka.md`](docs/sources/pomogalka.md).
- Ограничение pomogalka.me: robots.txt запрещает `/img-res/`, поэтому картинки решений с этого пути не загружаются (текстовые решения и картинки из `/img/` работают).
- Правила разработки и дизайн-система: [`AGENTS.md`](AGENTS.md).

## Технологии

AGP 9.5.3 (встроенный Kotlin, KGP 2.5.0), Gradle 9.6.0, Compose BOM 2026.06.01, Wear Compose 1.6.0, Navigation Compose 2.9.7, Room 2.8.5 (KSP), WorkManager 2.12.0, DataStore 1.3.0, OkHttp 5.4.0, Jsoup 1.24.1, Coil 3.5.0, kotlinx.serialization 1.13.0. Версии подобраны совместимыми с `compileSdk 36`.

## Лицензия и шрифты

- Проект распространяется по лицензии **MIT** — см. [`LICENSE`](LICENSE).
- Шрифты **OpenMono** и **Inter** — SIL Open Font License 1.1; тексты лицензий: [`licenses/OpenMono-OFL.txt`](licenses/OpenMono-OFL.txt), [`licenses/Inter-OFL.txt`](licenses/Inter-OFL.txt).

GOGDZ не аффилирован с gdz.ru и правообладателями. Материалы принадлежат их правообладателям; приложение не хранит контент на сервере и показывает ссылку на оригинал.
