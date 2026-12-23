# Источник reshak.ru

Адаптер: `app/src/main/java/io/github/leistdev/gogdz/data/source/reshak/`.
Зарегистрирован в `SourceRegistry` под `SourceId("reshak")`, отображаемое имя — «Решак».

## robots.txt (проверено 23.12.2026)

Разрешено и используется:

- `/` — главная со списком классов;
- `/tag/{N}klass.html` — класс;
- `/tag/{N}klass_{subject}.html` — предмет класса и список учебников;
- `/reshebniki/.../index.(html|php)` и корневые книги вида `/spotlight5/index.html` — страницы учебников;
- `/otvet/*.php?otvet1=...`, `/otvet/reshebniki.php?otvet=...&predmet=...`,
  `/otvet/otvet_txt.php?otvet1=...` — страницы заданий;
- `/reshebniki/...` и `/pic/...` — картинки решений и обложки.

Не используется (запрещено robots.txt):

- `/engine/*`, `/user/*`, `/newposts/*`, `/statistics.html`;
- `/otvet/otvet1.php*`, `/otvet/otvet2.php*`, `/otvet/otvet3.php*`,
  `/otvet/otvet1-x.php*`, `/otvet/otvet2-x.php*`, `/otvet/otvet3-x.php*`;
- `/catalog/*`, `/lastnews/*`, `/d/*`, `/download/*`, `/skachat_free.php`;
- прочие точечные запреты из robots.txt (страницы акций, `error.html`, `print.html` и т.п.).

`ReshakUrls` отклоняет HTTP, чужие хосты, запрещённые пути и не-`/otvet/` страницы заданий
до выполнения запроса.

## Сетевые и навигационные правила

- Только HTTPS, доверенные хосты: `reshak.ru`, `www.reshak.ru`; канонические URL — на `https://reshak.ru`.
- Классы парсятся из ссылок `/tag/{N}klass.html` (у источника доступны 3–11 классы).
- Предметы — из `/tag/{N}klass_{slug}.html` на странице класса; `Subject.id` — суффикс `slug`.
- Учебники — карточки `article.main_gdz-div` на `/tag/{N}klass_{slug}.html`:
  `a[href]` на книгу, `.subjectName` + `.dopName` (название), `.author` и `data-filter`
  (`authors`, `type`: `textbook`/`workbook`/`extra`, `series`), `.bookYear` (год), `img.tagImg` (обложка).
- `Textbook.id` = `reshak:<путь книги>`, `TaskSummary.id` = `reshak:<путь и query задания>`.

## Структура заданий

Поддерживаются два варианта разметки книги:

1. **Плоские и тематические списки:** `article.lcol` содержит `div.razdel` со ссылками на задания
   и `div.subtitle` с заголовками (часть, глава, контрольная работа, вариант). Несколько подряд
   идущих `div.subtitle` перед списком склеиваются в один заголовок; `br` завершает текущий раздел.
   Неподписанные списки остаются в разделах без заголовка; порядок источника сохраняется.
2. **Модульные книги (Spotlight, Starlight, Rainbow, Forward и т.п.):**
   `#extremum-slide-menu-index` / `#slidemenu` — `span.sublnk` задаёт модуль, `div.partName` —
   часть/раздел внутри модуля, ссылки лежат в `div.partContent`.

Дубликаты ссылок отбрасываются, ссылки вне `/otvet/` и чужих книг игнорируются.
Если разметка списка отсутствует — `ParseError`.

## Страница задания

- Условие: `.text_zad` (в `#txt_otvet` или рядом с `.mainInfo`); служебные вставки
  «Рассмотрим вариант решения задания из учебника…» / «Приведем выдержку из задания…»,
  `noindex` и примечание `.text-zad-note` удаляются, переносы строк сохраняются.
  У части книг (например, история) условия на странице нет — оно пустое, решение берётся из `.mainInfo`.
- Решения:
  - блоки с заголовками `.solution-title` (например, «Решение #1(Учебник 2026)»);
    изображения — `.pic_otvet1` / `.pic_otvet2` и дополнительные `.pic_otvet1_dop*` / `.pic_otvet2_dop*`;
  - без заголовков — группы `.pic_otvet1`/`.pic_otvet2` с учётом `_dop`-картинок;
  - текстовые решения из `.mainInfo` (английский язык, история и др.): содержимое после заголовков
    «Решение #…» или весь блок; картинки внутри текста (`/reshebniki/.../jsonImages/...`) сохраняются
    в порядке следования, текст — отдельными блоками.
- ИИ-разборы исключаются: `.ai-standalone`, `.ai-analysis`, `.ai-analysis--solution`,
  `.ai-solution-title`, `.ai-card`, `.edition-switcher .ai-solution-link`.
- Реклама и скрипты (`script`, `iframe`, `[id^=yandex_rtb]`, `.nerban`, `.empty_place`) удаляются.
- Картинки — только `https://reshak.ru/reshebniki/...` и `https://reshak.ru/pic/...`
  (проверка в `ReshakUrls.assetUrl`).

## Фикстуры и тесты

- `app/src/test/resources/fixtures/reshak/` — очищенные страницы (главная, класс, предмет,
  книги с плоской и модульной структурой, задания с картинками, текстом, ИИ-разбором и ошибкой).
- `app/src/test/java/io/github/leistdev/gogdz/data/source/reshak/` — тесты URL-политики,
  каталога, структуры/заданий и адаптера (через `FakeHttpClient`, без живой сети).
