# Источник euroki.org (ОК ГДЗ)

Адаптер: `app/src/main/java/io/github/leistdev/gogdz/data/source/euroki/`.
Зарегистрирован в `SourceRegistry` под `SourceId("euroki")`, отображаемое имя — «ОК ГДЗ».

## robots.txt (проверено 23.12.2026)

Разрешено и используется:

- `/` — главная с меню классов и предметов;
- `/gdz/ru/{subject}/{N}_klass` — предмет класса и список учебников;
- `/gdz/ru/{subject}/{N}_klass/{book}` — страница учебника с оглавлением;
- `/gdz/ru/{subject}/{N}_klass/{book}/{task}` — страница задания;
- `https://imgs.euroki.org/books/...` — фото-решения;
- `www.euroki.org/system/books/txt_images/...` — картинки внутри текстовых решений;
- `imgs.euroki.org/system/books/covers/...` — обложки.

Не используется (запрещено robots.txt):

- `/admin`, `/search`, `/api/`, `/v1/`, `/book_suggest`, `/get_banner`, `/similar`,
  `/levelup`, `/remove_book`, `/koza_like`, `/page_like`, `/koza_quiz`,
  `/gdz_paragraph_quiz`, `/koza_errors`, `/gdz_errors`, `/gdz_book_errors`;
- `/play`, `/download`, `/laim`, `/popunder.html`.

`EurokiUrls.normalize` пропускает только HTTPS-страницы `/gdz/ru/...` на `www.euroki.org`/
`euroki.org` и канонизирует их; остальные пути и чужие хосты отклоняются до сети.

## Каталог и структура

- Классы: ссылки меню `/gdz/ru/{subject}/{N}_klass` (у источника 2–11 классы).
- Предметы: те же ссылки меню, отфильтрованные по номеру класса; `Subject.id` — `subject`.
- Учебники: `a.book-grid-card` на странице предмета:
  - `.book-grid-card__title` — название;
  - `.book-grid-card__meta-line` — `Авторы`, `Год`, `Серия`, `Часть`, `Издательство`, `Тип`;
  - обложка `img.book-grid-card__image` (только `imgs.euroki.org/system/books/covers/...`);
  - если тип не указан в метаданных, берётся из заголовка секции `.books-section__title`
    («Решебники к учебникам» → «Учебник», «к рабочим тетрадям» → «Рабочая тетрадь»,
    «к контрольным и самостоятельным» → «Контрольные и самостоятельные», «к тестам» → «Тесты»).
- `Textbook.id` = `euroki:<путь книги>`, `TaskSummary.id` = `euroki:<путь задания>`.

Оглавление учебника поддерживает две разметки:

1. **Плоский список:** `ul.book-navigation__list > li.level_N > a` (Spotlight, геометрия и др.).
2. **Тематические разделы:** `div.outul.book-navigation__topic` → `.topic_headline` (раздел),
   вложенные `div.inul.book-navigation__topic` (части) и `a.book-navigation__item`
   (например, русский язык 5 класс Ладыженская); после тем могут идти обычные задания
   `a.gdz_link.book-navigation__item`. Порядок источника сохраняется, дубликаты отбрасываются.

## Страница задания

Условие на сайте обычно отсутствует (показывается только решение); если на странице появится
`.gdz-task-condition` / `.task__condition` / `.gdz-condition`, оно будет разобрано.

Поддерживаются два вида решений:

1. **Текстовые ответы** (`div.gdz-edition-panel` + `.gdz-solution-card__answer.gdz-answer-text`):
   - названия изданий — `.gdz-editions__name` (например, «Издание №1»);
   - формулы приходят в `span.math.tex-reserve` как LaTeX `\[...\]`; `EurokiText` преобразует
     их в читаемый текст (`\frac`, `\sqrt`, `\text`, `\cdot`, степени, символы и т.п.),
     без LaTeX-рендерера;
   - водяные знаки «Еуроки — ДЗ без мороки» удаляются;
   - картинки ответа — только `www.euroki.org/system/books/txt_images/...`;
   - реклама, `aside.gdz-photo-link`, кнопки и скрипты удаляются.
2. **Фото-решения** (`section.gdz-photo-card`):
   - группы `.custom_title` («Новое издание», «Старое издание» и т.п.) → варианты;
   - картинки внутри `.gdz_img img.gdz_image` — только `https://imgs.euroki.org/books/...`;
   - блоки `.no_gdz_img` («вариант решения отсутствует») пропускаются;
   - обложки, реклама и чужие `<img>` игнорируются.
   - Если решений нет ни в одном варианте, страница считается валидной с пустым списком решений
     (UI показывает «Решение не найдено»); страница без разметки решения и условия → `ParseError`.

## Фикстуры и тесты

- `app/src/test/resources/fixtures/euroki/` — главная, предмет, книги с плоским и тематическим
  оглавлением, текстовое задание с изданиями и LaTeX, фото-задание, страница без решения, битая.
- `app/src/test/java/io/github/leistdev/gogdz/data/source/euroki/` — тесты URL-политики,
  конвертера LaTeX, каталога, оглавления/заданий и адаптера.
