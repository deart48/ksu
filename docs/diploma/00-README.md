# Черновики пояснительной записки ВКР «MyVoronesh»

Рабочие исходники текста дипломной работы Нечаевой К. В. Каталог не входит в сборку приложения. Исходный код `android/`, `backend/`, `shared/`, `web-cms/`, `iosApp/` здесь не изменяется.

Оформление итоговых `.docx` и `.pdf` выполняется по скилу `.grok-build-context/gost-documents-SKILL.md`: шрифт 14 пт везде, вместо длинного и среднего тире только дефис «-».

## Состав каталога

| Файл | Назначение |
| --- | --- |
| `01-structure.md` | Детальная структура пояснительной записки |
| `02-title-and-front-matter.md` | Титульный лист, реферат, сокращения, термины |
| `03-introduction.md` | Введение |
| `04-chapter-1-analysis.md` | Глава 1. Анализ предметной области |
| `05-chapter-2-design.md` | Глава 2. Проектирование системы |
| `06-chapter-3-implementation.md` | Глава 3. Реализация системы |
| `07-chapter-4-testing.md` | Глава 4. Тестирование и оценка результатов |
| `08-conclusion.md` | Заключение |
| `09-sources.md` | Список использованных источников |
| `10-appendices-outline.md` | План приложений |
| `11-assumptions-and-questions.md` | Допущения и вопросы к Виктору |
| `12-figures-and-tables.md` | Перечень рисунков и таблиц |
| `13-appendices.md` | Текст приложений для сборки документа |
| `build_diploma_docx.py` | Скрипт сборки чернового `.docx` по ГОСТ |
| `check_diploma_docx.py` | Автопроверка шрифта 14 пт и отсутствия длинного и среднего тире |
| `MyVoronesh-diploma-draft.docx` | Черновой документ |

Пересборка:

```text
python docs/diploma/build_diploma_docx.py
python docs/diploma/check_diploma_docx.py docs/diploma/MyVoronesh-diploma-draft.docx
```

## Состояние на 20.12.2026

Текст опирается на курсовую `NechaevaKV` и на материалы фазы 6 от 20.12.2026: отчёт замеров, модель угроз OWASP, интеграционные тесты PostGIS и протокол запуска Android-клиента. Домен системы в тексте: `https://my-voronesh.site/`. Титульный лист оставлен как образец. Методичка кафедры ещё не получена. PDF не собирался: `soffice` и `pdftoppm` на машине не найдены.
