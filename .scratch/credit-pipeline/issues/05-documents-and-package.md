# 05: Документы и комплектность

**What to build:** клиент загружает документы, они попадают в MinIO; система сама проверяет полноту пакета, запрашивает недостающее и запускает конвейер, когда пакет полон.

**Blocked by:** 04

**Status:** ready-for-agent

- [ ] `POST /applications/{id}/documents` (multipart: `file`, `docType`) → 201 с метаданными и presigned-ссылкой на 5 минут; доступен только в `DRAFT`/`SUBMITTED`/`DOCUMENT_CHECK`/`NEEDS_DOCUMENTS`/`UNDER_REVIEW`, в `APPROVED` и терминальных — 409
- [ ] Проверка MIME (PDF/JPEG/PNG) и размера 10 МБ до записи в хранилище: 413 и 415 с машинными `type`
- [ ] Ключ объекта `applications/<id>/<uuid>.<ext>`; метаданные и `storage_key` в `application_documents`
- [ ] `DELETE` документа доступен только владельцу и только в `DRAFT`/`NEEDS_DOCUMENTS`
- [ ] Автопроверка пакета (паспорт, подтверждение дохода, занятость): неполный → `NEEDS_DOCUMENTS` + уведомление; полный → система сама выполняет `resubmit` (отдельного endpoint нет)
- [ ] Цикл проходит вручную в браузере: запрос → загрузка → повторная проверка
