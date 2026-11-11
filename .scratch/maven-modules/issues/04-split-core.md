# 04: Разрезать `core` на `accounts`, `clients`, `applications`

**What to build:** `core` исчезает. Появляются три бизнес-модуля с Clean-кольцами и
схемами `accounts`, `clients`, `applications`. `CreditApplication` хранит `clientId`,
карточка и реестр собираются через `clients-api`, `/me` разделяется по владельцам.

**Blocked by:** 02, 03

**Status:** resolved

## Контекст

- Решение: `docs/adr/0017-maven-modules-and-schema-per-module.md`.
- Спека: `.scratch/maven-modules/spec.md`, шаг 3.
- Это самый большой шаг; его страхуют существующие тесты и contract-first шаг 02.

## План

### accounts

- [ ] `accounts-api`: `Role`, `CurrentUser`, `CurrentUserQuery`, `UserDirectory`,
  `UserSummary`.
- [ ] `accounts-domain`: `User`, `Employee`.
- [ ] `accounts-usecase`: `CurrentUserService`, `GetCurrentUser`.
- [ ] `accounts-adapter-security`: `JwtCurrentUserProvider`; `Roles.highest` на строках.
- [ ] `accounts-adapter-persistence`: `users`, `employees` в схеме `accounts`.
- [ ] `accounts-adapter-web`: `MeController` (GET `/me`), композиция с `clients-api`.

### clients

- [ ] `clients-api`: `ClientProfile`, `ClientDirectory`, `ProfileRequiredException`.
- [ ] `clients-domain`: `Client` с `userId`, `PassportMasker`.
- [ ] `clients-usecase`: `UpdateMyProfile`, `ClientDirectoryService`.
- [ ] `clients-adapter-web`: `ClientProfileController` (PUT `/me/profile`).
- [ ] `clients-adapter-persistence`: `clients` в схеме `clients`.

### applications

- [ ] `applications-domain`: `CreditApplication` с `clientId`, `BorrowerProfile`,
  `StatusHistory`, `ApplicationStatus`, `ApplicationTransitions`.
- [ ] `applications-usecase`: сценарии, порты, `ApplicationAccessService`,
  `ApplicationDocumentFlow`; вызовы `CurrentUserQuery` и `ClientDirectory`.
- [ ] `applications-adapter-web`: `ApplicationsController`.
- [ ] `applications-adapter-persistence`: `credit_applications`, `borrower_profiles`,
  `application_status_history` в схеме `applications`.
- [ ] `CreditApplicationEntity.client` → `clientId`; `ClientEntity.user` → `userId`;
  `ApplicationStatusHistoryEntity.changedBy` → `changedByUserId` + `changedByEmail`.
- [ ] Реестр использует `ClientDirectory.findAllByIds`; карточка —
  `ClientDirectory.findById`.

### Контракт и миграции

- [ ] TypeSpec: `MeApi` (GET) и `ClientProfileApi` (PUT); URL-ы и DTO не меняются.
- [ ] `frontend/src/api/client.ts`: `ClientProfileApi` вместо `meUpdateMyProfile` у
  `MeApi`.
- [ ] `V1000__accounts_schema.sql`, `V2000__clients_schema.sql`,
  `V3000__applications_schema.sql`; `V1__schema.sql` удаляется.
- [ ] Убрать cross-schema FK: `clients.user_id` без FK на `accounts.users`,
  `credit_applications.client_id` без FK на `clients.clients`,
  `application_status_history.changed_by_user_id` без FK на `accounts.users`.
  Внутри `applications` FK `borrower_profiles`/`application_status_history` →
  `credit_applications` остаются.
- [ ] `app/src/main/resources/application.yml`: Flyway locations для новых схем.
- [ ] `ApiExceptionHandler` знает ошибки `accounts`/`clients`/`applications`.
- [ ] `SubmitApplicationServiceTest` и фикстуры обновлены.

## Критерии приёмки

- `core` отсутствует; `accounts`, `clients`, `applications` — отдельные Maven-модули.
- `CreditApplication` не содержит `Client`.
- `GET /me` и `PUT /me/profile` работают по прежним URL.
- Все таблицы лежат в своих схемах; cross-schema FK нет.
- Все тесты зелёные; фронтенд собирается.

## Комментарии

- 2026-11-12: реализовано, влито merge-коммитом `568a7bb`. `core` удалён; `accounts`, `clients`,
  `applications` — отдельные Maven-модули. `ApplicationTransitions` работает со строковой ролью
  (решение D3), `V1` заменён на `V1000`/`V2000`/`V3000`, будущие таблицы удалены (D4), тег
  `Me` разделён на `Me`/`ClientProfile`, фронтенд обновлён.
