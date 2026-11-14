# 20: Подтверждение личности перед подписанием

**What to build:** клиент перед подписанием заново входит в Keycloak и вводит одноразовый код из SMS; без действующего подтверждения `sign` отклоняется. SMS-шлюз замокан, код виден только в демо-профиле.

**Blocked by:** 03, 06

**Status:** resolved

- [x] Таблица `identity_verifications`: канал, `code_hash` (HMAC-SHA256 с солью и серверным секретом), статус, попытки, `expires_at` (5 минут), `valid_until` (15 минут)
- [x] `POST /applications/{id}/identity-verification/start`: владелец и `APPROVED`, лимиты 1/60 с и 5/15 мин, маска телефона; сверх лимита — `429 /errors/otp-rate-limited`
- [x] `POST /applications/{id}/identity-verification/confirm`: сверка хеша, 5 попыток, подтверждение на 15 минут, неверный код — `400 /errors/otp-invalid` с `attemptsLeft`
- [x] Проверка claim `auth_time` (не старше 5 минут) только на `start`, иначе `409 /errors/reauthentication-required`; `confirm` и `sign` опираются на код и `valid_until`
- [x] `POST /applications/{id}/sign` требует `valid_until > now()`, иначе `409 /errors/identity-verification-required`; в `allowedOperations` появляется `verifyIdentity`
- [x] Порт `SmsGateway` и мок-реализация: код в лог, `debugCode` в ответе `start` только при `app.sms.mock=true`
- [x] Аудит: отправка кода, успешное и неуспешное подтверждение с каналом и IP
- [x] Тесты: без подтверждения `sign` отклоняется, после подтверждения проходит, подпись в пределах 15 минут не требует повторного входа, код одноразовый, лимиты и истечение 5/15 минут работают

## Комментарии

- 2026-11-14: подтверждение личности реализовано отдельным Maven-модулем
  `identity-verification` (`api`, `domain`, `usecase`, `adapter-persistence`,
  `adapter-sms`).

  **Хранение и код.** Миграция `V9000` создаёт схему `identity_verification` и таблицу
  `identity_verifications`; код хранится только как HMAC-SHA256 с солью и серверным
  секретом `app.identity-verification.secret`. Пять попыток и статусы
  `PENDING`/`CONFIRMED`/`EXPIRED`/`FAILED` проверяются доменом; перед новой отправкой
  прежние `PENDING`-строки закрываются как `EXPIRED`. Неверный код коммитит попытку и
  запись `IDENTITY_FAILED`, поэтому `@Transactional(noRollbackFor = ...)` сохраняет счётчик
  и аудит, хотя API отвечает ошибкой.

  **Сценарий.** `start` требует владельца в `APPROVED`, `auth_time` не старше 5 минут,
  одну отправку в 60 секунд и не больше пяти за 15 минут; телефон маскируется как
  `+7 *** 45-67`. `confirm` сверяет HMAC, делает код одноразовым и создаёт подтверждение на
  15 минут. `sign` проверяет срок одобрения и `valid_until`, переводит заявку в
  `CONTRACT_SIGNED`, пишет историю, аудит и событие `ApplicationSignedEvent`; полный
  договор, PDF и выдача остаются тикетом 07. Карточка отдаёт последнее подтверждение и
  операции `verifyIdentity`/`sign`.

  **Контракты.** `auth_time` читается адаптером аккаунтов из JWT и передаётся в
  `CurrentUser`; `IdentityVerificationQuery` и `IdentityApplicationView` держат границу
  между модулями. `applications-api` получил ошибки `offer-expired` и
  `identity-verification-required`, обработчик — соответствующие `ProblemDetail`.

  **Тесты.** `IdentityVerificationApiTest` (9 сценариев) проверяет step-up, чужую заявку и
  черновик, неверный код и `attemptsLeft`, аудит с каналом и IP, маску телефона,
  одноразовость, лимиты 1/60 и 5/15 минут, истечение кода и подтверждения, исчерпание
  пяти попыток, отсутствие `debugCode` вне демо-профиля, отказ `sign` без подтверждения и
  успешную подпись без повторного входа. Модульные тесты домена проверяют маску, HMAC,
  истечение и пятую неудачную попытку. `./scripts/test-backend.sh -B verify` — 121 тест
  `app` плюс модульные, ArchUnit и Spotless зелёные.

  **Границы тикета.** SPA-часть (step-up `keycloak.login({ prompt: 'login' })`, `OtpInput`,
  таймер повторной отправки) и полный договор с PDF/выдачей остаются в тикете 07. Здесь
  `sign` уже требует подтверждение и переводит заявку в `CONTRACT_SIGNED`, но `credit_contracts`
  ещё не создаётся: ответ собирается из снимка решения заявки.
