# 09: Распознавание паспорта — бэкенд

**What to build:** бэкенд распознаёт загруженный скан паспорта и отдаёт ФИО, дату рождения,
серию и номер для предзаполнения профиля.

**Blocked by:** 04

**Status:** resolved

- [x] В образ бэкенда добавлены `tesseract-ocr`, `tesseract-ocr-data-rus`, `tesseract-ocr-data-eng`
      (в Alpine пакеты называются именно так; в тикете были `tesseract-ocr-rus`/`-eng` —
      таких в `eclipse-temurin:25-jre-alpine` нет, проверено `apk search -x 'tesseract*'`)
- [x] `POST /me/documents/{docId}/recognize` доступен только `CLIENT`, только для документа
      типа `PASSPORT` с `image/jpeg` или `image/png`
- [x] Файл читается из хранилища по ключу, наружу не отправляется
- [x] Ответ содержит имя, фамилию, отчество (если есть), дату рождения, серию, номер и
      признак уверенности; пустые/неуверенные поля не выдумываются
- [x] Нормализация: регистр, порядок «фамилия имя», даты `dd.MM.yyyy` → ISO, серия и номер
      только цифрами; MRZ используется, если читается
- [x] Ошибка распознавания — `422 /errors/passport-not-recognized`, а не 500
- [x] Замок профиля проверяется: после замка распознавание недоступно
- [x] Тесты: фикстура паспорта → ожидаемые поля; мусорный файл → 422; чужой документ → 404;
      заблокированный профиль → 409

## Комментарии

Выбор Tesseract — компромисс: офлайн, без передачи паспорта третьим лицам, но качество на
фото среднее. Поэтому результат всегда подтверждается клиентом (тикет 10).

## Ответ

Сделан эндпоинт `POST /api/v1/me/documents/{docId}/recognize` → `PassportRecognitionDto`
(`lastName?`, `firstName?`, `middleName?`, `birthDate?`, `passportSeries?`, `passportNumber?`,
`confident`). Порт `documents-usecase.port.out.PassportOcr` (текст скана строками)
реализован новым адаптером `documents-adapter-ocr` (`TesseractPassportOcr`, запуск CLI
`tesseract -l rus+eng --psm 6`); бинарь проверяется при вызове, поэтому хост без Tesseract
стартует и отвечает `422`. Разбор — чистый `PassportRecognitionParser` в `documents-domain`
(подписи + TD3 MRZ с контрольной цифрой даты), сценарий — `PassportRecognitionService`
(свой документ, замок профиля, тип и MIME до чтения файла). Ошибка
`PassportNotRecognizedException` замаплена в `ApiExceptionHandler` как
`422 /errors/passport-not-recognized`; в `docs/spec/03-api.md` добавлены тип ошибки и
описание.

Осталось на человека: визуальная сверка на реальном скане в compose-образе (на хосте
Tesseract нет — проверены установка пакетов в образе и заглушка порта); строка эндпоинта в
таблице «Карта методов» спеки 03 — за тикетом 11.
