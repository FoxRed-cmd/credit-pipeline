# Спецификация 02. Модель данных

Выводится из [`01-domain.md`](01-domain.md). 15 таблиц, PostgreSQL 16, миграции Flyway.
В плане (п. 5.3) значилось 11 таблиц: добавлены `interest_rates` (ставки по скоринговому
диапазону), `scoring_runs` (история расчётов, нужна из-за перезапуска скоринга),
`notification_deliveries` (outbox почтовых отправлений с повторами) и
`identity_verifications` (подтверждение личности перед подписанием) — это пойдёт в раздел 7
ПЗ «Корректировка проекта» как фактическое уточнение модели.

## 1. Обзор

| № | Таблица | Назначение |
|---|---|---|
| 1 | `users` | учётные записи и роль |
| 2 | `clients` | профиль клиента (физлица) |
| 3 | `employees` | профиль сотрудника банка |
| 4 | `credit_applications` | заявка и её текущее состояние |
| 5 | `borrower_profiles` | анкета заёмщика по конкретной заявке |
| 6 | `application_documents` | файлы, приложенные к заявке |
| 7 | `scoring_runs` | история расчётов балла и ПДН |
| 8 | `credit_decisions` | кредитные решения |
| 9 | `credit_contracts` | договоры |
| 10 | `notifications` | уведомления пользователям |
| 11 | `application_status_history` | история переходов статусов |
| 12 | `audit_log` | журнал действий |
| 13 | `interest_rates` | справочник ставок по диапазону балла |
| 14 | `notification_deliveries` | outbox почтовых отправлений и повторы |
| 15 | `identity_verifications` | подтверждения личности перед подписанием |

Связи: `users 1—1 clients`, `users 1—1 employees`, `clients 1—N credit_applications`,
`credit_applications 1—1 borrower_profiles`, `1—N application_documents`,
`1—N scoring_runs`, `1—N credit_decisions`, `1—1 credit_contracts`,
`1—N application_status_history`, `users 1—N notifications`,
`notifications 1—N notification_deliveries`, `users 1—N audit_log`,
`clients 1—N identity_verifications`, `credit_applications 1—N identity_verifications`.

## 2. Таблицы

### 2.1. `users`

Учётные данные и роли живут в Keycloak (см. ADR
[0004](../adr/0004-keycloak-as-identity-provider.md)); таблица хранит только профиль и
внешний идентификатор.

| Поле | Тип | Ограничения |
|---|---|---|
| `id` | `BIGSERIAL` | PK |
| `keycloak_id` | `UUID` | NOT NULL, UNIQUE — `sub` из токена |
| `email` | `VARCHAR(255)` | NOT NULL, UNIQUE |
| `created_at` | `TIMESTAMPTZ` | NOT NULL, DEFAULT `now()` |

Полей `password_hash` и `role` нет: пароль проверяет Keycloak, роль берётся из claim
`realm_access.roles` на каждом запросе. Дублирование роли в БД разошлось бы с Keycloak при
первом же изменении.

### 2.2. `clients`

| Поле | Тип | Ограничения |
|---|---|---|
| `id` | `BIGSERIAL` | PK |
| `user_id` | `BIGINT` | NOT NULL, UNIQUE, FK → `users` |
| `last_name`, `first_name` | `VARCHAR(100)` | NOT NULL |
| `middle_name` | `VARCHAR(100)` | NULL |
| `birth_date` | `DATE` | NOT NULL |
| `phone` | `VARCHAR(20)` | NOT NULL |
| `passport_series` | `CHAR(4)` | NOT NULL |
| `passport_number` | `CHAR(6)` | NOT NULL |
| `documents_verified_at` | `TIMESTAMPTZ` | NULL — когда сотрудник проверил пакет документов; актуальность 12 месяцев |

UNIQUE (`passport_series`, `passport_number`). Паспортные данные — персональные данные,
поэтому в API они маскируются (`**** 123456`) для всех, кроме владельца и специалиста.
`documents_verified_at` выставляется при ручном одобрении заявки и является условием
автоодобрения следующей заявки этого клиента. `phone` — единственный канал подтверждения
личности перед подписанием, поэтому он обязателен и меняется только через профиль.

### 2.3. `employees`

| Поле | Тип | Ограничения |
|---|---|---|
| `id` | `BIGSERIAL` | PK |
| `user_id` | `BIGINT` | NOT NULL, UNIQUE, FK → `users` |
| `last_name`, `first_name` | `VARCHAR(100)` | NOT NULL |
| `middle_name` | `VARCHAR(100)` | NULL |
| `position` | `VARCHAR(100)` | NOT NULL |

### 2.4. `credit_applications`

| Поле | Тип | Ограничения |
|---|---|---|
| `id` | `BIGSERIAL` | PK |
| `number` | `VARCHAR(20)` | NOT NULL, UNIQUE — `КЗ-2026-000123` |
| `client_id` | `BIGINT` | NOT NULL, FK → `clients` |
| `amount` | `NUMERIC(14,2)` | NOT NULL, CHECK > 0 |
| `term_months` | `SMALLINT` | NOT NULL, CHECK 6…84 |
| `purpose` | `VARCHAR(255)` | NOT NULL |
| `status` | `VARCHAR(24)` | NOT NULL, DEFAULT `DRAFT`, CHECK по 12 статусам |
| `current_score` | `SMALLINT` | NULL, CHECK 0…1000 |
| `current_pdn` | `NUMERIC(5,2)` | NULL, CHECK 0…100 |
| `current_rate` | `NUMERIC(5,2)` | NULL |
| `monthly_payment` | `NUMERIC(12,2)` | NULL |
| `created_at`, `updated_at` | `TIMESTAMPTZ` | NOT NULL |
| `submitted_at`, `decided_at` | `TIMESTAMPTZ` | NULL |
| `approval_expires_at` | `TIMESTAMPTZ` | NULL — срок действия одобрения, `decided_at + 14 дней` |

Индексы: (`status`, `created_at` DESC), (`client_id`), (`status`, `approval_expires_at`) —
последний нужен шедуллеру, который закрывает просроченные `APPROVED`.
Поля `current_*` — денормализованный снимок последнего расчёта для реестра и фильтров;
полная история — в `scoring_runs`.

`number` присваивается при создании черновика из последовательности года:
`КЗ-{год}-{6 цифр}`. Последовательность, а не `MAX(number)+1`, чтобы две одновременные
заявки не получили один номер. Номер не меняется при повторной отправке и хранится в
карточке, реестре и ссылках из писем.

`approval_expires_at` выставляется сервисом при переходе в `APPROVED` (14 календарных
дней) и не очищается при дальнейшей смене статуса — остаётся в истории как условие
предложения. CHECK: `status <> 'APPROVED' OR approval_expires_at IS NOT NULL`.

### 2.5. `borrower_profiles`

| Поле | Тип | Ограничения |
|---|---|---|
| `id` | `BIGSERIAL` | PK |
| `application_id` | `BIGINT` | NOT NULL, UNIQUE, FK → `credit_applications` ON DELETE CASCADE |
| `monthly_income` | `NUMERIC(12,2)` | NOT NULL, CHECK > 0 |
| `income_confirmation` | `VARCHAR(16)` | NOT NULL, CHECK IN (`CERTIFICATE`, `BANK_STATEMENT`, `DECLARED`) |
| `employment_type` | `VARCHAR(24)` | NOT NULL, CHECK IN (`PERMANENT`, `FIXED_TERM`, `SELF_EMPLOYED`, `UNEMPLOYED`) |
| `employment_start_date` | `DATE` | NULL при `UNEMPLOYED`, иначе NOT NULL |
| `existing_monthly_payments` | `NUMERIC(12,2)` | NOT NULL, DEFAULT 0, CHECK ≥ 0 |
| `created_at` | `TIMESTAMPTZ` | NOT NULL |

CHECK: `employment_type = 'UNEMPLOYED' OR employment_start_date IS NOT NULL`.

Анкета привязана к заявке, а не к клиенту: доход и занятость фиксируются на момент подачи
и не переписывают историю при следующей заявке. `existing_monthly_payments` — резервный
источник платежей по действующим кредитам: при наличии ответа БКИ для ПДН используются
данные БКИ, а поле анкеты служит для сверки специалистом (спека 01, §5).

### 2.6. `application_documents`

| Поле | Тип | Ограничения |
|---|---|---|
| `id` | `BIGSERIAL` | PK |
| `application_id` | `BIGINT` | NOT NULL, FK → `credit_applications` |
| `doc_type` | `VARCHAR(24)` | NOT NULL, CHECK IN (`PASSPORT`, `INCOME_PROOF`, `EMPLOYMENT_PROOF`, `OTHER`) |
| `file_name` | `VARCHAR(255)` | NOT NULL |
| `mime_type` | `VARCHAR(100)` | NOT NULL, CHECK IN (`application/pdf`, `image/jpeg`, `image/png`) |
| `size_bytes` | `INTEGER` | NOT NULL, CHECK 1…10 485 760 |
| `storage_key` | `VARCHAR(255)` | NOT NULL, UNIQUE — ключ объекта в MinIO |
| `uploaded_by` | `BIGINT` | NOT NULL, FK → `users` |
| `uploaded_at` | `TIMESTAMPTZ` | NOT NULL |

Индекс: (`application_id`). Файл лежит в бакете `documents` MinIO (см.
ADR [0005](../adr/0005-minio-for-documents.md)), в БД — только ключ объекта и метаданные.
Загрузка идёт через бэкенд: проверка MIME и размера 10 МБ выполняется до записи в хранилище.
Скачивание — по presigned GET на 5 минут.

### 2.7. `scoring_runs`

| Поле | Тип | Ограничения |
|---|---|---|
| `id` | `BIGSERIAL` | PK |
| `application_id` | `BIGINT` | NOT NULL, FK → `credit_applications` |
| `score` | `SMALLINT` | NOT NULL, CHECK 0…1000 |
| `pdn` | `NUMERIC(5,2)` | NOT NULL, CHECK 0…100 |
| `monthly_payment` | `NUMERIC(12,2)` | NOT NULL |
| `factor_credit_history` | `NUMERIC(4,3)` | NOT NULL, CHECK 0…1 |
| `factor_income` | `NUMERIC(4,3)` | NOT NULL, CHECK 0…1 |
| `factor_employment` | `NUMERIC(4,3)` | NOT NULL, CHECK 0…1 |
| `factor_other` | `NUMERIC(4,3)` | NOT NULL, CHECK 0…1 |
| `bureau_summary` | `JSONB` | NULL — ответ мока БКИ |
| `model_version` | `VARCHAR(16)` | NOT NULL, DEFAULT `v1` |
| `created_by` | `BIGINT` | NULL, FK → `users` (NULL — система) |
| `created_at` | `TIMESTAMPTZ` | NOT NULL |

Индекс: (`application_id`, `created_at` DESC). Четыре фактора сохраняются, чтобы на защите
и в разделе 6 показать расклад балла, а не только итог. `created_by = NULL` у
автоматического расчёта: системный шаг не имеет пользователя, как и `decided_by` у
автоматического решения.

### 2.8. `credit_decisions`

| Поле | Тип | Ограничения |
|---|---|---|
| `id` | `BIGSERIAL` | PK |
| `application_id` | `BIGINT` | NOT NULL, FK → `credit_applications` |
| `decision` | `VARCHAR(16)` | NOT NULL, CHECK IN (`APPROVED`, `REJECTED`) |
| `reason` | `TEXT` | NOT NULL (для отказа обязателен, для одобрения — обоснование) |
| `approved_amount` | `NUMERIC(14,2)` | NULL, CHECK > 0 |
| `approved_term_months` | `SMALLINT` | NULL, CHECK 6…84 |
| `interest_rate` | `NUMERIC(5,2)` | NULL |
| `mode` | `VARCHAR(8)` | NOT NULL, CHECK IN (`AUTO`, `MANUAL`) |
| `decided_by` | `BIGINT` | NULL, FK → `users` (NULL — система) |
| `created_at` | `TIMESTAMPTZ` | NOT NULL |

CHECK: при `APPROVED` поля `approved_amount`, `approved_term_months`, `interest_rate`
не NULL; при `mode = MANUAL` поле `decided_by` не NULL.

### 2.9. `credit_contracts`

| Поле | Тип | Ограничения |
|---|---|---|
| `id` | `BIGSERIAL` | PK |
| `application_id` | `BIGINT` | NOT NULL, UNIQUE, FK → `credit_applications` |
| `decision_id` | `BIGINT` | NOT NULL, UNIQUE, FK → `credit_decisions` |
| `contract_number` | `VARCHAR(32)` | NOT NULL, UNIQUE — `ДК-2026-000123` |
| `amount`, `monthly_payment` | `NUMERIC(12,2)` | NOT NULL |
| `term_months` | `SMALLINT` | NOT NULL |
| `interest_rate` | `NUMERIC(5,2)` | NOT NULL |
| `first_payment_date` | `DATE` | NOT NULL |
| `created_at` | `TIMESTAMPTZ` | NOT NULL |
| `signed_at` | `TIMESTAMPTZ` | NULL |

Договор формируется из кредитного решения: `amount`, `term_months` и `interest_rate` берутся
из `approved_amount`, `approved_term_months` и `interest_rate` соответственно. При
автоодобрении это условия заявки и ставка из `interest_rates` по баллу; при ручном решении —
то, что утвердил специалист. `first_payment_date` = дата решения + 1 календарный месяц:
правило детерминированное, поэтому PDF и тесты не зависят от времени подписания.

График платежей не хранится: он детерминированно вычисляется из суммы, срока и ставки при
формировании PDF. Хранить 60 строк на договор ради данных, которые нельзя изменить, —
лишняя сущность.

Если клиент отказался (`CANCELLED`) или одобрение истекло (`EXPIRED`), договор остаётся
неподписанным: `signed_at = NULL`, выдача не выполняется. Строка сохраняется для аудита —
по ней видно, какие условия были предложены клиенту.

### 2.10. `notifications`

| Поле | Тип | Ограничения |
|---|---|---|
| `id` | `BIGSERIAL` | PK |
| `user_id` | `BIGINT` | NOT NULL, FK → `users` |
| `application_id` | `BIGINT` | NULL, FK → `credit_applications` |
| `type` | `VARCHAR(24)` | NOT NULL, CHECK IN (`STATUS_CHANGED`, `DOCUMENTS_REQUESTED`, `DECISION_MADE`, `CONTRACT_READY`) |
| `subject` | `VARCHAR(255)` | NOT NULL |
| `body` | `TEXT` | NOT NULL |
| `read_at` | `TIMESTAMPTZ` | NULL |
| `created_at` | `TIMESTAMPTZ` | NOT NULL |

Индекс: (`user_id`, `read_at`).

### 2.11. `application_status_history`

| Поле | Тип | Ограничения |
|---|---|---|
| `id` | `BIGSERIAL` | PK |
| `application_id` | `BIGINT` | NOT NULL, FK → `credit_applications` |
| `from_status` | `VARCHAR(24)` | NULL (NULL — создание заявки) |
| `to_status` | `VARCHAR(24)` | NOT NULL |
| `event` | `VARCHAR(32)` | NOT NULL — имя события из §3.1 спеки 01 (`decline` и `expireOffer` включительно) |
| `comment` | `TEXT` | NULL |
| `changed_by` | `BIGINT` | NULL, FK → `users` (NULL — система) |
| `changed_at` | `TIMESTAMPTZ` | NOT NULL |

Индекс: (`application_id`, `changed_at`).

Создание заявки — не переход, а первая строка истории: `from_status = NULL`,
`to_status = 'DRAFT'`, `event = 'created'`. Поэтому в примере ответа API у первой записи
`from` пустой.

### 2.12. `audit_log`

| Поле | Тип | Ограничения |
|---|---|---|
| `id` | `BIGSERIAL` | PK |
| `actor_id` | `BIGINT` | NULL, FK → `users` |
| `action` | `VARCHAR(48)` | NOT NULL, CHECK IN (`LOGIN`, `LOGOUT`, `CREATE`, `UPDATE`, `DELETE`, `STATUS_CHANGE`, `DECISION`, `SIGN`, `DECLINE`, `EXPIRE`, `ISSUE`, `IDENTITY_CODE_SENT`, `IDENTITY_CONFIRMED`, `IDENTITY_FAILED`) |
| `entity_type` | `VARCHAR(48)` | NOT NULL |
| `entity_id` | `BIGINT` | NULL |
| `details` | `JSONB` | NULL |
| `created_at` | `TIMESTAMPTZ` | NOT NULL |

Индексы: (`created_at` DESC), (`actor_id`). Аудит отвечает на три вопроса: кто, что и над
чем сделал; содержимое — в `details`.

### 2.13. `interest_rates`

| Поле | Тип | Ограничения |
|---|---|---|
| `id` | `BIGSERIAL` | PK |
| `score_min` | `SMALLINT` | NOT NULL, UNIQUE |
| `score_max` | `SMALLINT` | NOT NULL, CHECK > `score_min` |
| `rate` | `NUMERIC(5,2)` | NOT NULL, CHECK > 0 |

Заполняется миграцией: 350–449 → 26,00; 450–599 → 22,00; 600–749 → 18,50; 750–1000 → 15,00.
Непересечение диапазонов обеспечивается сид-данными и CHECK, а не триггером: справочник
меняется только миграцией.

### 2.14. `notification_deliveries`

Транзакционный outbox для внешних каналов (см. ADR
[0011](../adr/0011-email-outbox-with-retries.md)). Уведомление в интерфейсе — это сама
строка `notifications`; доставка создаётся только для внешнего канала.

| Поле | Тип | Ограничения |
|---|---|---|
| `id` | `BIGSERIAL` | PK |
| `notification_id` | `BIGINT` | NOT NULL, UNIQUE вместе с `channel`, FK → `notifications` |
| `channel` | `VARCHAR(16)` | NOT NULL, CHECK IN (`EMAIL`, `SMS`) |
| `status` | `VARCHAR(16)` | NOT NULL, DEFAULT `PENDING`, CHECK IN (`PENDING`, `SENDING`, `SENT`, `FAILED`, `DEAD`) |
| `attempts` | `SMALLINT` | NOT NULL, DEFAULT 0 |
| `next_attempt_at` | `TIMESTAMPTZ` | NOT NULL, DEFAULT `now()` |
| `last_error` | `TEXT` | NULL |
| `sent_at` | `TIMESTAMPTZ` | NULL |
| `created_at` | `TIMESTAMPTZ` | NOT NULL |

Индекс: (`status`, `next_attempt_at`) — по нему шедуллер забирает пачку. Забор выполняется
через `SELECT … FOR UPDATE SKIP LOCKED`, чтобы при нескольких экземплярах одно письмо не
ушло дважды. Политика повторов: 1 мин, 5 мин, 15 мин, 1 час, 6 часов, максимум 6 попыток,
затем `DEAD`.

`SMS` в CHECK зарезервирован под будущие массовые уведомления. Одноразовые коды
подтверждения личности через outbox не идут: клиент ждёт код синхронно, а очередь с
повторами для этого не подходит (см. таблицу 2.15).

### 2.15. `identity_verifications`

Подтверждение личности перед подписанием (спека 01, §3.3). Одна строка — одна попытка:
отправка кода и её результат. Действующее подтверждение — последняя строка со
`status = 'CONFIRMED'` и `valid_until > now()`.

| Поле | Тип | Ограничения |
|---|---|---|
| `id` | `BIGSERIAL` | PK |
| `client_id` | `BIGINT` | NOT NULL, FK → `clients` |
| `application_id` | `BIGINT` | NULL, FK → `credit_applications` — заявка, из карточки которой начали |
| `channel` | `VARCHAR(16)` | NOT NULL, CHECK IN (`SMS`) |
| `code_hash` | `CHAR(64)` | NOT NULL — HMAC-SHA256 от кода и `salt` с серверным секретом |
| `salt` | `CHAR(32)` | NOT NULL — случайная соль |
| `status` | `VARCHAR(16)` | NOT NULL, DEFAULT `PENDING`, CHECK IN (`PENDING`, `CONFIRMED`, `EXPIRED`, `FAILED`) |
| `attempts` | `SMALLINT` | NOT NULL, DEFAULT 0, CHECK 0…5 |
| `sent_at` | `TIMESTAMPTZ` | NOT NULL |
| `expires_at` | `TIMESTAMPTZ` | NOT NULL — код живёт 5 минут |
| `confirmed_at` | `TIMESTAMPTZ` | NULL |
| `valid_until` | `TIMESTAMPTZ` | NULL — подтверждение действует 15 минут |
| `ip` | `VARCHAR(45)` | NULL |

Индексы: (`client_id`, `created_at` DESC), (`client_id`, `status`, `valid_until`).
CHECK: `status <> 'CONFIRMED' OR (confirmed_at IS NOT NULL AND valid_until IS NOT NULL)`.

Код в открытом виде не хранится: только HMAC с солью и серверным секретом. Обычный
SHA-256 здесь недостаточен: у шестизначного кода всего миллион вариантов, и по дампу такой
хеш перебирается офлайн за секунды; секрет, которого нет в базе, делает перебор бесполезным.
Строки не удаляются — по ним видно, сколько раз и когда клиент подтверждал личность.
Отправка идёт через порт `SmsGateway`; в демо-профиле его реализация пишет код в лог и
возвращает в ответе `start` (`debugCode`), в остальных профилях поля нет.

## 3. Миграции, сид и демо-данные

| Артефакт | Содержимое |
|---|---|
| `V1__schema.sql` | 15 таблиц, индексы, CHECK-ограничения |
| `V2__seed.sql` | пользователи с фиксированными `keycloak_id`, профили, ставки, 8–10 заявок |
| `infra/keycloak/realm-export.json` | realm `credit-pipeline`, роли, клиенты, пользователи |

Состав демо-данных: 1 администратор, 2 кредитных специалиста, 3 клиента, 4 ставки, 8–10
заявок (по одной-две в каждом статусе, включая `REJECTED`, `CANCELLED`, `EXPIRED`,
`APPROVED`, `ISSUED`), анкеты, документы в MinIO, уведомления. У всех заявок заполнен
`number`, у заявок в `APPROVED` — `approval_expires_at`. У демо-клиентов фиксированные
телефоны, чтобы код подтверждения было видно в демо-профиле (`app.sms.mock=true`). Пароль
всех демо-пользователей — `demo1234` (задаётся в realm-import).

UUID пользователей заранее зафиксированы в `realm-export.json` и продублированы в
`V2__seed.sql`: тогда профили `clients`/`employees` уже связаны с учётными записями
Keycloak и при первом входе ничего не нужно связывать вручную.

## 4. Решённые вопросы

1. Файлы документов — MinIO (S3 API), presigned GET; в БД `storage_key`.
2. Денормализованные `current_score` / `current_pdn` / `current_rate` / `monthly_payment`
   в `credit_applications` — приняты.
3. `scoring_runs` как отдельная таблица истории — принята.
4. PDF договора не хранится, генерируется по запросу — принято.
5. Профили через `users 1—1 clients/employees` — приняты; роли и пароли — в Keycloak.
6. Почта — outbox `notification_deliveries` + шедуллер с экспоненциальными повторами;
   массовые `SMS`-уведомления не реализуются (перспектива в выводах). Канал `SMS` в CHECK
   зарезервирован; коды подтверждения личности идут не через outbox, а через отдельный
   `SmsGateway` (таблица 2.15).
7. Срок действия одобрения — 14 дней, хранится в `credit_applications.approval_expires_at`;
   отказ клиента и истечение срока — отдельные терминальные статусы `CANCELLED` и
   `EXPIRED`, а не `REJECTED`.
8. Подтверждение личности — step-up в Keycloak по `auth_time` и одноразовый код по SMS;
   попытки хранятся в `identity_verifications`, код — только HMAC-хешем, реальный
   SMS-провайдер заменён мок-шлюзом.
9. Анкета заёмщика — отдельная таблица и отдельный метод `PUT /applications/{id}/profile`;
   `submit` без анкеты запрещён, иначе скоринг было бы не на чем считать.
10. Номер заявки — столбец `credit_applications.number` (`КЗ-{год}-{6 цифр}`), а не
    вычисление из `id`: номер нужен в реестре, ссылках и договоре и не должен меняться.
11. `requires_coapproval` удалено из модели: сценария второго согласующего в курсовой нет,
    мёртвое поле только путало бы описание решения.
