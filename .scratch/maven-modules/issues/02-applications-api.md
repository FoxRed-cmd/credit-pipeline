# 02: Вынести контракты `applications-api`

**What to build:** появляется листовой Maven-модуль `applications-api` с событиями,
consumer-owned портами и ошибками заявки. Старый `core` временно реализует эти контракты,
`documents` и `notification` зависят от них.

**Blocked by:** 01

**Status:** ready-for-agent

## Контекст

- Спека: `.scratch/maven-modules/spec.md`, шаг 1.
- Переносим из `core.api`: `ApplicationSubmittedEvent`, `DocumentsRequestedEvent`,
  `DocumentSummary`, `ApplicationDocumentsView`, `ApplicationDocumentFlow`.
- Переносим из `core.error`: `ApplicationNotFoundException`,
  `InvalidStatusTransitionException`, `BorrowerProfileRequiredException`.

## План

- [ ] Создать `backend/modules/applications/applications-api`.
- [ ] Перенести контракты и ошибки; обновить импорты в `core`, `documents`, `notification`.
- [ ] `applications-api` не зависит от Spring, JPA и `ru.vivt.creditpipeline.api.model`.
- [ ] `ApplicationStatus` пока не публикуем: он остаётся в `core` до разреза.

## Критерии приёмки

- `applications-api` собирается отдельным JAR и не тянет Spring/JPA.
- Все тесты зелёные.
- В `core.api`/`core.error` не осталось перенесённых типов.
