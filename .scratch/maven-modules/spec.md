# Maven-модули, Clean Architecture и schema-per-module

## Зачем

Сейчас `backend` — один Maven-модуль `credit-pipeline`, а бизнес-модули (`core`,
`documents`, `notification`, `scoring`, `decision`, `audit`) — пакеты внутри него.
`core` уже переведён на Clean/Hex (ADR 0015), но:

- `core` — архитектурное имя, а не бизнес-возможность;
- границу модуля можно нарушить импортом, Maven этого не видит;
- Spring Modulith проверяет пакеты только тестом;
- все таблицы лежат в одной схеме `public`, владение ими не выражено.

Цель: бизнес-модуль — реальный Maven-модуль, слой — реальный JAR, каждая бизнес-возможность
владеет своей схемой БД. Решение и обоснование — ADR
[0017](../../docs/adr/0017-maven-modules-and-schema-per-module.md).

## Область

- Backend: структура Maven, пакеты, миграции, тесты, Docker/скрипты.
- Frontend: только обновление сгенерированного клиента после разделения `/me`.
- Внешний REST-контракт по URL и DTO не меняется.
- Новые бизнес-функции не добавляются.

## Целевое дерево

```
backend/
├── pom.xml                         aggregator + parent
├── app/                            Spring Boot, security, ApiExceptionHandler, Flyway, main
├── contract/                       сгенерированный OpenAPI (ru.vivt.creditpipeline.api)
├── shared-kernel/                  Money, FieldValidationException
└── modules/
    ├── accounts/
    │   ├── accounts-api/           Role, CurrentUser, CurrentUserQuery, UserDirectory
    │   ├── accounts-domain/        User, Employee
    │   ├── accounts-usecase/       CurrentUserService, GetCurrentUser
    │   ├── accounts-adapter-web/   MeController (GET /me)
    │   ├── accounts-adapter-security/ JwtCurrentUserProvider
    │   └── accounts-adapter-persistence/ users, employees
    ├── clients/
    │   ├── clients-api/            ClientProfile, ClientDirectory, ProfileRequiredException
    │   ├── clients-domain/         Client, PassportMasker
    │   ├── clients-usecase/        UpdateMyProfile, ClientDirectoryService
    │   ├── clients-adapter-web/    ClientProfileController (PUT /me/profile)
    │   └── clients-adapter-persistence/ clients
    ├── applications/
    │   ├── applications-api/       события, ApplicationDocumentsView, ApplicationDocumentFlow,
    │   │                           DocumentSummary, ошибки
    │   ├── applications-domain/    CreditApplication, BorrowerProfile, StatusHistory,
    │   │                           ApplicationStatus, ApplicationTransitions
    │   ├── applications-usecase/   сценарии и порты
    │   ├── applications-adapter-web/ ApplicationsController
    │   └── applications-adapter-persistence/ credit_applications, borrower_profiles,
    │                                           application_status_history
    ├── documents/
    │   ├── documents-api/          ошибки документов, DocumentLimits
    │   ├── documents-domain/       DocumentType, Document, DocumentPackagePolicy
    │   ├── documents-usecase/      UploadDocument, GetDocument, DeleteDocument,
    │   │                           DocumentsForCard, CheckDocumentPackage
    │   ├── documents-adapter-web/  DocumentsController
    │   ├── documents-adapter-persistence/ application_documents
    │   ├── documents-adapter-storage/ MinioDocumentStorage
    │   └── documents-adapter-event/ DocumentPackageListener
    └── notifications/
        ├── notifications-domain/   Notification, NotificationType
        ├── notifications-usecase/  CreateNotification, ListNotifications
        ├── notifications-adapter-persistence/ notifications, notification_deliveries
        └── notifications-adapter-event/ DocumentsRequestedListener
```

Позже: `scoring`, `decision`, `audit`, `identity-verification`. Их каркас создаётся, когда
появляется первый сценарий, а не заранее.

## Шаблон бизнес-модуля

### POM-родитель

`backend/pom.xml` — одновременно агрегатор и родитель. Он наследует
`spring-boot-starter-parent` 4.1.2, держит версии, плагины и `<modules>`.

```xml
<project>
  <modelVersion>4.0.0</modelVersion>
  <parent>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-parent</artifactId>
    <version>4.1.2</version>
    <relativePath/>
  </parent>

  <groupId>ru.vivt.creditpipeline</groupId>
  <artifactId>credit-pipeline</artifactId>
  <version>1.0.0-SNAPSHOT</version>
  <packaging>pom</packaging>

  <modules>
    <module>shared-kernel</module>
    <module>contract</module>
    <module>app</module>
    <!-- бизнес-модули добавляются по мере миграции -->
  </modules>
</project>
```

Дочерний модуль:

```xml
<parent>
  <groupId>ru.vivt.creditpipeline</groupId>
  <artifactId>credit-pipeline</artifactId>
  <version>1.0.0-SNAPSHOT</version>
  <relativePath>../../../pom.xml</relativePath>
</parent>
<artifactId>applications-domain</artifactId>
```

Для `backend/app` и `backend/contract` относительный путь — `../pom.xml`.

### Матрица зависимостей

| Модуль | Зависит от | Технологии |
|---|---|---|
| `<m>-api` | только JDK | — |
| `<m>-domain` | JDK, `shared-kernel` | — |
| `<m>-usecase` | `<m>-domain`, `<m>-api`, нужные `*-api`, `shared-kernel` | `spring-context`, `spring-tx` |
| `<m>-adapter-web` | `<m>-usecase`, `<m>-api`, `contract` | `spring-web`, MapStruct |
| `<m>-adapter-persistence` | `<m>-usecase`, `<m>-domain` | Spring Data JPA, PostgreSQL, MapStruct |
| `<m>-adapter-event` | `<m>-usecase`, `<m>-domain`, `applications-api` | `spring-context` |
| `<m>-adapter-storage` | `<m>-usecase`, `<m>-api` | MinIO |
| `<m>-adapter-security` | `<m>-usecase`, `<m>-api` | Spring Security OAuth2 |
| `app` | все адаптеры, `contract`, `shared-kernel` | Spring Boot |
| `contract` | Spring Web, validation, Swagger annotations | OpenAPI generator |
| `shared-kernel` | только JDK | — |

Конкретные межмодульные зависимости:

```
accounts-usecase     → accounts-domain, accounts-api, shared-kernel
accounts-adapter-web → accounts-usecase, clients-api, contract
clients-usecase      → clients-domain, clients-api, accounts-api
clients-adapter-web  → clients-usecase, clients-api, accounts-api, contract
applications-usecase → applications-domain, applications-api, accounts-api, clients-api
applications-adapter-web → applications-usecase, applications-api, clients-api, contract
documents-usecase    → documents-domain, documents-api, applications-api
documents-adapter-event → documents-usecase, documents-domain, applications-api
notifications-adapter-event → notifications-usecase, notifications-domain, applications-api
```

`accounts-usecase` **не** зависит от `clients-api`: `GET /me` композируется в
`accounts-adapter-web`, который вызывает `GetCurrentUser` и `ClientDirectory`. Это
разрывает возможный цикл «accounts ↔ clients».

### Правила пакетов

```
ru.vivt.creditpipeline.<module>.api
ru.vivt.creditpipeline.<module>.api.model
ru.vivt.creditpipeline.<module>.api.port
ru.vivt.creditpipeline.<module>.api.event
ru.vivt.creditpipeline.<module>.api.error
ru.vivt.creditpipeline.<module>.domain.model
ru.vivt.creditpipeline.<module>.domain.service
ru.vivt.creditpipeline.<module>.usecase.port.in
ru.vivt.creditpipeline.<module>.usecase.port.out
ru.vivt.creditpipeline.<module>.usecase.command
ru.vivt.creditpipeline.<module>.usecase.query
ru.vivt.creditpipeline.<module>.usecase.result
ru.vivt.creditpipeline.<module>.usecase.service
ru.vivt.creditpipeline.<module>.usecase.validation
ru.vivt.creditpipeline.<module>.adapter.web
ru.vivt.creditpipeline.<module>.adapter.web.mapper
ru.vivt.creditpipeline.<module>.adapter.persistence
ru.vivt.creditpipeline.<module>.adapter.persistence.entity
ru.vivt.creditpipeline.<module>.adapter.persistence.repository
ru.vivt.creditpipeline.<module>.adapter.persistence.mapper
ru.vivt.creditpipeline.<module>.adapter.event
ru.vivt.creditpipeline.<module>.adapter.storage
ru.vivt.creditpipeline.<module>.adapter.storage.config
ru.vivt.creditpipeline.<module>.adapter.security
```

Внутри адаптеров реализации портов остаются в корне адаптера, а технические классы
группируются: JPA-сущности — `entity`, Spring Data-репозитории — `repository`,
MapStruct-мапперы — `mapper`, `@ConfigurationProperties` — `config`.

- `api` — листовой: без Spring, JPA и `ru.vivt.creditpipeline.api.model`.
- `domain` — только JDK и `shared-kernel`.
- `usecase` — без `jakarta.persistence`, `org.springframework.data`, `Specification`,
  `Pageable`, `Sort`.
- `adapter` — без соседних адаптеров.

## Схемы БД и миграции

| Модуль | Схема | Диапазон версий | Первая миграция |
|---|---|---|---|
| `accounts` | `accounts` | 1000–1999 | `V1000__accounts_schema.sql` |
| `clients` | `clients` | 2000–2999 | `V2000__clients_schema.sql` |
| `applications` | `applications` | 3000–3999 | `V3000__applications_schema.sql` |
| `documents` | `documents` | 4000–4999 | `V4000__documents_schema.sql` |
| `notifications` | `notifications` | 5000–5999 | `V5000__notifications_schema.sql` |
| `scoring` (позже) | `scoring` | 6000–6999 | `V6000__scoring_schema.sql` |
| `decision` (позже) | `decision` | 7000–7999 | `V7000__decision_schema.sql` |
| `audit` (позже) | `audit` | 8000–8999 | `V8000__audit_schema.sql` |
| `identity-verification` (позже) | `identity_verification` | 9000–9999 | `V9000__identity_verification_schema.sql` |

Правила:

- миграции лежат в `<module>-adapter-persistence/src/main/resources/db/migration/<module>/`;
- первая миграция модуля делает `CREATE SCHEMA IF NOT EXISTS <schema>;`;
- таблицы создаются с явной схемой: `CREATE TABLE accounts.users (...)`;
- `public` — только `flyway_schema_history`;
- между схемами нет внешних ключей; ссылки — `BIGINT` без FK, проверяются сервисами;
- `application_status_history` хранит `changed_by_user_id BIGINT` и
  `changed_by_email VARCHAR(255)` как снимок, без FK на `accounts.users`;
- существующая `V1__schema.sql` заменяется набором модульных миграций; локальную и тестовую
  БД нужно пересоздать, миграции несовместимы по checksum.

`app/src/main/resources/application.yml`:

```yaml
spring:
  flyway:
    locations:
      - classpath:db/migration/accounts
      - classpath:db/migration/clients
      - classpath:db/migration/applications
      - classpath:db/migration/documents
      - classpath:db/migration/notifications
```

## Межмодульные контракты

### accounts-api

```java
public enum Role { CLIENT, OFFICER, ADMIN }

public record CurrentUser(Long id, String email, Role role) {}

public record UserSummary(Long id, String email) {}

public interface CurrentUserQuery {
    CurrentUser requireCurrentUser();
}

public interface UserDirectory {
    Optional<UserSummary> findById(Long id);
    Map<Long, UserSummary> findAllByIds(Collection<Long> ids);
}
```

`Role` живёт в `accounts-api`, а не в `accounts-domain`: домену учётной записи роль не
нужна, а use case и security-адаптер используют её как published language. `Roles.highest`
переписывается на строках и больше не зависит от сгенерированного `Role`.

### clients-api

```java
public record ClientProfile(
        Long id,
        Long userId,
        String email,
        String lastName,
        String firstName,
        String middleName,
        LocalDate birthDate,
        String phone,
        String passportSeries,
        String passportNumber,
        String passportMasked,
        OffsetDateTime documentsVerifiedAt) {

    public String fullName() {
        // та же логика, что в Client.fullName()
    }
}

public interface ClientDirectory {
    Optional<ClientProfile> findByUserId(Long userId);
    Optional<ClientProfile> findById(Long clientId);
    Map<Long, ClientProfile> findAllByIds(Collection<Long> clientIds);
    Optional<Long> findClientIdByUserId(Long userId);
}
```

`ClientDirectoryService` в `clients-usecase` реализует порт, обогащая профиль email через
`accounts-api.UserDirectory` и вычисляя `passportMasked` через `PassportMasker`.
Сырые паспортные поля нужны `GET /me` (клиент редактирует свой профиль), а
`passportMasked` — карточке и реестру заявок. Граница модуля не является границей
безопасности: web-адаптер сам решает, какие поля отдавать наружу.

### applications-api

```java
public record ApplicationSubmittedEvent(long applicationId) {}

public record DocumentsRequestedEvent(
        long applicationId, long userId, String applicationNumber, List<String> documentTypes) {}

public record DocumentSummary(
        long id, String docType, String fileName, String mimeType,
        long sizeBytes, OffsetDateTime uploadedAt, String downloadUrl,
        OffsetDateTime downloadUrlExpiresAt) {}

public interface ApplicationDocumentsView {
    List<DocumentSummary> list(long applicationId);
}

public interface ApplicationDocumentFlow {
    long requireUploadAllowed(long applicationId);
    void requireDeleteAllowed(long applicationId);
    void requireVisible(long applicationId);
    void startDocumentCheck(long applicationId);
    void finishDocumentCheck(long applicationId, List<String> missingTypes);
    void documentUploaded(long applicationId, boolean packageComplete);
}
```

`ApplicationStatus` остаётся в `applications-domain`: другим модулям он пока не нужен.
Когда `scoring`/`decision` попросят статус, в `applications-api` появится плоская
read-модель, а не доменный enum.

## Что меняется в коде

### applications

- `CreditApplication(Long id, String number, Long clientId, ...)` вместо `Client client`.
- `CreditApplicationEntity` — `@Column(name = "client_id") Long clientId`, без
  `@ManyToOne ClientEntity`.
- `ApplicationCard` — `CreditApplication` + `ClientProfile` + `BorrowerProfile` +
  `DocumentSummary` + `StatusHistory` + `allowedOperations`.
- `ListApplicationsService` — пакетный `ClientDirectory.findAllByIds`; строка реестра
  содержит `clientName`. Фильтр `ApplicationSearchCriteria` использует `clientId`,
  который резолвится из `userId` через `ClientDirectory.findClientIdByUserId`.
- `ApplicationAccessService` — `application.clientId()` сравнивается с
  `ClientDirectory.findClientIdByUserId(account.id())`.
- `CreateApplicationService` и `SubmitApplicationService` — проверка профиля через
  `ClientDirectory.findByUserId`.
- `StatusHistory` получает `changedByUserId`; `StatusHistoryPersistenceAdapter` хранит
  `changedByUserId` + `changedByEmail` вместо `UserEntity`.
- `SequenceApplicationNumberGenerator` — `select nextval('applications.credit_application_number_seq')`.

### clients

- `Client(Long id, Long userId, ...)` вместо `User user`.
- `ClientEntity` — `@Column(name = "user_id") Long userId`, без `@ManyToOne UserEntity`.
- `UpdateMyProfileService` получает `CurrentUser` через `CurrentUserQuery`.
- `ClientDirectoryService` реализует `clients-api.ClientDirectory`.
- `PassportMasker` переезжает в `clients-domain`.

### accounts

- `GetCurrentUserService` возвращает `CurrentUser` + `Employee`; профиль клиента в `MeDto`
  добавляет `accounts-adapter-web` через `clients-api`.
- `CurrentUserService` реализует `CurrentUserQuery`.
- `UserPersistenceAdapter.insertIfAbsent` и другие нативные запросы используют
  `accounts.users`.
- `JwtCurrentUserProvider` реализует порт `CurrentUserProvider`; роль мапится в
  `accounts-api.Role`.
- `Roles.highest` переезжает в `accounts-api` и работает со строками, без сгенерированного
  `Role`.
- `employees` остаётся в схеме `accounts`: сотрудник — это staff-учётка, а не отдельный
  контекст.

### documents

- `DocumentType` и `Document` — доменные типы; сгенерированный `DocumentType` мапится
  только в web-адаптере.
- `DocumentService` разделяется на `UploadDocument`, `GetDocument`, `DeleteDocument`;
  `DocumentsForCard` реализует `ApplicationDocumentsView`, `CheckDocumentPackage`
  запускает автопроверку и двигает заявку через `ApplicationDocumentFlow`.
- `ApplicationDocumentEntity` — `@Table(schema = "documents", name = "application_documents")`.
- `DocumentPackageListener` — тонкий `documents-adapter-event`, вызывает
  `CheckDocumentPackage`.

### notifications

- `NotificationType` — доменный enum; сгенерированный тип мапится в web-адаптере.
- `NotificationEntity` — `@Table(schema = "notifications", name = "notifications")`.
- `DocumentsRequestedListener` — `notifications-adapter-event`.
- `notifications-api` появится, когда модуль начнёт публиковать собственные события.

### app

- `ApiExceptionHandler` обрабатывает ошибки из `shared-kernel`, `applications-api`,
  `clients-api`, `documents-api`.
- `SecurityConfiguration` использует `accounts-api.Role` и `Roles.highest`.
- `JwtIssuerValidator`, `SecurityProperties`, `TimeConfiguration`, `ApiProblems`,
  `ApiSecurityHandlers` остаются в `app`.
- `application.yml`, `db/migration` locations, статический OpenAPI — в `app`.

## План миграции

### Шаг 0. Каркас сборки

- [ ] `backend/pom.xml` — aggregator + parent, `<packaging>pom</packaging>`.
- [ ] `backend/src` переезжает в `backend/app/src`; поведение не меняется.
- [ ] `backend/contract` — OpenAPI generator, пакет `ru.vivt.creditpipeline.api`.
- [ ] `backend/shared-kernel` — `Money`, `FieldValidationException`.
- [ ] Удалить Spring Modulith: `@ApplicationModule`, `@NamedInterface`, `ModularityTest`,
  зависимости `spring-modulith-*`.
- [ ] Обновить `Dockerfile`, `mise.toml`, `scripts/test-backend.sh` под агрегатор.
- [ ] `./scripts/check.sh` зелёный.

### Шаг 1. Контракты `applications-api`

- [ ] Создать `modules/applications/applications-api`.
- [ ] Перенести `ApplicationSubmittedEvent`, `DocumentsRequestedEvent`, `DocumentSummary`,
  `ApplicationDocumentsView`, `ApplicationDocumentFlow` из `core.api`.
- [ ] Перенести `ApplicationNotFoundException`, `InvalidStatusTransitionException`,
  `BorrowerProfileRequiredException` из `core.error`.
- [ ] Старый `core` и `documents`/`notification` временно зависят от `applications-api`.
- [ ] Тесты зелёные.

### Шаг 2. `documents` как эталонный модуль

- [ ] Создать `documents-api`, `-domain`, `-usecase`, `-adapter-web`,
  `-adapter-persistence`, `-adapter-storage`, `-adapter-event`.
- [ ] `DocumentType`/`Document`/`DocumentPackagePolicy` — в домене; generated DTO только
  в web-адаптере.
- [ ] `ApplicationDocumentEntity` — схема `documents`.
- [ ] `V4000__documents_schema.sql`; `application_documents` удаляется из `V1`.
- [ ] Тесты `DocumentApiTest`, `DocumentFileValidatorTest`, `DocumentPackagePolicyTest`
  зелёные.

### Шаг 3. Разрез `core`

- [ ] `accounts-api`/`-domain`/`-usecase`/`-adapter-web`/`-adapter-security`/`-adapter-persistence`.
- [ ] `clients-api`/`-domain`/`-usecase`/`-adapter-web`/`-adapter-persistence`.
- [ ] `applications-domain`/`-usecase`/`-adapter-web`/`-adapter-persistence`.
- [ ] `CreditApplication.client` → `clientId`; карточка и реестр через `clients-api`.
- [ ] `ClientEntity.user` → `userId`; `CreditApplicationEntity.client` → `clientId`;
  `ApplicationStatusHistoryEntity.changedBy` → id + email snapshot.
- [ ] Разделить TypeSpec-тег `Me` на `MeApi` и `ClientProfileApi`; обновить
  `frontend/src/api/client.ts`.
- [ ] Разбить `V1__schema.sql` на `V1000`, `V2000`, `V3000`.
- [ ] Обновить фикстуры и `SubmitApplicationServiceTest`.
- [ ] Тесты зелёные.

### Шаг 4. `notifications`

- [ ] `notifications-domain`/`-usecase`/`-adapter-persistence`/`-adapter-event`.
- [ ] `NotificationType` — доменный enum; схема `notifications`.
- [ ] `V5000__notifications_schema.sql`; таблицы уведомлений удаляются из `V1`.
- [ ] Тесты зелёные.

### Шаг 5. Документация и финальные проверки

- [ ] README: раздел архитектуры, команды сборки, дерево модулей.
- [ ] `docs/spec/02-data.md`: схемы и владельцы таблиц.
- [ ] `docs/spec/05-diagrams.md`: компонентная диаграмма и диаграмма пакетов.
- [ ] ArchUnit-правила: `domain` без Spring/JPA/DTO, `usecase` без адаптеров и Spring Data,
  адаптеры не знают друг о друге, `api` без сгенерированных DTO.
- [ ] `./scripts/check.sh`, `npm --prefix frontend run build`, `./run.sh up`.
- [ ] ADR 0017 согласован со старыми ADR; старые помечены как заменённые.

### Шаг 6. Раскладка внутри сабмодулей

- [ ] В `*-api` публичные модели и enum-ы — в `api.model`, порты — в `api.port`, исключения —
  в `api.error`, события — в `api.event`.
- [ ] JPA-сущности, Spring Data-репозитории и MapStruct-мапперы разложены по `entity`,
  `repository`, `mapper` внутри `adapter.persistence`.
- [ ] Web-мапперы — в `adapter.web.mapper`; реализации портов и генератор остаются в корне
  адаптера.
- [ ] `DocumentStorageProperties` — в `adapter.storage.config`.
- [ ] Валидаторы usecase — в `usecase.validation` во всех модулях.
- [ ] ArchUnit-правила и фикстуры обновлены под новые пакеты; тесты зелёные.

## Критерии приёмки

- `./backend/mvnw -f backend/pom.xml verify` собирает все модули.
- Maven-реактор не содержит циклов; ни один модуль не зависит от чужого
  `domain`/`usecase`/`adapter`.
- `domain` не импортирует Spring, JPA и `ru.vivt.creditpipeline.api.model`.
- `usecase` не импортирует `jakarta.persistence`, `org.springframework.data`,
  `Specification`, `Pageable`, `Sort`.
- `api` не импортирует Spring, JPA, сгенерированные DTO и свои `domain`/`usecase`.
- Каждая таблица создаётся миграцией своего модуля в его схеме; cross-schema FK нет.
- `CreditApplication` не содержит `Client`; карточка и реестр получают клиента через
  `clients-api`.
- `GET /me` и `PUT /me/profile` работают по прежним URL; фронтенд собирается.
- Все существующие сценарии проходят; `DocumentApiTest` использует schema-qualified SQL.
- `./run.sh up` поднимает стенд, backend видит схемы и применяет миграции.
- Внутри адаптеров нет плоского пакета: сущности, репозитории и мапперы лежат в своих
  подпакетах; usecase-валидаторы — в `usecase.validation`.

## Риски

- **Разрез `core` — самый большой шаг.** Страхуют 77 тестов, поэтапные коммиты и
  contract-first шаг 1.
- **Flyway checksum.** Старая `V1` меняется; локальную БД нужно пересоздать
  (`./run.sh down -v && ./run.sh up`).
- **MapStruct и record-модели.** После изменения `CreditApplication`/`Client` нужно
  проверить сгенерированные мапперы и `unmappedTargetPolicy = ERROR`.
- **N+1 в реестре.** Обязательны batch-порты `findAllByIds`.
- **Транзакции через модули.** Синхронные вызовы `clients-api`/`accounts-api` идут в
  транзакции сценария; ленивую загрузку JPA через границу модуля не тащим.
- **Сгенерированный клиент фронтенда.** После разделения `/me` меняется имя API-класса;
  правится `frontend/src/api/client.ts`.
- **Docker-кэш.** Multi-module build требует копировать все POM-ы до `dependency:go-offline`.

## Комментарии

- Решение принято в сессии grilling 11.11.2026:
  - Q2 (раунд 1) = C — разрезать `core` на `accounts`, `clients`, `applications`;
  - Q2 (раунд 2) = A — schema-per-module без cross-schema FK;
  - Q4 (раунд 1) = Clean-словарь без hex-имён `in`/`out`;
  - Q4 (раунд 2) = `@Service`/`@Transactional` в usecase остаются осознанным компромиссом.
- 2026-11-12: спека реализована в ветке `feat/maven-modules` (тикеты 01–07 закрыты,
  merge-коммиты `94a07c8`…`34be16f`). Code review и фиксы — `68b330d`; итоговая проверка:
  `./scripts/check.sh` и `npm --prefix frontend run build` зелёные, `./run.sh up` поднимает
  стенд, миграции `1000`–`5000` применяются во всех пяти схемах.
