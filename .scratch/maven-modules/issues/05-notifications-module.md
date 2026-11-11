# 05: Вынести `notifications` в отдельный модуль

**What to build:** `notifications` становится бизнес-модулем с Clean-кольцами, схемой
`notifications` и отдельным event-адаптером.

**Blocked by:** 04

**Status:** resolved

## Контекст

- Спека: `.scratch/maven-modules/spec.md`, шаг 4.
- Сейчас `notification` — пакет внутри общего Maven-модуля; слушатель использует
  `DocumentsRequestedEvent` из `applications-api`.

## План

- [ ] `notifications-domain`: `Notification`, `NotificationType`.
- [ ] `notifications-usecase`: создание и чтение уведомлений; порт репозитория.
- [ ] `notifications-adapter-persistence`: `notifications`, `notification_deliveries`
  в схеме `notifications`; маппинг generated `NotificationType` ↔ доменный enum.
- [ ] `notifications-adapter-event`: `DocumentsRequestedListener`.
- [ ] `V5000__notifications_schema.sql`; таблицы уведомлений удаляются из `V1`.
  `user_id` и `application_id` — `BIGINT` без cross-schema FK.
- [ ] `notifications-api` не создаём, пока модуль не публикует собственные события.

## Критерии приёмки

- `notifications` — отдельный Maven-модуль.
- Слушатель живёт в `notifications-adapter-event`, не в use case.
- Таблицы уведомлений создаются в схеме `notifications`.
- Тесты зелёные.

## Комментарии

- 2026-11-12: реализовано, влито merge-коммитом `30ac40f`. Сущность хранит доменный
  `NotificationType` через `@Enumerated(STRING)`; persistence не зависит от `contract`
  (решение D5). Временная `V5000` из `app` удалена.
