# 25: Оптимистичная блокировка переходов

**What to build:** гонка таймера истечения и подписи/отказа разрешается версией: ровно один
переход применяется, история и аудит согласованы.

**Blocked by:** 07

**Status:** resolved

- [x] `V3003`: `version BIGINT NOT NULL DEFAULT 0` в `applications.credit_applications`
- [x] `@Version` в `CreditApplicationEntity`; версия не протекает в доменный record
- [x] `OptimisticLockingFailureException`: REST → `409` или перечитать и вернуть текущую
      карточку; таймер → no-op
- [x] Тест: две транзакции из `APPROVED` (`sign` и `expireOffer`) — один переход, одна
      строка истории
- [x] Тест: двойной `submit` не создаёт второй переход
- [x] Проверить, что проигравшая транзакция откатывает и строку истории

## Примечания

- Номер миграции — `V3003`, а не `V3002`: `V3002__application_decision_mode.sql` уже
  занята. ADR 0018 и `docs/spec/02-data.md` синхронизированы.
- REST отвечает `409 /errors/concurrent-modification`, а не `200` с текущей карточкой:
  намерение клиента после чужого перехода может быть уже недопустимым, и успешный ответ
  выдал бы невыполненное действие за выполненное. Тип ошибки добавлен в §1.1 спеки 03.
- Активность таймера при конфликте перечитывает состояние и повторяется один раз; только
  повторный конфликт уходит в политику ретраев Temporal.

## Комментарии

- 2026-11-15: оптимистичная блокировка переходов реализована.

  **Схема и маппинг.** Миграция `V3003__application_version.sql` добавляет
  `version BIGINT NOT NULL DEFAULT 0`; в `CreditApplicationEntity` — `@Version`.
  Доменный `CreditApplication` и MapStruct-маппер не менялись, версия в API не протекает.

  **Обработка конфликта.** `ApiExceptionHandler` переводит
  `OptimisticLockingFailureException` в `409 /errors/concurrent-modification`.
  `PipelineActivitiesAdapter` на границе активности перечитывает состояние и повторяет
  идемпотентный вызов один раз; таймер истечения при гонке с подписью завершается
  перечитыванием, а не эскалацией.

  **Тесты.** `ConcurrentTransitionApiTest` детерминированно воспроизводит гонку
  `sign`/`expireOffer`: один переход, одна строка истории, одна запись аудита, подпись
  откатывается. Двойной `submit` даёт один переход и одну строку истории. Отдельный тест
  фиксирует отсутствие версии в доменном record; `ApiExceptionHandlerTest` — маппинг в
  `409`. Полный `./scripts/test-backend.sh -B -pl app -am test` — BUILD SUCCESS.
