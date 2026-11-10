# 20: Подтверждение личности перед подписанием

**What to build:** клиент перед подписанием заново входит в Keycloak и вводит одноразовый код из SMS; без действующего подтверждения `sign` отклоняется. SMS-шлюз замокан, код виден только в демо-профиле.

**Blocked by:** 03, 06

**Status:** ready-for-agent

- [ ] Таблица `identity_verifications`: канал, `code_hash` (HMAC-SHA256 с солью и серверным секретом), статус, попытки, `expires_at` (5 минут), `valid_until` (15 минут)
- [ ] `POST /applications/{id}/identity-verification/start`: владелец и `APPROVED`, лимиты 1/60 с и 5/15 мин, маска телефона; сверх лимита — `429 /errors/otp-rate-limited`
- [ ] `POST /applications/{id}/identity-verification/confirm`: сверка хеша, 5 попыток, подтверждение на 15 минут, неверный код — `400 /errors/otp-invalid` с `attemptsLeft`
- [ ] Проверка claim `auth_time` (не старше 5 минут) только на `start`, иначе `409 /errors/reauthentication-required`; `confirm` и `sign` опираются на код и `valid_until`
- [ ] `POST /applications/{id}/sign` требует `valid_until > now()`, иначе `409 /errors/identity-verification-required`; в `allowedOperations` появляется `verifyIdentity`
- [ ] Порт `SmsGateway` и мок-реализация: код в лог, `debugCode` в ответе `start` только при `app.sms.mock=true`
- [ ] Аудит: отправка кода, успешное и неуспешное подтверждение с каналом и IP
- [ ] Тесты: без подтверждения `sign` отклоняется, после подтверждения проходит, подпись в пределах 15 минут не требует повторного входа, код одноразовый, лимиты и истечение 5/15 минут работают
