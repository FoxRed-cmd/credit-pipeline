# 03: Вынести `documents` в эталонный модуль

**What to build:** `documents` становится полноценным бизнес-модулем с Clean-кольцами,
схемой `documents` и адаптерами web/persistence/storage/event. Это эталон шаблона,
на котором проверяется Maven-каркас до разреза `core`.

**Blocked by:** 02

**Status:** resolved

## Контекст

- Спека: `.scratch/maven-modules/spec.md`, шаг 2.
- Сейчас `documents` — пакет `api`/`error`/`internal` внутри общего Maven-модуля.

## План

- [ ] `documents-api` — ошибки документов и `DocumentLimits`; без сгенерированных DTO.
- [ ] `documents-domain` — `DocumentType`, `Document`, `DocumentPackagePolicy`,
  `DocumentFileValidator`, `ValidatedFile`.
- [ ] `documents-usecase` — `UploadDocument`, `GetDocument`, `DeleteDocument`,
  `DocumentsForCard`, `CheckDocumentPackage`; порты `DocumentStorage` и репозиторий.
  `CheckDocumentPackage` вызывает `ApplicationDocumentFlow`, а не слушатель напрямую.
- [ ] `documents-adapter-web` — `DocumentsController`; маппинг generated `DocumentType`
  ↔ доменный enum.
- [ ] `documents-adapter-persistence` — `ApplicationDocumentEntity` со схемой `documents`.
- [ ] `documents-adapter-storage` — `MinioDocumentStorage`.
- [ ] `documents-adapter-event` — `DocumentPackageListener`.
- [ ] `V4000__documents_schema.sql`: схема `documents` и `application_documents`;
  удалить таблицу из `V1`. `application_id` — `BIGINT` без cross-schema FK.
- [ ] Тесты `DocumentApiTest`, `DocumentFileValidatorTest`,
  `DocumentPackagePolicyTest` зелёные.

## Критерии приёмки

- Ни один модуль не зависит от `documents-domain`/`documents-usecase`.
- `documents-api` и `documents-domain` не импортируют Spring/JPA/сгенерированные DTO.
- `application_documents` создаётся в схеме `documents`.
- `./scripts/check.sh` зелёный.

## Комментарии

- 2026-11-12: реализовано, влито merge-коммитом `b9ca59e`. Семь сабмодулей, схема `documents`,
  `V4000`; `DocumentFileValidator`/`ValidatedFile` размещены в `documents-usecase` (решение D2),
  чтобы домен не зависел от `documents-api`.
