# Спецификация 03. Контракт REST API

Источник истины — TypeSpec в `api/tsp/`; сгенерированный OpenAPI 3.0 лежит в
`api/openapi.yaml` и коммитится. Из него генерируются Java-интерфейсы и TypeScript-клиент
(ADR [0007](../adr/0007-openapi-first-typespec.md)). Swagger UI отдаёт тот же файл спеки.
Термины — [GLOSSARY.md](../../GLOSSARY.md).

## 1. Общие правила

| Правило        | Значение                                                                                                                  |
| -------------- | ------------------------------------------------------------------------------------------------------------------------- |
| Базовый путь   | `/api/v1`                                                                                                                 |
| Формат         | JSON, `Content-Type: application/json`, кроме загрузки и PDF                                                              |
| Аутентификация | `Authorization: Bearer <JWT>` от Keycloak; access-токен 15 минут, refresh — 8 часов, тихое обновление через `keycloak-js` |
| Роли           | realm roles `CLIENT`, `OFFICER`, `ADMIN`                                                                                  |
| Деньги         | `number` с двумя знаками: `125000.00`                                                                                     |
| Даты           | ISO-8601 UTC: `2026-11-10T14:30:00Z`                                                                                      |
| Идентификаторы | `Long`                                                                                                                    |
| Пагинация      | `page` (с 0), `size` (по умолчанию 20, максимум 100)                                                                      |
| Сортировка     | `sort=<поле>,<asc\|desc>`, по умолчанию `createdAt,desc`                                                                  |

### 1.1. Ошибки

Все ошибки — `ProblemDetail` (RFC 9457) с машинным `type`:

| Код | `type`                                   | Когда                                                                        |
| --- | ---------------------------------------- | ---------------------------------------------------------------------------- |
| 400 | `/errors/validation-failed`              | не прошла Bean Validation, `errors[]` с полями                               |
| 400 | `/errors/otp-invalid`                    | неверный код подтверждения личности, в ответе `attemptsLeft`                 |
| 400 | `/errors/email-change-token-invalid`     | токен смены почты не найден, пустой или обрезан                              |
| 401 | —                                        | нет или просрочен токен (формирует Spring Security)                          |
| 403 | `/errors/forbidden`                      | роль не позволяет операцию                                                   |
| 404 | `/errors/not-found`                      | объекта нет или он чужой (не раскрываем существование)                       |
| 409 | `/errors/invalid-status-transition`      | переход не разрешён из текущего статуса                                      |
| 409 | `/errors/concurrent-modification`        | заявку изменило параллельное действие, повторите после перечитывания         |
| 409 | `/errors/delivery-not-retryable`         | повтор отправленной доставки (`SENT`/`SENDING`) из админки                   |
| 409 | `/errors/offer-expired`                  | срок действия одобрения истёк, подписание и отказ невозможны                 |
| 409 | `/errors/identity-verification-required` | подписание без действующего подтверждения личности                           |
| 409 | `/errors/reauthentication-required`      | вход был больше 5 минут назад, нужен step-up в Keycloak: смена почты, начало подтверждения личности |
| 409 | `/errors/profile-required`               | у клиента нет профиля перед созданием или отправкой заявки                   |
| 409 | `/errors/profile-locked`                 | профиль заблокирован: меняются только телефон и почта, распознавание недоступно |
| 409 | `/errors/borrower-profile-required`      | анкета заёмщика не заполнена перед отправкой заявки                          |
| 409 | `/errors/documents-required`             | нет полного пакета документов перед отправкой, в ответе `missingDocuments[]` |
| 409 | `/errors/email-already-taken`            | новый адрес почты уже занят в `users` или Keycloak                           |
| 410 | `/errors/email-change-token-expired`     | ссылка подтверждения почты старше 24 часов                                   |
| 410 | `/errors/email-change-token-used`        | ссылка уже использована или заменена новым запросом                          |
| 413 | `/errors/document-too-large`             | файл больше 10 МБ                                                            |
| 415 | `/errors/unsupported-media-type`         | MIME не PDF/JPEG/PNG (для распознавания — не JPEG/PNG)                       |
| 422 | `/errors/passport-not-recognized`        | скан паспорта не удалось распознать; поля заполняются вручную                |
| 429 | `/errors/otp-rate-limited`               | код запрошен слишком часто или исчерпаны попытки ввода                       |
| 503 | `/errors/keycloak-unavailable`           | Admin API Keycloak недоступен                                                |
| 503 | `/errors/storage-unavailable`            | хранилище документов (MinIO) недоступно                                      |

## 2. Карта методов

36 методов в 8 группах: профиль, заявки, документы, договор, подтверждение почты, дашборд,
уведомления, администрирование. Основной путь — автоматический: после `submit` конвейер сам
проходит проверки, скоринг и правила. Ручные операции доступны только для исключений
(статус `UNDER_REVIEW`). `—` означает, что роль не имеет доступа.

| №   | Метод и путь                                            | `CLIENT`                                                                    | `OFFICER`                       | `ADMIN`  | Ответ                                  |
| --- | ------------------------------------------------------- | --------------------------------------------------------------------------- | ------------------------------- | -------- | -------------------------------------- |
| 1   | `GET /me`                                               | свой                                                                        | свой                            | свой     | `MeDto`                                |
| 2   | `PUT /me/profile`                                       | ✔                                                                           | —                               | —        | `ClientProfileDto`                     |
| 3   | `POST /me/email`                                        | ✔, свежий `auth_time`                                                       | —                               | —        | 202 `PendingEmailDto`                  |
| 4   | `DELETE /me/email`                                      | ✔                                                                           | —                               | —        | 204                                    |
| 5   | `GET /applications`                                     | свои                                                                        | ✔, по умолчанию исключения      | ✔        | `Page<ApplicationListItemDto>`         |
| 6   | `POST /applications`                                    | ✔                                                                           | —                               | —        | 201 `ApplicationDto`                   |
| 7   | `GET /applications/{id}`                                | своя                                                                        | ✔                               | ✔        | `ApplicationCardDto`                   |
| 8   | `PATCH /applications/{id}`                              | свой `DRAFT`                                                                | —                               | —        | `ApplicationDto`                       |
| 9   | `PUT /applications/{id}/profile`                        | своя, только `DRAFT`                                                        | —                               | —        | `BorrowerProfileDto`                   |
| 10  | `POST /applications/{id}/submit`                        | своя, профиль, анкета и полный пакет документов                             | —                               | —        | `ApplicationDto` (дальше — конвейер)   |
| 11  | `POST /applications/{id}/request-documents`             | —                                                                           | только `UNDER_REVIEW`           | —        | `ApplicationDto`                       |
| 12  | `POST /applications/{id}/scoring`                       | —                                                                           | только `UNDER_REVIEW`, пересчёт | —        | `ScoringResultDto`                     |
| 13  | `POST /applications/{id}/decision`                      | —                                                                           | только `UNDER_REVIEW`           | —        | `DecisionDto`                          |
| 14  | `POST /applications/{id}/sign`                          | своя; `APPROVED`, срок не истёк, личность подтверждена                      | —                               | —        | `ContractDto` (выдача — автоматически) |
| 15  | `POST /applications/{id}/issue`                         | —                                                                           | аварийно                        | аварийно | `ApplicationDto`                       |
| 16  | `POST /applications/{id}/decline`                       | своя, только `APPROVED` и не истёк срок                                     | —                               | —        | `ApplicationDto`                       |
| 17  | `POST /applications/{id}/identity-verification/start`   | своя, только `APPROVED` и не истёк срок                                     | —                               | —        | `IdentityChallengeDto`                 |
| 18  | `POST /applications/{id}/identity-verification/confirm` | своя                                                                        | —                               | —        | `IdentityVerificationDto`              |
| 19  | `GET /me/documents`                                     | ✔                                                                           | —                               | —        | `DocumentDto[]`                        |
| 20  | `POST /me/documents`                                    | ✔                                                                           | —                               | —        | 201 `DocumentDto`                      |
| 21  | `DELETE /me/documents/{docId}`                          | ✔, свой                                                                     | —                               | —        | 204                                    |
| 22  | `POST /me/documents/{docId}/recognize`                  | ✔, свой `PASSPORT` в JPEG/PNG, профиль не заблокирован                      | —                               | —        | `PassportRecognitionDto`               |
| 23  | `POST /applications/{id}/documents/from-profile`        | своя, `DRAFT`/`SUBMITTED`/`DOCUMENT_CHECK`/`NEEDS_DOCUMENTS`/`UNDER_REVIEW` | —                               | —        | 201 `DocumentDto[]`                    |
| 24  | `POST /applications/{id}/documents`                     | своя, `DRAFT`/`SUBMITTED`/`DOCUMENT_CHECK`/`NEEDS_DOCUMENTS`/`UNDER_REVIEW` | —                               | —        | 201 `DocumentDto`                      |
| 25  | `GET /applications/{id}/documents/{docId}`              | свой                                                                        | ✔                               | ✔        | `DocumentDto`                          |
| 26  | `DELETE /applications/{id}/documents/{docId}`           | свой, только `DRAFT`/`NEEDS_DOCUMENTS`                                      | —                               | —        | 204                                    |
| 27  | `GET /applications/{id}/contract/pdf`                   | свой                                                                        | ✔                               | ✔        | `application/pdf`                      |
| 28  | `POST /auth/email/confirm`                              | без входа, по токену из письма                                              | без входа                       | без входа | `EmailChangeConfirmationDto`           |
| 29  | `GET /dashboard/summary`                                | —                                                                           | ✔                               | ✔        | `DashboardSummaryDto`                  |
| 30  | `GET /notifications`                                    | свои                                                                        | свои                            | свои     | `Page<NotificationDto>`                |
| 31  | `POST /notifications/{id}/read`                         | своё                                                                        | своё                            | своё     | 204                                    |
| 32  | `GET /admin/users`                                      | —                                                                           | —                               | ✔        | `Page<UserListItemDto>`                |
| 33  | `PATCH /admin/users/{userId}`                           | —                                                                           | —                               | ✔        | `UserListItemDto`                      |
| 34  | `GET /admin/audit`                                      | —                                                                           | —                               | ✔        | `Page<AuditEntryDto>`                  |
| 35  | `GET /admin/deliveries`                                 | —                                                                           | —                               | ✔        | `Page<DeliveryDto>`                    |
| 36  | `POST /admin/deliveries/{id}/retry`                     | —                                                                           | —                               | ✔        | 202 `DeliveryDto`                      |

Отдельного `POST /auth/login` нет: вход и самостоятельная регистрация клиента происходят на
страницах Keycloak в теме `credit-pipeline` (ADR
[0020](../adr/0020-keycloak-theme-for-login-and-registration.md), спека 04, §3.1), а токен
выдаёт Authorization Code + PKCE. SPA только перенаправляет на тему и принимает возврат;
`GET /me` заменяет «кто я» и создаёт строку `users` при первом входе.

`GET /applications` по умолчанию возвращает очередь исключений; полный реестр —
параметром `scope=all`. `CANCELLED` и `EXPIRED` в очередь исключений не попадают и видны
только в полном реестре. Клиент в этом методе видит только свои заявки, включая `DRAFT`.
Фильтры реестра: `status` (повторяемый параметр — мультивыбор), `createdFrom`/`createdTo`
(период по дате создания, включительно), `clientName` (поиск по фамилии без учёта
регистра), `mode` (`AUTO`/`MANUAL` — способ принятия решения).

## 3. Модели

### 3.0. Общие модели

| Модель                         | Поля                                                                                                                     |
| ------------------------------ | ------------------------------------------------------------------------------------------------------------------------ |
| `MeDto`                        | `id?`, `email`, `role`, `clientProfile?`, `employeeProfile?`, `pendingEmail?`                                            |
| `ClientDto`                    | `id`, `fullName`, `phone`, `email`, `passportMasked`, `birthDate?`, `documentsVerifiedAt?`, `documentsChangedAt?`, `documentsCurrent`, `profileLockedAt?` |
| `ClientProfileDto`             | `lastName`, `firstName`, `middleName?`, `birthDate`, `phone`, `passportSeries`, `passportNumber`, `documentsVerifiedAt?`, `documentsChangedAt?`, `documentsCurrent?`, `profileLockedAt?` |
| `BorrowerProfileDto`           | `monthlyIncome`, `incomeConfirmation`, `employmentType`, `employmentStartDate?`, `existingMonthlyPayments`               |
| `UpsertBorrowerProfileRequest` | те же пять полей; `employmentStartDate` обязателен, кроме `employmentType = UNEMPLOYED`                                  |
| `ApplicationDto`               | `id`, `number`, `status`, `amount`, `termMonths`, `purpose`, `createdAt`, `updatedAt`                                    |
| `StatusChangeDto`              | `from?`, `to`, `event`, `comment?`, `changedBy?`, `changedAt`                                                            |

`MeDto.id` заполняется после ленивого создания строки `users` (тикет 03); в скелете поле может быть `null`.
`MeDto.pendingEmail` заполняется только клиенту и только при активном ожидании смены почты
(§3.8): до подтверждения `email` остаётся действующим адресом.

Даты профиля означают разное и не заменяют друг друга: `documentsVerifiedAt` — когда
сотрудник проверил текущий набор, `documentsChangedAt` — когда набор менялся после проверки,
`profileLockedAt` — когда профиль заблокирован после первого ручного решения.
`documentsCurrent` — вычисленное «проверены, не менялись, не старше 12 месяцев»; в
`ClientDto` и `ApplicationListItemDto` оно обязательно, в `ClientProfileDto` — нет, потому
что та же модель служит телом `PUT /me/profile`, а в ответе `/me` заполняется всегда.
Замок профиля (`profileLockedAt != null`) не означает, что документы проверены: после
изменения набора или истечения 12 месяцев `documentsCurrent = false`, а замок остаётся.

`ApplicationDto` — не карточка: это краткий ответ на создание, правку и отправку.
`ApplicationCardDto` агрегирует скоринг, договор, документы и историю.

### 3.1. Заявка

`ApplicationListItemDto`: `id`, `number`, `clientName`, `amount`, `termMonths`, `status`,
`score`, `pdn`, `purpose`, `hasBorrowerProfile`, `documentsVerifiedAt`, `documentsCurrent`,
`decisionMode`, `createdAt`, `updatedAt`, `decidedAt`. `documentsCurrent` показывает, можно ли
ещё автоодобрить заявку: после изменения набора оно становится `false` сразу, не дожидаясь
истечения 12 месяцев (спека 01, §3.4).

`ApplicationCardDto` (агрегат для карточки):

| Поле                              | Тип                            | Примечание                                                               |
| --------------------------------- | ------------------------------ | ------------------------------------------------------------------------ |
| `id`, `number`                    | `Long`, `String`               | номер вида `КЗ-2026-000123`                                              |
| `status`                          | `` `DRAFT` \| … \| `ISSUED` `` | 12 значений из спеки 01                                                  |
| `amount`, `termMonths`, `purpose` |                                | условия заявки                                                           |
| `client`                          | `ClientDto`                    | ФИО, телефон, email, паспорт замаскирован                                |
| `profile`                         | `BorrowerProfileDto?`          | доход, занятость, существующие платежи; `null` в черновике без анкеты    |
| `latestScoring`                   | `ScoringResultDto?`            | последний расчёт                                                         |
| `decision`                        | `DecisionDto?`                 |                                                                          |
| `approvalExpiresAt`               | `Date?`                        | срок действия одобрения; заполнен у одобренных заявок                    |
| `identityVerification`            | `IdentityVerificationDto?`     | последнее подтверждение личности; `null`, если проверку ещё не проходили |
| `contract`                        | `ContractDto?`                 |                                                                          |
| `documents`                       | `DocumentDto[]`                |                                                                          |
| `history`                         | `StatusChangeDto[]`            | от старых к новым                                                        |
| `allowedOperations`               | `string[]`                     | что доступно текущей роли сейчас                                         |

`allowedOperations` — серверный ответ на вопрос «какие кнопки показать»: фронтенд не
дублирует таблицу переходов, а рисует то, что вернул бэкенд. Возможные значения:
`submit`, `requestDocuments`, `scoring`, `decision`, `sign`, `verifyIdentity`, `decline`,
`issue` (аварийный), `editProfile`, `uploadDocuments`, `deleteDocument`, `downloadContract`.
`editProfile` появляется в `DRAFT`; `verifyIdentity` — в `APPROVED`, когда действующего
подтверждения личности нет или оно истекло; `sign` — когда подтверждение есть.

`CreateApplicationRequest`: `amount` (> 0, ≤ 5 000 000), `termMonths` (6…84), `purpose`
(5…255 символов). `UpdateApplicationRequest` — те же три поля, доступно только в `DRAFT`.

Номер `number` присваивается при создании (`КЗ-{год}-{6 цифр}`) и не меняется. Анкета
заполняется отдельным методом `PUT /applications/{id}/profile` (только `DRAFT`); `submit`
без неё возвращает `409 /errors/borrower-profile-required`. В `UpsertBorrowerProfileRequest`
`monthlyIncome > 0`, `existingMonthlyPayments ≥ 0`, `incomeConfirmation` и `employmentType`
из перечислений спеки 02, `employmentStartDate` не позже сегодняшней даты и обязателен,
кроме `UNEMPLOYED`.

`DeclineApplicationRequest`: `reason?` (до 500 символов). Причина попадает в
`application_status_history.comment` и в аудит.

`IdentityChallengeDto`, `ConfirmIdentityRequest` и `IdentityVerificationDto` — в §3.3.

`RequestDocumentsRequest`: `comment` (обязателен), `documentTypes[]` (`PASSPORT`,
`INCOME_PROOF`, `EMPLOYMENT_PROOF`, `OTHER`).

### 3.2. Скоринг и решение

`ScoringResultDto`: `score`, `pdn`, `monthlyPayment`, `interestRate`,
`factors { creditHistory, income, employment, other }`, `recommendation`
(`` `AUTO_APPROVE` \| `AUTO_REJECT` \| `MANUAL_REVIEW` ``), `recommendationReason?`
(обоснование правил, почему заявка ушла человеку), `createdAt`, `createdBy?`.
Клиент `latestScoring` не получает: балл, факторы и причина передачи видны только `OFFICER`/`ADMIN`.

`DecisionRequest`: `decision` (`APPROVED`/`REJECTED`), `reason` (обязателен), для одобрения —
`approvedAmount`, `approvedTermMonths`. Ставки в запросе нет: она определяется баллом по
справочнику `interest_rates`, специалист её не переопределяет. Утверждённые сумма и срок
становятся условиями договора.

`DecisionDto`: `decision`, `reason`, `mode` (`AUTO`/`MANUAL`), `approvedAmount?`,
`approvedTermMonths?`, `interestRate?`, `decidedBy?` (пусто у
системных решений), `createdAt`.

`ContractDto`: `contractNumber`, `amount`, `termMonths`, `interestRate`, `monthlyPayment`,
`firstPaymentDate`, `createdAt`, `signedAt?`.

### 3.3. Подтверждение личности

`IdentityChallengeDto`: `challengeId`, `phoneMasked` (`+7 *** 45-67`), `expiresAt` (код
живёт 5 минут), `resendAvailableAt` (через 60 секунд), `attemptsLeft`, `debugCode?`.
`debugCode` возвращается только при `app.sms.mock=true` — чтобы демонстрация не зависела
от чтения логов; в боевом профиле поля нет.

`ConfirmIdentityRequest`: `code` — строка из шести цифр, `^\d{6}$`.

`IdentityVerificationDto`: `verifiedAt`, `validUntil`, `channel` (`SMS`), `phoneMasked`.
`validUntil = verifiedAt + 15 минут`; фронтенд по этому полю скрывает кнопку «Подписать»,
не дожидаясь, пока сервер вернёт `identity-verification-required`.

Порядок: `start` помечает прежние `PENDING`-попытки как `EXPIRED`, создаёт новую и отдаёт
код мок-шлюзу `SmsGateway`; `confirm` сверяет HMAC и создаёт подтверждение на 15 минут.
Только `start` требует `auth_time` не старше 5 минут, иначе
`409 /errors/reauthentication-required`; `confirm` проверяет живость кода и попытки, а
`sign` — только `valid_until > now()`. Поэтому после подтверждения клиент может подписать в
течение 15 минут, не проходя повторный вход. Лимиты: 1 отправка в 60 секунд, 5 отправок за
15 минут, 5 попыток ввода; сверх лимита — `429 /errors/otp-rate-limited`. Неверный код —
`400 /errors/otp-invalid` с `attemptsLeft`.

### 3.4. Документы

`UploadDocumentRequest`: multipart `file` + `docType`. `DocumentDto`: `id`, `docType`,
`fileName`, `mimeType`, `sizeBytes`, `uploadedAt`, `downloadUrl`, `downloadUrlExpiresAt`,
`sourceProfileDocumentId?`. Ссылка presigned и живёт 5 минут; `GET …/documents/{docId}` выдаёт
свежую.

Личная библиотека: `GET/POST /me/documents` и `DELETE /me/documents/{docId}`. Файл
проверяется той же валидацией, что и документ заявки, и лежит по ключу
`profiles/<userId>/<uuid>.<ext>`. `POST /applications/{id}/documents/from-profile` с
`documentIds[]` копирует выбранные файлы в заявку: объект копируется в MinIO, в
`application_documents` появляется `source_profile_document_id`. Повторный выбор того же
документа дубликат не создаёт. Отправка без паспорта, подтверждения дохода и занятости
возвращает `409 /errors/documents-required` с `missingDocuments[]`; конвейер не
запускается.

`POST /me/documents/{docId}/recognize` распознаёт скан паспорта локальным Tesseract
(ADR [0022](../adr/0022-permanent-profile-lock.md)): только `PASSPORT` в JPEG/PNG, только
свой документ. Ответ `PassportRecognitionDto`: `lastName?`, `firstName?`, `middleName?`,
`birthDate?`, `passportSeries?`, `passportNumber?`, `confident`. Нормализация — ФИО в
регистре «Фамилия Имя Отчество», дата по ISO, серия и номер только цифрами; MRZ TD3
используется, если читается. Непрочитанные и неуверенные поля не выдумываются. Ошибки:
нераспознанный скан — `422 /errors/passport-not-recognized`, заблокированный профиль —
`409 /errors/profile-locked`, не JPEG/PNG — `415 /errors/unsupported-media-type`, не
`PASSPORT` — `400 /errors/validation-failed`. Файл остаётся в хранилище и наружу не
отправляется; распознавание не удаляет скан и не меняет профиль само по себе — значения
подставляет клиент в форме, а сохранение идёт через `PUT /me/profile`.

### 3.5. Уведомления и доставки

`NotificationDto`: `id`, `type`, `subject`, `body`, `applicationId?`, `readAt?`, `createdAt`.

Письмо `CONTRACT_READY` (шаблон «договор готов») содержит ссылку
`{app.frontend-base-url}/my/applications/{applicationId}?action=sign`. Ссылка ведёт на
карточку в SPA и открывает её с подсветкой действия «Подписать», а не на presigned-URL и не
на endpoint подписи: сначала клиент проходит аутентификацию, затем на карточке видит договор
и кнопку «Подписать». Прямая ссылка на PDF не используется, потому что presigned-ссылка
живёт 5 минут.

`DeliveryDto`: `id`, `notificationId`, `notificationType`, `recipientEmail?`, `channel`,
`status`, `attempts`, `nextAttemptAt`, `lastError?`, `sentAt?`. Тип письма и адрес получателя
берутся из уведомления и справочника учётных записей пакетно на страницу; адрес пуст, только
если учётная запись получателя недоступна.

`GET /admin/deliveries` отдаёт очередь новыми сверху и принимает `page`, `size` и
`status` (`PENDING`/`SENDING`/`SENT`/`FAILED`/`DEAD`). `POST /admin/deliveries/{id}/retry`
сбрасывает попытки, ошибку и время следующей попытки, возвращая доставку в `PENDING`
(202); для `SENT`/`SENDING` — 409.

Клиентские письма не дублируют друг друга: `STATUS_CHANGED` приходит на смену статуса,
кроме `NEEDS_DOCUMENTS`, `APPROVED` и `REJECTED`. Для `NEEDS_DOCUMENTS` есть подробное
`DOCUMENTS_REQUESTED`, для `APPROVED`/`REJECTED` — `DECISION_MADE`, а одобрение вдобавок
даёт `CONTRACT_READY` о готовом договоре. Специалисты получают `STATUS_CHANGED` на каждый
переход.

### 3.6. Дашборд

`DashboardSummaryDto`: `byStatus { status: count }`, `approvedSum` (за всё время),
`avgScore`, `conversionRate` (подано → выдано), `stpShare` (доля автоматических решений),
`avgAutoProcessingHours` (среднее время автопрохождения) и
`series: { periodStart, submitted, issued, autoDecisions, manualDecisions }[]`
за последние 30 дней в недельных точках.

### 3.7. Администрирование

`UserListItemDto`: `id`, `email`, `role`, `enabled`, `fullName?`, `createdAt`.
`UpdateUserRequest`: `enabled?`, `role?` — изменение идёт через Keycloak Admin API.

`GET /admin/users` листает Keycloak (`page`, `size`, `search` по email, имени и фамилии);
локальная строка `accounts.users` создаётся для найденных учётных записей лениво, чтобы
вернуть `id`. Служебный клиент `credit-pipeline-admin` имеет роли `manage-users` и
`view-users`. Недоступность Keycloak — `503 /errors/keycloak-unavailable`; страница
показывает ошибку и не теряет остальные строки. Смена роли действует после обновления
access-токена, то есть не позже 15 минут.

`AuditEntryDto`: `id`, `actorEmail?`, `action`, `entityType`, `entityId?`, `details`,
`createdAt`.

`GET /admin/audit` принимает `page`, `size`, `createdFrom`, `createdTo` (календарные дни
UTC, включительно), `actorEmail` и `action` из CHECK-списка `audit_log`; неизвестное действие —
`400 /errors/validation-failed`. У системных записей `actorEmail` пуст.

### 3.8. Почта учётной записи и её смена

Почта — логин и адрес писем, поэтому меняется в два шага (ADR
[0023](../adr/0023-email-change-with-step-up.md)); отдельного метода смены пароля или логина
нет.

`POST /me/email` (`CLIENT`) принимает `RequestEmailChangeRequest { newEmail }`, проверяет
формат, занятость в `users` и Keycloak и требует `auth_time` не старше 5 минут — иначе
`409 /errors/reauthentication-required`. Ответ — `202` с `PendingEmailDto` (`newEmail`,
`requestedAt`, `expiresAt`): новый адрес сохранён как ожидающий, на него ушло транзакционное письмо со
ссылкой на 24 часа, в базе лежит только хеш токена. Активное ожидание у пользователя одно:
новый запрос заменяет предыдущее. Ошибки: `400 /errors/validation-failed` с полем `newEmail`,
`409 /errors/email-already-taken`. `DELETE /me/email` отменяет ожидание и отвечает `204`;
повторная отмена не падает.

`POST /auth/email/confirm` — публичный метод без токена: принимает `ConfirmEmailRequest`
(`token`) и отвечает `EmailChangeConfirmationDto` (`email`). Ссылка одноразовая: после
подтверждения Keycloak меняет e-mail и имя пользователя (логин = почта), зеркало
`users.email` обновляется, на прежний адрес уходит письмо «почта изменена». Ошибки:
`400 /errors/email-change-token-invalid` (токен пуст, обрезан или не найден),
`410 /errors/email-change-token-expired` (старше 24 часов),
`410 /errors/email-change-token-used` (уже использован или заменён новым запросом),
`409 /errors/email-already-taken` (адрес заняли между запросом и подтверждением). Сессии не
отзываются: новый адрес сразу виден в `GET /me`, в токене — после обновления, не позже
15 минут; до подтверждения действует прежний адрес.

## 4. Соответствие переходам статусов

| Событие                | Кто инициирует   | Из → в                               | Как вызывается                               |
| ---------------------- | ---------------- | ------------------------------------ | -------------------------------------------- |
| `submit`               | клиент           | `DRAFT` → `SUBMITTED`                | `POST …/submit`, профиль, анкета и полный пакет |
| `autoCheck`            | система          | `SUBMITTED` → `DOCUMENT_CHECK`       | сразу после `submit`                         |
| `requestDocuments`     | специалист       | `UNDER_REVIEW` → `NEEDS_DOCUMENTS`   | `POST …/request-documents`, вручную         |
| `resubmit`             | система          | `NEEDS_DOCUMENTS` → `SUBMITTED`      | автоматически после загрузки полного пакета  |
| `startScoring`         | система          | `DOCUMENT_CHECK` → `SCORING`         | сразу после проверки документов              |
| `approveAutomatically` | система          | `SCORING` → `APPROVED`               | правила §3.2 спеки 01                        |
| `rejectAutomatically`  | система          | `SCORING` → `REJECTED`               | правила §3.2 спеки 01                        |
| `referToOfficer`       | система          | `SCORING` → `UNDER_REVIEW`           | правила §3.2 спеки 01                        |
| `rerunScoring`         | специалист       | `UNDER_REVIEW` → `SCORING`           | `POST …/scoring`                             |
| `approve`              | специалист       | `UNDER_REVIEW` → `APPROVED`          | `POST …/decision`                            |
| `reject`               | специалист       | `UNDER_REVIEW` → `REJECTED`          | `POST …/decision`                            |
| `sign`                 | клиент           | `APPROVED` → `CONTRACT_SIGNED`       | `POST …/sign`, только если срок не истёк     |
| `decline`              | клиент           | `APPROVED` → `CANCELLED`             | `POST …/decline`                             |
| `expireOffer`          | система          | `APPROVED` → `EXPIRED`               | таймер конвейера и проверка срока при `sign` |
| `issue`                | система          | `CONTRACT_SIGNED` → `ISSUED`         | сразу после подписания                       |
| `issueManually`        | специалист/админ | `CONTRACT_SIGNED` → `ISSUED`         | `POST …/issue` (аварийно)                    |

Переходов, которые инициирует специалист вне `UNDER_REVIEW`, не существует, кроме
аварийного `issueManually`: в остальных статусах заявку ведёт система.

Срок одобрения — 14 календарных дней от решения. Если клиент подписывает или отказывается
после `approvalExpiresAt`, сервис выполняет `expireOffer` и возвращает
`409 /errors/offer-expired`; подписание и отказ не происходят. После `CANCELLED` или
`EXPIRED` заявку нельзя вернуть в работу — нужна новая заявка. `allowedOperations` не
содержит `sign` и `decline`, если срок уже прошёл.

`sign` — единственный переход, который требует ещё и подтверждения личности (спека 01,
§3.3): `auth_time` не старше 5 минут проверяется на `start`, затем клиент вводит код из SMS,
и подтверждение действует 15 минут. На самом `sign` повторный вход не требуется. Без
действующего подтверждения — `409 /errors/identity-verification-required`. `decline`
подтверждения не требует: отказ не создаёт обязательство.

## 5. WebSocket

REST остаётся источником истины; WebSocket — только уведомление «перечитай».

| Параметр           | Значение                                                                      |
| ------------------ | ----------------------------------------------------------------------------- |
| Транспорт          | STOMP поверх WebSocket, endpoint `/ws`                                        |
| Аутентификация     | JWT в заголовке `CONNECT` (`Authorization: Bearer …`), не в URL               |
| Подписки           | `/user/queue/notifications` — личные уведомления                              |
|                    | `/topic/applications/{id}` — смена статуса открытой карточки                  |
| Отправка           | `SimpMessagingTemplate` из слушателей доменных событий                        |
| Переподключение    | экспоненциальный backoff на клиенте, интервал 1–30 с                          |
| Деградация         | при обрыве фронтенд продолжает работать через REST и перезапрашивает карточку |
| Авторизация топика | подписка на `/topic/applications/{id}` разрешена, если заявка доступна роли   |

Событие в сокет: `{ "type": "STATUS_CHANGED", "applicationId": 42, "status": "APPROVED", "at": "2026-11-10T14:30:00Z" }`.

## 6. TypeSpec: раскладка

```
api/
├── tspconfig.yaml
├── tsp/
│   ├── main.tsp              # namespace, @useAuth, подключение маршрутов
│   ├── models/
│   │   ├── common.tsp        # ProblemDetail, Page<T>, enum-ы, Money/Date
│   │   ├── application.tsp
│   │   ├── borrower.tsp
│   │   ├── scoring.tsp
│   │   ├── decision.tsp
│   │   ├── identity.tsp
│   │   ├── document.tsp
│   │   ├── notification.tsp
│   │   └── admin.tsp
│   └── routes/
│       ├── me.tsp
│       ├── applications.tsp
│       ├── documents.tsp
│       ├── contract.tsp
│       ├── dashboard.tsp
│       ├── notifications.tsp
│       └── admin.tsp
└── openapi.yaml              # сгенерировано, коммитится
```

`tspconfig.yaml`:

```yaml
emit:
  - "@typespec/openapi3"
options:
  "@typespec/openapi3":
    emitter-output-dir: "{output-dir}/.."
    openapi-versions:
      - 3.0.0
```

Команды: `npm run spec` — пересобрать `openapi.yaml`; `npm run spec:check` — упасть, если
закоммиченная спека отличается от результата компиляции.

## 7. Генерация кода

**Бэкенд** — `openapi-generator-maven-plugin` на фазе `generate-sources`:

| Параметр                | Значение                                                            |
| ----------------------- | ------------------------------------------------------------------- |
| `generatorName`         | `spring`                                                            |
| `inputSpec`             | `${project.basedir}/../api/openapi.yaml`                            |
| `interfaceOnly`         | `true`                                                              |
| `useSpringBoot4`        | `true`                                                              |
| `useTags`               | `true` (один интерфейс на группу: `ApplicationsApi`, `AdminApi`, …) |
| `openApiNullable`       | `false` (без `JsonNullable`-обёрток)                                |
| `documentationProvider` | `none` (Swagger UI читает файл спеки, а не аннотации)               |
| `apiPackage`            | `ru.vivt.creditpipeline.api`                                        |
| `modelPackage`          | `ru.vivt.creditpipeline.api.model`                                  |

Контроллеры реализуют сгенерированные интерфейсы и только валидируют/делегируют; Javadoc
пишется на интерфейсах фасадов модулей, а не на сгенерированных типах. Границы
«интерфейс — реализация» зафиксированы в
[ADR 0013](../adr/0013-interfaces-on-module-boundaries.md): интерфейс у публичного фасада
модуля и внешнего порта, конкретный класс — внутри модуля.

**Фронтенд** — `@openapitools/openapi-generator-cli` с генератором `typescript-fetch` в
`src/api/generated` (не коммитится), запускается в `predev` и `prebuild`.

**Swagger UI** — `springdoc-openapi-starter-webmvc-ui` 3.2.x, но только как UI:
`springdoc.swagger-ui.url=/openapi.yaml`.

## 8. Пример ответа

`GET /api/v1/applications/42` → `200`:

```json
{
  "id": 42,
  "number": "КЗ-2026-000042",
  "status": "UNDER_REVIEW",
  "amount": 450000.0,
  "termMonths": 36,
  "purpose": "Ремонт квартиры",
  "client": {
    "id": 7,
    "fullName": "Блинов Кирилл Дмитриевич",
    "phone": "+79001234567",
    "email": "client1@example.com",
    "passportMasked": "**** 123456"
  },
  "profile": {
    "monthlyIncome": 85000.0,
    "incomeConfirmation": "CERTIFICATE",
    "employmentType": "PERMANENT",
    "employmentStartDate": "2021-03-01",
    "existingMonthlyPayments": 12000.0
  },
  "latestScoring": {
    "score": 612,
    "pdn": 38.4,
    "monthlyPayment": 16640.12,
    "interestRate": 18.5,
    "factors": { "creditHistory": 0.8, "income": 0.75, "employment": 1.0, "other": 0.7 },
    "recommendation": "MANUAL_REVIEW",
    "createdAt": "2026-11-10T14:30:00Z",
    "createdBy": "officer1@example.com"
  },
  "decision": null,
  "contract": null,
  "documents": [],
  "history": [
    {
      "from": null,
      "to": "DRAFT",
      "event": "created",
      "changedBy": "client1@example.com",
      "changedAt": "2026-11-10T14:00:00Z"
    },
    {
      "from": "DRAFT",
      "to": "SUBMITTED",
      "event": "submit",
      "changedBy": "client1@example.com",
      "changedAt": "2026-11-10T14:05:00Z"
    }
  ],
  "allowedOperations": ["scoring", "decision"]
}
```

## 9. Решено

1. `allowedOperations` в карточке — серверный список доступных действий; фронтенд не
   дублирует таблицу переходов.
2. Access-токен 15 минут + refresh 8 часов: изменение роли в Keycloak применяется не позже
   чем через 15 минут, а не через 8 часов.
3. Шедуллер outbox: интервал 30 с, пачка до 20, `FOR UPDATE SKIP LOCKED`, шесть попыток,
   паузы 1 мин / 5 мин / 15 мин / 1 ч / 6 ч, затем `DEAD`; ручной повтор сбрасывает
   `attempts` в 0.
4. Одобрение действует 14 дней; отказ клиента — `POST …/decline` → `CANCELLED`, истечение
   срока — `expireOffer` → `EXPIRED` (таймер конвейера + проверка при `sign`). Письмо о готовом
   договоре содержит deep link на карточку `/my/applications/{id}?action=sign`, а не прямую
   ссылку на подпись.
5. Личность при подписании подтверждается step-up в Keycloak (проверка `auth_time` на
   `start`) и одноразовым кодом по SMS; подтверждение живёт 15 минут. SMS-шлюз замокан, в
   демо-профиле код приходит в ответе `start` (`debugCode`), в боевом профиле поля нет.
6. Анкета заёмщика — отдельный `PUT /applications/{id}/profile` в `DRAFT`; `submit` без неё
   возвращает `409 /errors/borrower-profile-required`. Номер заявки — `КЗ-{год}-{6 цифр}`.
7. `auth_time` проверяется только на `start`: `confirm` и `sign` опираются на живость кода и
   `valid_until`. Иначе через 5 минут после входа подтверждение на 15 минут было бы
   недостижимо.
8. Документы можно загружать только до решения (`DRAFT`…`UNDER_REVIEW`); в `APPROVED` и
   терминальных статусах — 409. Полный пакет собирается до `submit`: неполный пакет даёт
   `409 /errors/documents-required`, а не `NEEDS_DOCUMENTS` после отправки. Повторный
   `NEEDS_DOCUMENTS` возможен только по ручному запросу специалиста. Ставка не
   переопределяется в `DecisionRequest`: она следует из балла по справочнику
   `interest_rates`.
9. Замок профиля виден как `profileLockedAt` и не выводится из `documentsVerifiedAt`: это
   разные события (ADR 0022). `PUT /me/profile` при замке проверяет ФИО, дату рождения и
   паспорт и отвечает `409 /errors/profile-locked`, не записывая частичные изменения;
   телефон и почта остаются доступными.
10. Проверенность документов отдаётся вычисляемым `documentsCurrent` (проверено, не менялось
    после проверки, не старше 12 месяцев), а не только датой `documentsVerifiedAt`: после
    изменения набора `true` невозможно до новой проверки (ADR 0024).
11. Смена почты — `POST/DELETE /me/email` для клиента и публичный `POST /auth/email/confirm`
    по токену из письма; step-up проверяется на запросе, подтверждение одноразовое и живёт
    24 часа, в базе — только хеш токена (ADR 0023).
12. Распознавание паспорта — отдельный метод над документом профиля, а не часть
    `PUT /me/profile`: скан уже лежит в библиотеке, результат — подсказка, а сохранение
    остаётся явным действием клиента с подтверждением «Сверено с паспортом».
