# Спецификация 02. Модель данных

Выводится из [`01-domain.md`](01-domain.md); термины — [GLOSSARY.md](../../GLOSSARY.md).
18 бизнес-таблиц в целевой модели и отдельная инфраструктурная таблица outbox команд
`pipeline.workflow_commands` (ADR
[0018](../adr/0018-temporal-for-pipeline-orchestration.md)), PostgreSQL 16, миграции
Flyway по схемам модулей (ADR
[0017](../adr/0017-maven-modules-and-schema-per-module.md)). Созданы все 18 бизнес-таблиц;
`credit_contracts` появилась вместе с договорами, `identity_verifications` — тикетом 20,
`profile_documents` — личной библиотекой документов, `pending_email_changes` и
`transactional_emails` — сменой почты. В плане (п. 5.3) значилось 11 таблиц: добавлены
`interest_rates` (ставки по скоринговому диапазону), `scoring_runs` (история расчётов, нужна
из-за перезапуска скоринга), `notification_deliveries` (outbox почтовых отправлений с
повторами), `profile_documents` (личная библиотека), `pending_email_changes` (ожидание смены
почты), `transactional_emails` (письма подтверждения) и `identity_verifications`
(подтверждение личности перед подписанием) — это пойдёт в раздел 7 ПЗ «Корректировка
проекта» как фактическое уточнение модели. Транзакционные письма (`transactional_emails`) —
отдельная очередь, а не «Уведомление»: в личный список они не попадают (ADR
[0023](../adr/0023-email-change-with-step-up.md)).

## 1. Обзор

| №   | Таблица                      | Схема                   | Модуль-владелец         | Назначение                               | Статус  |
| --- | ---------------------------- | ----------------------- | ----------------------- | ---------------------------------------- | ------- |
| 1   | `users`                      | `accounts`              | `accounts`              | учётные записи                           | создана |
| 2   | `clients`                    | `clients`               | `clients`               | профиль клиента (физлица)                | создана |
| 3   | `employees`                  | `accounts`              | `accounts`              | профиль сотрудника банка                 | создана |
| 4   | `credit_applications`        | `applications`          | `applications`          | заявка и её текущее состояние            | создана |
| 5   | `borrower_profiles`          | `applications`          | `applications`          | анкета заёмщика по конкретной заявке     | создана |
| 6   | `application_documents`      | `documents`             | `documents`             | файлы, приложенные к заявке              | создана |
| 7   | `scoring_runs`               | `scoring`               | `scoring`               | история расчётов балла и ПДН             | создана |
| 8   | `credit_decisions`           | `decision`              | `decision`              | кредитные решения                        | создана |
| 9   | `credit_contracts`           | `decision`              | `decision`              | договоры                                 | создана |
| 10  | `notifications`              | `notifications`         | `notifications`         | уведомления пользователям                | создана |
| 11  | `application_status_history` | `applications`          | `applications`          | история переходов статусов               | создана |
| 12  | `audit_log`                  | `audit`                 | `audit`                 | журнал действий                          | создана |
| 13  | `interest_rates`             | `decision`              | `decision`              | справочник ставок по диапазону балла     | создана |
| 14  | `notification_deliveries`    | `notifications`         | `notifications`         | outbox почтовых отправлений и повторы    | создана |
| 15  | `identity_verifications`     | `identity_verification` | `identity-verification` | подтверждения личности перед подписанием | создана |
| 16  | `workflow_commands`          | `pipeline`              | `pipeline`              | outbox команд воркфлоу и повторы         | создана |
| 17  | `profile_documents`          | `documents`             | `documents`             | личная библиотека документов клиента     | создана |
| 18  | `pending_email_changes`      | `accounts`              | `accounts`              | ожидающие подтверждения смены почты      | создана |
| 19  | `transactional_emails`       | `notifications`         | `notifications`         | транзакционные письма вне списка уведомлений | создана |

Связи логические: `users 1—1 clients`, `users 1—1 employees`,
`clients 1—N credit_applications`, `credit_applications 1—1 borrower_profiles`,
`1—N application_documents`, `users 1—N profile_documents`, `1—N scoring_runs`, `1—N credit_decisions`,
`1—1 credit_contracts`, `1—N application_status_history`, `users 1—N notifications`,
`notifications 1—N notification_deliveries`, `users 1—N audit_log`,
`clients 1—N identity_verifications`, `credit_applications 1—N identity_verifications`,
`users 1—N pending_email_changes` (активное ожидание — одно). `transactional_emails` не связана
с `users` и `notifications`: это очередь писем, у которых нет строки уведомления.
Между схемами внешних ключей нет: ссылки хранятся идентификаторами и проверяются
сервисами. Внутри одной схемы FK остаются.

## 2. Таблицы

### 2.1. `accounts.users`

Учётные данные и роли живут в Keycloak (см. ADR
[0004](../adr/0004-keycloak-as-identity-provider.md)); таблица схемы `accounts` хранит
только профиль и внешний идентификатор.

| Поле          | Тип            | Ограничения                        |
| ------------- | -------------- | ---------------------------------- |
| `id`          | `BIGSERIAL`    | PK                                 |
| `keycloak_id` | `UUID`         | NOT NULL, UNIQUE — `sub` из токена |
| `email`       | `VARCHAR(255)` | NOT NULL, UNIQUE                   |
| `created_at`  | `TIMESTAMPTZ`  | NOT NULL, DEFAULT `now()`          |

Полей `password_hash` и `role` нет: пароль проверяет Keycloak, роль берётся из claim
`realm_access.roles` на каждом запросе. Дублирование роли в БД разошлось бы с Keycloak при
первом же изменении.

### 2.2. `clients.clients`

| Поле                      | Тип            | Ограничения                                                               |
| ------------------------- | -------------- | ------------------------------------------------------------------------- |
| `id`                      | `BIGSERIAL`    | PK                                                                        |
| `user_id`                 | `BIGINT`       | NOT NULL, UNIQUE — ссылка на `accounts.users` по значению, без FK         |
| `last_name`, `first_name` | `VARCHAR(100)` | NOT NULL                                                                  |
| `middle_name`             | `VARCHAR(100)` | NULL                                                                      |
| `birth_date`              | `DATE`         | NOT NULL                                                                  |
| `phone`                   | `VARCHAR(20)`  | NOT NULL                                                                  |
| `passport_series`         | `CHAR(4)`      | NOT NULL                                                                  |
| `passport_number`         | `CHAR(6)`      | NOT NULL                                                                  |
| `documents_verified_at`   | `TIMESTAMPTZ`  | NULL — когда сотрудник проверил текущий набор документов; актуальность 12 месяцев |
| `documents_changed_at`    | `TIMESTAMPTZ`  | NULL — когда набор обязательных документов последний раз менялся          |
| `profile_locked_at`       | `TIMESTAMPTZ`  | NULL — когда профиль заблокирован после первого ручного решения           |

UNIQUE (`passport_series`, `passport_number`). Паспортные данные — персональные данные,
поэтому в API они маскируются (`**** 123456`) для всех, кроме владельца и специалиста.
`documents_verified_at` выставляется при **любом** ручном решении специалиста — и при
одобрении, и при отказе (ADR
[0024](../adr/0024-document-verification-resets-on-change.md)); автоотказ проверку не ставит.
Это дата проверки, а не замок профиля. Документы считаются актуальными (`documentsCurrent`),
если проверка есть, набор не менялся после неё (`documents_changed_at IS NULL` или не позже
`documents_verified_at`) и прошло не больше 12 месяцев. Только по такому набору возможно
автоодобрение следующей заявки.

`profile_locked_at` — независимая от проверки отметка замка (ADR
[0022](../adr/0022-permanent-profile-lock.md), миграция `V2001`): после неё клиент не может
менять ФИО, дату рождения и паспорт, но телефон и почта остаются доступными. Замок не
снимается ни истечением 12 месяцев, ни изменением набора документов. `phone` — единственный
канал подтверждения личности перед подписанием, поэтому он обязателен и меняется только через
профиль. У профилей, проверенных до появления `V2001`, отметка восстанавливается по уже
известным фактам: миграция `V2003` берёт `documents_verified_at`, а `V3004` — первое ручное
решение по заявке из истории статусов (одобрение или отказ). При чтении замок тоже выводится
из первой проверки документов, если явной отметки нет. Это не отменяет независимость
состояний: проверка относится к текущему набору и сбрасывается, а замок остаётся навсегда.

### 2.3. `accounts.employees`

| Поле                      | Тип            | Ограничения                                            |
| ------------------------- | -------------- | ------------------------------------------------------ |
| `id`                      | `BIGSERIAL`    | PK                                                     |
| `user_id`                 | `BIGINT`       | NOT NULL, UNIQUE, FK → `accounts.users` (внутри схемы) |
| `last_name`, `first_name` | `VARCHAR(100)` | NOT NULL                                               |
| `middle_name`             | `VARCHAR(100)` | NULL                                                   |
| `position`                | `VARCHAR(100)` | NOT NULL                                               |

### 2.4. `applications.credit_applications`

| Поле                         | Тип             | Ограничения                                                |
| ---------------------------- | --------------- | ---------------------------------------------------------- |
| `id`                         | `BIGSERIAL`     | PK                                                         |
| `number`                     | `VARCHAR(20)`   | NOT NULL, UNIQUE — `КЗ-2026-000123`                        |
| `client_id`                  | `BIGINT`        | NOT NULL — ссылка на `clients.clients` по значению, без FK |
| `amount`                     | `NUMERIC(14,2)` | NOT NULL, CHECK > 0                                        |
| `term_months`                | `SMALLINT`      | NOT NULL, CHECK 6…84                                       |
| `purpose`                    | `VARCHAR(255)`  | NOT NULL                                                   |
| `status`                     | `VARCHAR(24)`   | NOT NULL, DEFAULT `DRAFT`, CHECK по 12 статусам            |
| `current_score`              | `SMALLINT`      | NULL, CHECK 0…1000                                         |
| `created_at`, `updated_at`   | `TIMESTAMPTZ`   | NOT NULL                                                   |
| `submitted_at`, `decided_at` | `TIMESTAMPTZ`   | NULL                                                       |
| `approval_expires_at`        | `TIMESTAMPTZ`   | NULL — срок действия одобрения, `decided_at + 14 дней`     |

Индексы: (`status`, `created_at` DESC), (`client_id`), (`status`, `approval_expires_at`) —
последний используется проверками срока и отчётами; таймер истечения ведёт конвейер
(ADR [0018](../adr/0018-temporal-for-pipeline-orchestration.md)), а не скан таблицы.
`current_score`, `current_pdn`, `current_rate` и `monthly_payment` — денормализованный
снимок последнего расчёта для реестра, фильтров и карточки; полная история лежит в
`scoring.scoring_runs`. Колонки добавлены миграцией `V3001` вместе с модулем `scoring`.
`decision_mode` (`AUTO`/`MANUAL`, миграция `V3002`) — снимок способа принятия решения:
по нему фильтрует реестр специалиста, не читая схему `decision`.

`number` присваивается при создании черновика из последовательности года:
`КЗ-{год}-{6 цифр}`. Последовательность, а не `MAX(number)+1`, чтобы две одновременные
заявки не получили один номер. Номер не меняется при повторной отправке и хранится в
карточке, реестре и ссылках из писем.

`approval_expires_at` выставляется сервисом при переходе в `APPROVED` (14 календарных
дней) и не очищается при дальнейшей смене статуса — остаётся в истории как условие
предложения. CHECK: `status <> 'APPROVED' OR approval_expires_at IS NOT NULL`.

### 2.5. `applications.borrower_profiles`

| Поле                        | Тип             | Ограничения                                                                   |
| --------------------------- | --------------- | ----------------------------------------------------------------------------- |
| `id`                        | `BIGSERIAL`     | PK                                                                            |
| `application_id`            | `BIGINT`        | NOT NULL, UNIQUE, FK → `applications.credit_applications` ON DELETE CASCADE   |
| `monthly_income`            | `NUMERIC(12,2)` | NOT NULL, CHECK > 0                                                           |
| `income_confirmation`       | `VARCHAR(16)`   | NOT NULL, CHECK IN (`CERTIFICATE`, `BANK_STATEMENT`, `DECLARED`)              |
| `employment_type`           | `VARCHAR(24)`   | NOT NULL, CHECK IN (`PERMANENT`, `FIXED_TERM`, `SELF_EMPLOYED`, `UNEMPLOYED`) |
| `employment_start_date`     | `DATE`          | NULL при `UNEMPLOYED`, иначе NOT NULL                                         |
| `existing_monthly_payments` | `NUMERIC(12,2)` | NOT NULL, DEFAULT 0, CHECK ≥ 0                                                |
| `created_at`                | `TIMESTAMPTZ`   | NOT NULL                                                                      |

CHECK: `employment_type = 'UNEMPLOYED' OR employment_start_date IS NOT NULL`.

Анкета привязана к заявке, а не к клиенту: доход и занятость фиксируются на момент подачи
и не переписывают историю при следующей заявке. `existing_monthly_payments` — резервный
источник платежей по действующим кредитам: при наличии ответа БКИ для ПДН используются
данные БКИ, а поле анкеты служит для сверки специалистом (спека 01, §5).

### 2.6. `documents.application_documents`

| Поле                         | Тип            | Ограничения                                                                  |
| ---------------------------- | -------------- | ---------------------------------------------------------------------------- |
| `id`                         | `BIGSERIAL`    | PK                                                                           |
| `application_id`             | `BIGINT`       | NOT NULL — ссылка на `applications.credit_applications` по значению, без FK  |
| `doc_type`                   | `VARCHAR(24)`  | NOT NULL, CHECK IN (`PASSPORT`, `INCOME_PROOF`, `EMPLOYMENT_PROOF`, `OTHER`) |
| `file_name`                  | `VARCHAR(255)` | NOT NULL                                                                     |
| `mime_type`                  | `VARCHAR(100)` | NOT NULL, CHECK IN (`application/pdf`, `image/jpeg`, `image/png`)            |
| `size_bytes`                 | `INTEGER`      | NOT NULL, CHECK 1…10 485 760                                                 |
| `storage_key`                | `VARCHAR(255)` | NOT NULL, UNIQUE — ключ объекта в MinIO                                      |
| `uploaded_by`                | `BIGINT`       | NOT NULL — ссылка на `accounts.users` по значению, без FK                    |
| `uploaded_at`                | `TIMESTAMPTZ`  | NOT NULL                                                                     |
| `source_profile_document_id` | `BIGINT`       | NULL — документ профиля, из которого сделана копия                           |

Индекс: (`application_id`); частичный UNIQUE (`application_id`,
`source_profile_document_id`) не даёт подтянуть один документ профиля дважды. Файл лежит в
бакете `documents` MinIO (см. ADR [0005](../adr/0005-minio-for-documents.md)), в БД — только
ключ объекта и метаданные. Загрузка идёт через бэкенд: проверка MIME и размера 10 МБ
выполняется до записи в хранилище. Скачивание — по presigned GET на 5 минут.

### 2.6.1. `documents.profile_documents`

| Поле          | Тип            | Ограничения                                                                  |
| ------------- | -------------- | ---------------------------------------------------------------------------- |
| `id`          | `BIGSERIAL`    | PK                                                                           |
| `user_id`     | `BIGINT`       | NOT NULL — ссылка на `accounts.users` по значению, без FK                    |
| `doc_type`    | `VARCHAR(24)`  | NOT NULL, CHECK IN (`PASSPORT`, `INCOME_PROOF`, `EMPLOYMENT_PROOF`, `OTHER`) |
| `file_name`   | `VARCHAR(255)` | NOT NULL                                                                     |
| `mime_type`   | `VARCHAR(100)` | NOT NULL, CHECK IN (`application/pdf`, `image/jpeg`, `image/png`)            |
| `size_bytes`  | `INTEGER`      | NOT NULL, CHECK 1…10 485 760                                                 |
| `storage_key` | `VARCHAR(255)` | NOT NULL, UNIQUE — ключ объекта `profiles/<userId>/...` в MinIO              |
| `uploaded_at` | `TIMESTAMPTZ`  | NOT NULL                                                                     |
| `content_sha256` | `CHAR(64)` | NULL — SHA-256 содержимого (`V4002`); у строк, загруженных до миграции, пусто |

Индекс: (`user_id`). Клиент загружает паспорт и справки один раз в профиль; при создании
заявки документы копируются в `application_documents` (объект копируется в хранилище,
метаданные связываются через `source_profile_document_id`). Копия живёт независимо от
профиля: удаление файла из библиотеки не ломает уже отправленную заявку.

`content_sha256` считается при загрузке и служит для двух правил: повторная загрузка того же
файла не считается изменением набора документов, а дедупликация при переносе документа из
заявки ищет совпадение по (`user_id`, `doc_type`, `content_sha256`) (ADR
[0024](../adr/0024-document-verification-resets-on-change.md)). Колонка nullable, чтобы
существующие строки не ломались: правило «изменилось / не изменилось» для них опирается на
факт новой загрузки.

### 2.7. `scoring.scoring_runs`

Создана вместе с модулем `scoring` (миграция `V6000`). `application_id` — ссылка на
`applications.credit_applications` по значению, без FK.

| Поле                    | Тип             | Ограничения                                                     |
| ----------------------- | --------------- | --------------------------------------------------------------- |
| `id`                    | `BIGSERIAL`     | PK                                                              |
| `application_id`        | `BIGINT`        | NOT NULL, без FK                                                |
| `score`                 | `SMALLINT`      | NOT NULL, CHECK 0…1000                                          |
| `pdn`                   | `NUMERIC(5,2)`  | NOT NULL, CHECK 0…100                                           |
| `monthly_payment`       | `NUMERIC(12,2)` | NOT NULL                                                        |
| `factor_credit_history` | `NUMERIC(4,3)`  | NOT NULL, CHECK 0…1                                             |
| `factor_income`         | `NUMERIC(4,3)`  | NOT NULL, CHECK 0…1                                             |
| `factor_employment`     | `NUMERIC(4,3)`  | NOT NULL, CHECK 0…1                                             |
| `factor_other`          | `NUMERIC(4,3)`  | NOT NULL, CHECK 0…1                                             |
| `bureau_summary`        | `JSONB`         | NULL — ответ мока БКИ                                           |
| `model_version`         | `VARCHAR(16)`   | NOT NULL, DEFAULT `v1`                                          |
| `recommendation`        | `VARCHAR(16)`   | NULL, CHECK IN (`AUTO_APPROVE`, `AUTO_REJECT`, `MANUAL_REVIEW`) |
| `recommendation_reason` | `TEXT`          | NULL — причина передачи человеку                                |
| `created_by`            | `BIGINT`        | NULL, ссылка на `accounts.users` без FK (NULL — система)        |
| `created_at`            | `TIMESTAMPTZ`   | NOT NULL                                                        |

Индекс: (`application_id`, `created_at` DESC). Четыре фактора сохраняются, чтобы на защите
и в разделе 6 показать расклад балла, а не только итог. `created_by = NULL` у
автоматического расчёта: системный шаг не имеет пользователя, как и `decided_by` у
автоматического решения. `recommendation` и `recommendation_reason` добавлены миграцией
`V6001`: карточка специалиста показывает не только балл, но и причину, по которой заявку
передали человеку. Рекомендация `NULL` у расчётов, сделанных до `V6001`, — карточка тогда
показывает причину из истории переходов.

### 2.8. `decision.credit_decisions`

Создана вместе с модулем `decision` (миграция `V7000`).

| Поле                   | Тип             | Ограничения                                                   |
| ---------------------- | --------------- | ------------------------------------------------------------- |
| `id`                   | `BIGSERIAL`     | PK                                                            |
| `application_id`       | `BIGINT`        | NOT NULL, ссылка на `applications.credit_applications` без FK |
| `decision`             | `VARCHAR(16)`   | NOT NULL, CHECK IN (`APPROVED`, `REJECTED`)                   |
| `reason`               | `TEXT`          | NOT NULL (для отказа обязателен, для одобрения — обоснование) |
| `approved_amount`      | `NUMERIC(14,2)` | NULL, CHECK > 0                                               |
| `approved_term_months` | `SMALLINT`      | NULL, CHECK 6…84                                              |
| `interest_rate`        | `NUMERIC(5,2)`  | NULL                                                          |
| `mode`                 | `VARCHAR(8)`    | NOT NULL, CHECK IN (`AUTO`, `MANUAL`)                         |
| `decided_by`           | `BIGINT`        | NULL, ссылка на `accounts.users` без FK (NULL — система)      |
| `created_at`           | `TIMESTAMPTZ`   | NOT NULL                                                      |

CHECK: при `APPROVED` поля `approved_amount`, `approved_term_months`, `interest_rate`
не NULL; при `mode = MANUAL` поле `decided_by` не NULL.

### 2.9. `decision.credit_contracts`

Таблица создана миграцией `V7001` вместе с договорами (тикет 07).

| Поле                        | Тип             | Ограничения                                                           |
| --------------------------- | --------------- | --------------------------------------------------------------------- |
| `id`                        | `BIGSERIAL`     | PK                                                                    |
| `application_id`            | `BIGINT`        | NOT NULL, UNIQUE, ссылка на `applications.credit_applications` без FK |
| `decision_id`               | `BIGINT`        | NOT NULL, UNIQUE, FK → `decision.credit_decisions`                    |
| `contract_number`           | `VARCHAR(32)`   | NOT NULL, UNIQUE — `ДК-2026-000123`                                   |
| `amount`, `monthly_payment` | `NUMERIC(12,2)` | NOT NULL                                                              |
| `term_months`               | `SMALLINT`      | NOT NULL                                                              |
| `interest_rate`             | `NUMERIC(5,2)`  | NOT NULL                                                              |
| `first_payment_date`        | `DATE`          | NOT NULL                                                              |
| `created_at`                | `TIMESTAMPTZ`   | NOT NULL                                                              |
| `signed_at`                 | `TIMESTAMPTZ`   | NULL                                                                  |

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

### 2.10. `notifications.notifications`

| Поле             | Тип            | Ограничения                                                                                     |
| ---------------- | -------------- | ----------------------------------------------------------------------------------------------- |
| `id`             | `BIGSERIAL`    | PK                                                                                              |
| `user_id`        | `BIGINT`       | NOT NULL — ссылка на `accounts.users` по значению, без FK                                       |
| `application_id` | `BIGINT`       | NULL — ссылка на `applications.credit_applications` без FK                                      |
| `type`           | `VARCHAR(24)`  | NOT NULL, CHECK IN (`STATUS_CHANGED`, `DOCUMENTS_REQUESTED`, `DECISION_MADE`, `CONTRACT_READY`) |
| `subject`        | `VARCHAR(255)` | NOT NULL                                                                                        |
| `body`           | `TEXT`         | NOT NULL                                                                                        |
| `read_at`        | `TIMESTAMPTZ`  | NULL                                                                                            |
| `created_at`     | `TIMESTAMPTZ`  | NOT NULL                                                                                        |

Индекс: (`user_id`, `read_at`).

### 2.11. `applications.application_status_history`

| Поле                 | Тип            | Ограничения                                                                      |
| -------------------- | -------------- | -------------------------------------------------------------------------------- |
| `id`                 | `BIGSERIAL`    | PK                                                                               |
| `application_id`     | `BIGINT`       | NOT NULL, FK → `applications.credit_applications` (внутри схемы)                 |
| `from_status`        | `VARCHAR(24)`  | NULL (NULL — создание заявки)                                                    |
| `to_status`          | `VARCHAR(24)`  | NOT NULL                                                                         |
| `event`              | `VARCHAR(32)`  | NOT NULL — имя события из §3.1 спеки 01 (`decline` и `expireOffer` включительно) |
| `comment`            | `TEXT`         | NULL                                                                             |
| `changed_by_user_id` | `BIGINT`       | NULL — ссылка на `accounts.users` по значению, без FK (NULL — система)           |
| `changed_by_email`   | `VARCHAR(255)` | NULL — снимок email автора перехода                                              |
| `changed_at`         | `TIMESTAMPTZ`  | NOT NULL                                                                         |

Индекс: (`application_id`, `changed_at`).

Автор перехода хранится снимком `changed_by_user_id` + `changed_by_email`, а не
JPA-связью с `accounts.users`: история должна читаться после переименования или удаления
учётной записи и не создавать cross-schema FK.

Создание заявки — не переход, а первая строка истории: `from_status = NULL`,
`to_status = 'DRAFT'`, `event = 'created'`. Поэтому в примере ответа API у первой записи
`from` пустой.

### 2.12. `audit.audit_log`

Создана вместе с модулем `audit` (миграция `V8000`). Заполняется сценариями: вход,
создание заявки, смена статуса, кредитное решение, подпись, отказ клиента, истечение срока,
подтверждение личности и админские изменения учётных записей. У автоматических действий
`actor_id` пуст, а в `details` указан актор «система».

| Поле          | Тип           | Ограничения                                                                                                                                                                                            |
| ------------- | ------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| `id`          | `BIGSERIAL`   | PK                                                                                                                                                                                                     |
| `actor_id`    | `BIGINT`      | NULL, ссылка на `accounts.users` без FK                                                                                                                                                                |
| `action`      | `VARCHAR(48)` | NOT NULL, CHECK IN (`LOGIN`, `LOGOUT`, `CREATE`, `UPDATE`, `DELETE`, `STATUS_CHANGE`, `DECISION`, `SIGN`, `DECLINE`, `EXPIRE`, `ISSUE`, `IDENTITY_CODE_SENT`, `IDENTITY_CONFIRMED`, `IDENTITY_FAILED`, `PROFILE_LOCKED`) |
| `entity_type` | `VARCHAR(48)` | NOT NULL                                                                                                                                                                                               |
| `entity_id`   | `BIGINT`      | NULL                                                                                                                                                                                                   |
| `details`     | `JSONB`       | NULL                                                                                                                                                                                                   |
| `created_at`  | `TIMESTAMPTZ` | NOT NULL                                                                                                                                                                                               |

Индексы: (`created_at` DESC), (`actor_id`). Аудит отвечает на три вопроса: кто, что и над
чем сделал; содержимое — в `details`.

Новое действие `PROFILE_LOCKED` добавлено миграцией `V8001`: оно фиксируется в момент, когда
ручное решение специалиста впервые поставило замок профиля (ADR
[0022](../adr/0022-permanent-profile-lock.md)); в `details` — актор, номер заявки и решение.
Повторные решения, когда замок уже стоит, новой записи не создают. Отдельного действия для
смены почты нет: это операция над учётной записью, а не новый вид аудита.

### 2.13. `decision.interest_rates`

Создана вместе с модулем `decision` (миграция `V7000`); заполняется той же миграцией.

| Поле        | Тип            | Ограничения                   |
| ----------- | -------------- | ----------------------------- |
| `id`        | `BIGSERIAL`    | PK                            |
| `score_min` | `SMALLINT`     | NOT NULL, UNIQUE              |
| `score_max` | `SMALLINT`     | NOT NULL, CHECK > `score_min` |
| `rate`      | `NUMERIC(5,2)` | NOT NULL, CHECK > 0           |

Заполняется миграцией: 350–449 → 26,00; 450–599 → 22,00; 600–749 → 18,50; 750–1000 → 15,00.
Непересечение диапазонов обеспечивается сид-данными и CHECK, а не триггером: справочник
меняется только миграцией.

### 2.14. `notifications.notification_deliveries`

Транзакционный outbox для внешних каналов (см. ADR
[0011](../adr/0011-email-outbox-with-retries.md)). Уведомление в интерфейсе — это сама
строка `notifications`; доставка создаётся только для внешнего канала.

| Поле              | Тип           | Ограничения                                                                            |
| ----------------- | ------------- | -------------------------------------------------------------------------------------- |
| `id`              | `BIGSERIAL`   | PK                                                                                     |
| `notification_id` | `BIGINT`      | NOT NULL, UNIQUE вместе с `channel`, FK → `notifications.notifications` (внутри схемы) |
| `channel`         | `VARCHAR(16)` | NOT NULL, CHECK IN (`EMAIL`, `SMS`)                                                    |
| `status`          | `VARCHAR(16)` | NOT NULL, DEFAULT `PENDING`, CHECK IN (`PENDING`, `SENDING`, `SENT`, `FAILED`, `DEAD`) |
| `attempts`        | `SMALLINT`    | NOT NULL, DEFAULT 0                                                                    |
| `next_attempt_at` | `TIMESTAMPTZ` | NOT NULL, DEFAULT `now()`                                                              |
| `last_error`      | `TEXT`        | NULL                                                                                   |
| `sent_at`         | `TIMESTAMPTZ` | NULL                                                                                   |
| `created_at`      | `TIMESTAMPTZ` | NOT NULL                                                                               |

Индекс: (`status`, `next_attempt_at`) — по нему шедуллер забирает пачку. Забор выполняется
через `SELECT … FOR UPDATE SKIP LOCKED`, чтобы при нескольких экземплярах одно письмо не
ушло дважды. Политика повторов: 1 мин, 5 мин, 15 мин, 1 час, 6 часов, максимум 6 попыток,
затем `DEAD`.

`SMS` в CHECK зарезервирован под будущие массовые уведомления. Одноразовые коды
подтверждения личности через outbox не идут: клиент ждёт код синхронно, а очередь с
повторами для этого не подходит (см. таблицу 2.15).

### 2.15. `identity_verification.identity_verifications`

Создана вместе с модулем `identity-verification` (миграция `V9000`).
Подтверждение личности перед подписанием (спека 01, §3.3). Одна строка — одна попытка:
отправка кода и её результат. Действующее подтверждение — последняя строка со
`status = 'CONFIRMED'` и `valid_until > now()`.

| Поле             | Тип           | Ограничения                                                                         |
| ---------------- | ------------- | ----------------------------------------------------------------------------------- |
| `id`             | `BIGSERIAL`   | PK                                                                                  |
| `client_id`      | `BIGINT`      | NOT NULL, ссылка на `clients.clients` без FK                                        |
| `application_id` | `BIGINT`      | NULL, ссылка на `applications.credit_applications` без FK                           |
| `channel`        | `VARCHAR(16)` | NOT NULL, CHECK IN (`SMS`)                                                          |
| `code_hash`      | `CHAR(64)`    | NOT NULL — HMAC-SHA256 от кода и `salt` с серверным секретом                        |
| `salt`           | `CHAR(32)`    | NOT NULL — случайная соль                                                           |
| `status`         | `VARCHAR(16)` | NOT NULL, DEFAULT `PENDING`, CHECK IN (`PENDING`, `CONFIRMED`, `EXPIRED`, `FAILED`) |
| `attempts`       | `SMALLINT`    | NOT NULL, DEFAULT 0, CHECK 0…5                                                      |
| `sent_at`        | `TIMESTAMPTZ` | NOT NULL                                                                            |
| `expires_at`     | `TIMESTAMPTZ` | NOT NULL — код живёт 5 минут                                                        |
| `confirmed_at`   | `TIMESTAMPTZ` | NULL                                                                                |
| `valid_until`    | `TIMESTAMPTZ` | NULL — подтверждение действует 15 минут                                             |
| `ip`             | `VARCHAR(45)` | NULL                                                                                |

Индексы: (`client_id`, `created_at` DESC), (`client_id`, `status`, `valid_until`).
CHECK: `status <> 'CONFIRMED' OR (confirmed_at IS NOT NULL AND valid_until IS NOT NULL)`.

Код в открытом виде не хранится: только HMAC с солью и серверным секретом. Обычный
SHA-256 здесь недостаточен: у шестизначного кода всего миллион вариантов, и по дампу такой
хеш перебирается офлайн за секунды; секрет, которого нет в базе, делает перебор бесполезным.
Строки не удаляются — по ним видно, сколько раз и когда клиент подтверждал личность.
Отправка идёт через порт `SmsGateway`; в демо-профиле его реализация пишет код в лог и
возвращает в ответе `start` (`debugCode`), в остальных профилях поля нет.

### 2.16. `pipeline.workflow_commands`

Транзакционный outbox команд Temporal (ADR
[0018](../adr/0018-temporal-for-pipeline-orchestration.md), тикет 22). Строка пишется в
той же транзакции, что и смена статуса заявки, поэтому окна «статус закоммичен, а
воркфлоу не запущен» нет. `application_id` — ссылка на `applications.credit_applications`
по значению, без cross-schema FK.

| Поле              | Тип           | Ограничения                                                                               |
| ----------------- | ------------- | ----------------------------------------------------------------------------------------- |
| `id`              | `BIGSERIAL`   | PK                                                                                        |
| `application_id`  | `BIGINT`      | NOT NULL                                                                                  |
| `command_type`    | `VARCHAR(24)` | NOT NULL, CHECK IN (`SUBMITTED`, `SIGN`, `DECLINE`, `OFFICER_DECISION`, `ISSUE_MANUALLY`) |
| `payload`         | `JSONB`       | NOT NULL, DEFAULT `{}` — снимок для диагностики; источник истины — PostgreSQL             |
| `status`          | `VARCHAR(16)` | NOT NULL, DEFAULT `PENDING`, CHECK IN (`PENDING`, `SENT`, `DEAD`)                         |
| `attempts`        | `SMALLINT`    | NOT NULL, DEFAULT 0, CHECK ≥ 0                                                            |
| `next_attempt_at` | `TIMESTAMPTZ` | NOT NULL, DEFAULT `now()`                                                                 |
| `created_at`      | `TIMESTAMPTZ` | NOT NULL                                                                                  |
| `sent_at`         | `TIMESTAMPTZ` | NULL                                                                                      |
| `last_error`      | `TEXT`        | NULL — класс и текст ошибки без стектрейсов и персональных данных                         |

Индексы: (`status`, `next_attempt_at`, `id`) для забора пачки, (`application_id`, `id`)
для порядка команд одной заявки. Релей раз в 2 секунды забирает готовые строки через
`SELECT … FOR UPDATE SKIP LOCKED`, отправляет `signalWithStart` и отмечает `SENT`;
ошибка возвращает команду в `PENDING` с экспоненциальным backoff, после пяти попыток —
`DEAD`. Гарантия — at-least-once: повторная команда идемпотентна благодаря фиксированному
`Workflow ID`, `REJECT_DUPLICATE` и сигналу, который лишь будит воркфлоу.

### 2.17. `accounts.pending_email_changes`

Ожидание подтверждения нового адреса (ADR
[0023](../adr/0023-email-change-with-step-up.md), миграция `V1001`). Строка создаётся
запросом `POST /me/email`; до перехода по ссылке действует прежний адрес из `users.email`.

| Поле         | Тип            | Ограничения                                                          |
| ------------ | -------------- | -------------------------------------------------------------------- |
| `id`         | `BIGSERIAL`    | PK                                                                   |
| `user_id`    | `BIGINT`       | NOT NULL, FK → `accounts.users` (внутри схемы)                       |
| `new_email`  | `VARCHAR(255)` | NOT NULL — будущий адрес и логин                                     |
| `token_hash` | `CHAR(64)`     | NOT NULL, UNIQUE — HMAC-SHA256 токена с серверным секретом           |
| `expires_at` | `TIMESTAMPTZ`  | NOT NULL — ссылка живёт 24 часа                                      |
| `used_at`    | `TIMESTAMPTZ`  | NULL — когда токен использован или ожидание заменено новым запросом  |
| `created_at` | `TIMESTAMPTZ`  | NOT NULL                                                             |

Частичный UNIQUE (`user_id`) WHERE `used_at IS NULL` держит одно активное ожидание на
пользователя: новый запрос закрывает предыдущий. Уникальность `token_hash` не даёт двум
ожиданиям получить один токен. Использованные строки не удаляются, чтобы повторный переход по
ссылке давал `410 /errors/email-change-token-used`, а не «не найдено». Индекс
(`user_id`, `used_at` DESC) обслуживает выборку ожидания. Сам токен в базе не хранится —
только HMAC с секретом приложения (`APP_EMAIL_CHANGE_SECRET`), поэтому по дампу его не
подобрать.

### 2.18. `notifications.transactional_emails`

Очередь транзакционных писем (ADR [0023](../adr/0023-email-change-with-step-up.md), миграция
`V5001`): подтверждение нового адреса и уведомление на старый. Это не «Уведомление»: строки в
`notifications.notifications` нет, в личном списке письмо не появляется, а `notification_id`
в `notification_deliveries` обязателен, поэтому понадобилась отдельная очередь.

| Поле              | Тип            | Ограничения                                                                 |
| ----------------- | -------------- | --------------------------------------------------------------------------- |
| `id`              | `BIGSERIAL`    | PK                                                                          |
| `recipient`       | `VARCHAR(255)` | NOT NULL — адрес получателя                                                 |
| `template`        | `VARCHAR(40)`  | NOT NULL, CHECK IN (`EMAIL_CHANGE_CONFIRMATION`, `EMAIL_CHANGED_NOTICE`)    |
| `parameters`      | `TEXT`         | NOT NULL — JSON-параметры шаблона, включая токен подтверждения               |
| `status`          | `VARCHAR(16)`  | NOT NULL, DEFAULT `PENDING`, CHECK IN (`PENDING`, `SENDING`, `SENT`, `FAILED`, `DEAD`) |
| `attempts`        | `SMALLINT`     | NOT NULL, DEFAULT 0                                                         |
| `next_attempt_at` | `TIMESTAMPTZ`  | NOT NULL, DEFAULT `now()`                                                   |
| `last_error`      | `TEXT`         | NULL                                                                        |
| `sent_at`         | `TIMESTAMPTZ`  | NULL                                                                        |
| `created_at`      | `TIMESTAMPTZ`  | NOT NULL                                                                    |

Индекс: (`status`, `next_attempt_at`) — по нему шедуллер забирает пачку через
`SELECT … FOR UPDATE SKIP LOCKED`, как и для `notification_deliveries` (ADR
[0011](../adr/0011-email-outbox-with-retries.md)). Шаблоны лежат в
`notifications/mail/transactional/`, retry-политика повторяет доставки уведомлений.

## 3. Миграции и демо-данные

Миграции лежат в `<module>-adapter-persistence/src/main/resources/db/migration/<module>/`
и подключены в `app/src/main/resources/application.yml` списком `spring.flyway.locations`.
Диапазоны версий закреплены за модулями (ADR 0017), поэтому миграция модуля может оказаться
ниже уже применённой миграции соседнего. Такие аддитивные миграции применяются благодаря
`spring.flyway.out-of-order: true`; изменяющие или удаляющие миграции задним числом
запрещены.

| Миграция                                  | Модуль                  | Схема                   | Содержимое                                                                                                                             |
| ----------------------------------------- | ----------------------- | ----------------------- | -------------------------------------------------------------------------------------------------------------------------------------- |
| `V1000__accounts_schema.sql`              | `accounts`              | `accounts`              | `CREATE SCHEMA`; `users`, `employees`; FK внутри схемы                                                                                 |
| `V1001__pending_email_changes.sql`        | `accounts`              | `accounts`              | `pending_email_changes`; частичный UNIQUE активного ожидания; FK → `users`                                                              |
| `V2000__clients_schema.sql`               | `clients`               | `clients`               | `CREATE SCHEMA`; `clients`; `user_id` без FK                                                                                           |
| `V2001__profile_lock.sql`                 | `clients`               | `clients`               | `profile_locked_at` — замок профиля (ADR 0022)                                                                                         |
| `V2002__documents_changed_at.sql`         | `clients`               | `clients`               | `documents_changed_at` — момент последнего изменения набора документов (ADR 0024)                                                      |
| `V2003__backfill_profile_lock.sql`        | `clients`               | `clients`               | `profile_locked_at` для профилей, проверенных до его появления: замок восстанавливается по `documents_verified_at`                     |
| `V3000__applications_schema.sql`          | `applications`          | `applications`          | `CREATE SCHEMA`; последовательность номеров, `credit_applications`, `borrower_profiles`, `application_status_history`; FK внутри схемы |
| `V3001__application_scoring_snapshot.sql` | `applications`          | `applications`          | `current_pdn`, `current_rate`, `monthly_payment` в `credit_applications`                                                               |
| `V3002__application_decision_mode.sql`    | `applications`          | `applications`          | `decision_mode` в `credit_applications`                                                                                                |
| `V3003__application_version.sql`          | `applications`          | `applications`          | `version` в `credit_applications` (оптимистичная блокировка)                                                                           |
| `V3004__backfill_client_profile_lock.sql` | `applications`          | `applications`, `clients` | замок профиля у клиентов с ручным решением по заявке до появления отметки: разовый ремонт данных                                          |
| `V4000__documents_schema.sql`             | `documents`             | `documents`             | `CREATE SCHEMA`; `application_documents` без cross-schema FK                                                                           |
| `V4001__profile_documents.sql`            | `documents`             | `documents`             | `profile_documents`; `application_documents.source_profile_document_id` + частичный UNIQUE                                             |
| `V4002__profile_document_content_hash.sql` | `documents`            | `documents`             | `profile_documents.content_sha256` (nullable) — хеш содержимого для правила изменения набора                                          |
| `V5000__notifications_schema.sql`         | `notifications`         | `notifications`         | `CREATE SCHEMA`; `notifications`, `notification_deliveries`; FK внутри схемы                                                           |
| `V5001__transactional_emails.sql`         | `notifications`         | `notifications`         | `transactional_emails` — отдельная очередь писем подтверждения почты, без строки уведомления                                          |
| `V6000__scoring_schema.sql`               | `scoring`               | `scoring`               | `CREATE SCHEMA`; `scoring_runs` без cross-schema FK                                                                                    |
| `V6001__scoring_recommendation.sql`       | `scoring`               | `scoring`               | `recommendation`, `recommendation_reason` в `scoring_runs`                                                                             |
| `V7000__decision_schema.sql`              | `decision`              | `decision`              | `CREATE SCHEMA`; `credit_decisions`, `interest_rates` и ставки по диапазонам                                                           |
| `V7001__credit_contracts.sql`             | `decision`              | `decision`              | `credit_contracts` — договоры из одобренного решения; график не хранится                                                              |
| `V8000__audit_schema.sql`                 | `audit`                 | `audit`                 | `CREATE SCHEMA`; `audit_log`                                                                                                           |
| `V8001__profile_locked_action.sql`        | `audit`                 | `audit`                 | действие `PROFILE_LOCKED` в CHECK `audit_log.action`                                                                                   |
| `V9000__identity_verification_schema.sql` | `identity-verification` | `identity_verification` | `CREATE SCHEMA`; `identity_verifications` без cross-schema FK                                                                          |
| `V10000__workflow_commands.sql`           | `pipeline`              | `pipeline`              | `CREATE SCHEMA`; `workflow_commands` — outbox команд Temporal; `application_id` без FK                                                 |

Правила:

- первая миграция модуля создаёт схему `CREATE SCHEMA IF NOT EXISTS <schema>`;
- таблицы создаются с явной схемой: `CREATE TABLE accounts.users (...)`;
- `public` остаётся только под `flyway_schema_history`;
- между схемами нет внешних ключей; ссылки — `BIGINT` без FK, существование проверяют
  сервисы. Внутри схемы FK сохраняются (`employees → users`,
  `borrower_profiles → credit_applications`, `application_status_history →
credit_applications`, `notification_deliveries → notifications`);
- версии разведены диапазонами: `accounts` 1000–1999, `clients` 2000–2999,
  `applications` 3000–3999, `documents` 4000–4999, `notifications` 5000–5999,
  `scoring` 6000–6999, `decision` 7000–7999, `audit` 8000–8999,
  `identity_verification` 9000–9999, `pipeline` 10000–10999;
- договоры появились миграцией `V7001` (тикет 07); таблиц будущих модулей не осталось.

Старая `V1__schema.sql` удалена вместе с 15 таблицами в `public`. Локальную и тестовую БД
нужно пересоздать (`./run.sh down -v && ./run.sh up`): миграции несовместимы по checksum,
а `flyway_schema_history` уже содержит записи старой схемы.

SQL-сида в репозитории нет: `V2__seed.sql` не существует. Демо-пользователи приходят из
[`realm-export.json`](../../infra/keycloak/realm-export.json) с фиксированными UUID; строки
`accounts.users` и профили `clients`/`employees` создаются при первом обращении к API по
`keycloak_id`/`sub` из токена. Целевой состав демо-данных для защиты — 1 администратор,
2 кредитных специалиста, 3 клиента, 4 ставки, 8–10 заявок в разных статусах, анкеты,
документы в MinIO и уведомления — появится отдельным сидом вместе с модулями `scoring` и
`decision`; сейчас эти таблицы ещё не созданы. У демо-клиентов зафиксированы телефоны,
чтобы код подтверждения было видно в демо-профиле (`app.sms.mock=true`). Пароль
демо-пользователей — `demo1234` (задаётся в realm-import).

## 4. Решённые вопросы

1. Файлы документов — MinIO (S3 API), presigned GET; в БД `storage_key`.
2. Денормализованный `current_score` в `credit_applications` — принят; расчётные
   `current_pdn` / `current_rate` / `monthly_payment` появятся вместе с модулем `scoring`,
   когда сущность начнёт их отображать.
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
12. Проверка документов и замок профиля хранятся разными колонками (`documents_verified_at` и
    `profile_locked_at`): у них разные правила и сроки, а совмещение сделало бы невозможным
    «заблокирован, но документы не проверены» (ADR 0022, 0024).
13. Изменение набора документов определяется по `documents_changed_at` и хешу содержимого
    `profile_documents.content_sha256`, а не по имени файла: повторная загрузка того же файла
    не должна сбрасывать проверку (ADR 0024).
14. Ожидание смены почты — отдельная таблица с частичным UNIQUE активной записи и хешем
    токена; транзакционные письма — отдельная очередь `transactional_emails`, потому что
    `notification_deliveries` требует видимой строки уведомления (ADR 0023).
