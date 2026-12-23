# Источник gdz.ru

Адаптер: `app/src/main/java/io/github/leistdev/gogdz/data/source/gdzru/`.
Эталонный источник MVP, зарегистрирован в `SourceRegistry` под `SourceId("gdzru")`.

## robots.txt (проверено 22.12.2026)

Разрешено:

- `/` — главная и каталог классов;
- `/class-{N}/` — классы и предметы;
- `/class-{N}/{subjectSlug}/` — список учебников предмета;
- `/class-{N}/{subjectSlug}/{bookSlug}/` — страница учебника со списком заданий;
- `/class-{N}/{subjectSlug}/{bookSlug}/{taskSlug}/` — страницы заданий;
- `/attachments/images/tasks/...` и `/attachments/images/covers/...` — картинки решений и обложки.

Запрещено и не используется адаптером:

- `/search/*`
- `*/user`, `*/pay`
- `/test*`, `/about*`
- `/privacy.pdf`, `/copyright_notice.html`, `/offer.pdf`
- `/ai-solution/similar/`, `/ai-solution/my-questions/`

Адаптер не обходит CAPTCHA/DDoS-Guard: при 403/429 или странице проверки выбрасывается
`SourceException.Blocked`, UI показывает «Источник временно недоступен».

## Сетевые правила

- Только HTTPS; `http://` и редиректы не на HTTPS отклоняются.
- Доверенные хосты: `gdz.ru`, `www.gdz.ru`; картинки решений — только путь
  `/attachments/images/tasks/`, обложки — только `/attachments/images/covers/`.
- Один HTTP-слой `HtmlFetcher`: собственный `CookieJar` в памяти, честный
  `User-Agent: GOGDZ/<version> (+https://github.com/LeistDev/GOGDZ)`,
  не более 2 одновременных запросов к хосту и пауза 200 мс между стартами,
  таймауты 15 с, лимит HTML 5 МБ, повторы с экспоненциальной задержкой и джиттером
  для сетевых ошибок, 5xx и 429 (с учётом `Retry-After`), не более 3 попыток.
- Кодировка определяется по заголовку `Content-Type` или `<meta charset>`; поддерживаются
  UTF-8 и windows-1251.

## Разбираемая разметка

### Каталог

- Классы: ссылки `a[href]` с путём `/class-{N}/`, N = 1..11.
- Предметы: `a.link-sub[href]` с путём `/class-{N}/{slug}/` (ровно два сегмента).
- Учебники: `a.book__link`; заголовок `.book__title`, обложка `img.book__cover`,
  метаданные в `p.book__subtitle` (`Авторы`, `Тип книги`, `Год`, `Часть`, `Издательство`,
  `Серия`) и `data-book-*` атрибутах.

### Структура заданий

- Контейнер `.task__list`; вложенные `section.section-task` с заголовками `h1..h6`/`.heading`.
- Задания — `a.task__button[title][href]`; порядок источника сохраняется, дубликаты по пути
  отбрасываются, пагинация `.tasks-pagination` игнорируется.
- Плоский список оборачивается в один раздел без заголовка.
- У части книг задания закрыты подпиской источника и отдаются как `span.task__button` без `href`.
  Такие книги не обходятся: структура получается пустой, UI показывает «Здесь пока нет заданий»
  и не предлагает скачивание.

### Страница задания

- Условие: `.solution-card_condition .task__condition`, переносы строк `<br>` сохраняются.
  У рабочих тетрадей условия может не быть — тогда условие пустое, а страница считается валидной,
  если найдено хотя бы одно классическое решение; страница без условия и без решений → `ParseError`.
- Классические решения: `figure.task-container[data-edition-title]` с `.solution-card`.
- Исключаются: фигуры с `.ai-card`/`#solution-0-ai` и заголовком «ИИ-…», видеорешения
  (`iframe`, `.videos`, `.video-container`, `.taskVideo`, заголовок «Видеорешение…»),
  пустые варианты без блоков.
- Изображения: только `https://gdz.ru/attachments/images/tasks/...` (протокол-относительные
  и относительные URL нормализуются в HTTPS). Рекламные и сторонние `<img>` отбрасываются.
- Текст решения собирается из содержимого `.solution-card` без кнопок, промо и рекламы.

## Фикстуры и тесты

- `app/src/test/resources/fixtures/gdzru/` — очищенные HTML-страницы.
- `app/src/test/java/io/github/leistdev/gogdz/data/source/gdzru/` — тесты парсеров и URL-политики.
- `HtmlFetcherTest` — MockWebServer: User-Agent, куки, редиректы, 403/404/429/5xx,
  `Retry-After`, кодировки, лимит размера, определение страницы проверки.
