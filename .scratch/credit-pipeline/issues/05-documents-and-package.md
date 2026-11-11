# 05: Документы и комплектность

**What to build:** клиент загружает документы, они попадают в MinIO; система сама проверяет полноту пакета, запрашивает недостающее и запускает конвейер, когда пакет полон.

**Blocked by:** 04

**Status:** ready-for-agent

- [x] `POST /applications/{id}/documents` (multipart: `file`, `docType`) → 201 с метаданными и presigned-ссылкой на 5 минут; доступен только в `DRAFT`/`SUBMITTED`/`DOCUMENT_CHECK`/`NEEDS_DOCUMENTS`/`UNDER_REVIEW`, в `APPROVED` и терминальных — 409
- [x] Проверка MIME (PDF/JPEG/PNG) и размера 10 МБ до записи в хранилище: 413 и 415 с машинными `type`
- [x] Ключ объекта `applications/<id>/<uuid>.<ext>`; метаданные и `storage_key` в `application_documents`
- [x] `DELETE` документа доступен только владельцу и только в `DRAFT`/`NEEDS_DOCUMENTS`
- [x] Автопроверка пакета (паспорт, подтверждение дохода, занятость): неполный → `NEEDS_DOCUMENTS` + уведомление; полный → система сама выполняет `resubmit` (отдельного endpoint нет)
- [x] Цикл проходит вручную в браузере: запрос → загрузка → повторная проверка

## Комментарии

2026-11-11: реализовано.

- Модуль `documents`: `POST/GET/DELETE /applications/{id}/documents`; MinIO-адаптер
  (`apps-ключ applications/<id>/<uuid>.<ext>`, presigned GET на 5 минут). Файл проверяется
  до записи: пустой — 400, больше 10 МБ — 413, не PDF/JPEG/PNG по сигнатуре байтов — 415.
  Тип определяется по содержимому, `Content-Type` клиента не используется.
- `application_documents` хранит только метаданные и `storage_key`; JPA-связей с чужими
  таблицами нет — только id, как требует ADR 0009.
- Автопроверка: `ApplicationSubmittedEvent` синхронно запускает `autoCheck`; полный пакет
  (паспорт, подтверждение дохода, занятость) ведёт в `SCORING`, неполный — в
  `NEEDS_DOCUMENTS` с записью истории, уведомлением (`notifications`, тип
  `DOCUMENTS_REQUESTED`) и списком недостающего по-русски. Последний недостающий документ
  публикует то же событие повторно, ядро выполняет `resubmit`, автопроверка снова видит
  полный пакет и запускает скоринг.
- В карточку добавлены `documents` с presigned-ссылками, `allowedOperations`
  `uploadDocuments`/`deleteDocument`; на экране — список, загрузка с drag-and-drop,
  удаление в разрешённых статусах. Уведомление пока только строкой в БД: REST/WebSocket —
  тикет 08.
- Решение о синхронных событиях конвейера зафиксировано в ADR 0016; тесты — на реальных
  PostgreSQL и MinIO (Testcontainers), REST-сценарии плюс unit-тесты комплектности и
  проверки файла. Проверки: `scripts/check.sh` (98 тестов) и ручной прогон в браузере.
