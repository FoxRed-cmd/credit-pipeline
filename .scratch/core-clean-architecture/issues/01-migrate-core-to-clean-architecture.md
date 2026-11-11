# 01: Перевести `core` на полную Clean/Hex-архитектуру

**What to build:** модуль `core` переезжает из `api / error / internal` в полную
раскладку `domain / application / adapter`, сохраняя внешний REST-контракт и поведение.
Один сценарий — один use case, домен не знает про Spring/JPA/DTO, persistence и web
общаются с приложением только через порты.

**Blocked by:** —

**Status:** ready-for-agent

## Контекст

- Решение: `docs/adr/0015-clean-architecture-for-core.md`.
- Прототип: ветка `prototype/hexagonal-core`, коммит `bffacce`.
  В worktree: `/home/kirill/.local/share/opencode/worktree/98e1a5/hexagonal-prototype`.
- Разбор цены и выигрыша: `docs/prototype-hexagonal-core.md` в ветке прототипа.
- Прототип уже проходит все 60 тестов, но в нём для скорости один
  `CreditApplicationService` на шесть методов. В этой задаче сценарии разделяются.
- Основная ветка на момент постановки: `437b184`.

## Целевая раскладка

```
core/
├── api/                         Roles; при необходимости — публичные фасады модуля
├── error/                       доменные исключения
├── domain/
│   ├── model/                   Role, ApplicationStatus, ApplicationEvent,
│   │                            EmploymentType, IncomeConfirmation, User, Client,
│   │                            Employee, CreditApplication, BorrowerProfile,
│   │                            StatusHistory, PassportMasker
│   └── service/                 ApplicationTransitions
├── application/
│   ├── port/in/                 по интерфейсу на сценарий
│   ├── port/out/                UserRepository, ClientRepository, EmployeeRepository,
│   │                            CreditApplicationRepository, BorrowerProfileRepository,
│   │                            StatusHistoryRepository, ApplicationNumberGenerator,
│   │                            CurrentUserProvider
│   ├── command/                 CreateApplicationCommand, UpdateApplicationCommand,
│   │                            UpsertBorrowerProfileCommand, UpdateClientProfileCommand
│   ├── query/                   ListApplicationsQuery, ApplicationSearchCriteria, SortOrder
│   ├── result/                  CurrentUser, AuthenticatedUser, MeView, ApplicationPage,
│   │                            ApplicationCard
│   ├── service/                 реализации use case + CurrentUserService
│   └── validation/              ApplicationRequestValidator, BorrowerProfileRequestValidator,
│                                ProfileRequestValidator
└── adapter/
    ├── in/web/                  ApplicationsController, MeController, ApplicationsWebMapper
    ├── in/security/             JwtCurrentUserProvider
    └── out/persistence/         entity/, repository/, mapper/, adapter/
```

## План работ

### 1. Взять прототип за основу

- [x] Создать рабочую ветку от `main`, например `feat/core-clean-architecture`.
- [x] Перенести изменения из `prototype/hexagonal-core` в рабочую ветку
      (`git diff main...prototype/hexagonal-core` или cherry-pick коммита `bffacce`).
- [x] Убедиться, что после переноса собирается и проходят все 60 тестов.
- [x] Дальше менять прототипный код, а не писать с нуля.

### 2. Разделить use case

- [x] Вместо одного `CreditApplicationService` сделать отдельные входные порты и реализации:
  - [x] `CreateApplicationUseCase` / `CreateApplicationService`
  - [x] `ListApplicationsUseCase` / `ListApplicationsService`
  - [x] `GetApplicationCardUseCase` / `GetApplicationCardService`
  - [x] `UpdateApplicationUseCase` / `UpdateApplicationService`
  - [x] `UpsertBorrowerProfileUseCase` / `UpsertBorrowerProfileService`
  - [x] `SubmitApplicationUseCase` / `SubmitApplicationService`
  - [x] `GetCurrentUserUseCase` / `GetCurrentUserService`
  - [x] `UpdateMyProfileUseCase` / `UpdateMyProfileService`
- [x] Общий шаг «лениво создать `users` и вернуть текущего» вынести в
      `application/service/CurrentUserService`; сценарии используют его, web — нет.
- [x] Контроллеры зависят от нужных входных портов, а не от одного фасада.

### 3. Довести домен и порты

- [x] В `domain/model` и `domain/service` не должно быть импортов
      `org.springframework.*`, `jakarta.persistence.*`, `ru.vivt.creditpipeline.api.model.*`.
- [x] В `application` не должно быть `Specification`, `Pageable`, `Sort`,
      `org.springframework.data.*`, `jakarta.persistence.*`.
- [x] Фильтрация реестра (`scope`, `status`, `DRAFT`, роль) строится в
      persistence-адаптере по `ApplicationSearchCriteria`.
- [x] Сортировка приходит в адаптер как `SortOrder`, а не как строка.
- [x] `StatusHistory` хранит email автора, а не JPA-сущность пользователя.
- [x] `@Service`/`@Transactional` на application-сервисах остаются — это записанный
      компромисс ADR 0015.

### 4. Маппинг

- [x] Persistence: `entity → domain` через MapStruct, `unmappedTargetPolicy = ERROR`.
- [x] Web: `domain → DTO`, `request DTO → command` через MapStruct.
- [x] Проверить сгенерированные реализации в `target/generated-sources/annotations`.
- [x] Не тащить `CreditApplicationEntity` в web-адаптер.

### 5. Правила и тесты

- [x] Добавить ArchUnit-правила:
  - [x] `domain` не зависит от `application`, `adapter`, Spring, JPA, сгенерированного API;
  - [x] `application` не зависит от `adapter`;
  - [x] `adapter.in.web` не зависит от `adapter.out.persistence`;
  - [x] `adapter.out.persistence` не зависит от `adapter.in.web`.
- [x] Сохранить существующие 60 тестов зелёными без правок сценариев.
- [x] Добавить минимум один unit-тест use case на фейковых портах без Spring —
      например, `SubmitApplicationServiceTest`: нет анкеты → `BorrowerProfileRequiredException`,
      есть анкета → `DRAFT → SUBMITTED` и запись истории.
- [x] Прогнать:
      `./scripts/test-backend.sh -B test`
      `npm run lint`
      `cd frontend && npm run build` (если менялись только backend — достаточно lint).

### 6. Документация

- [x] Обновить `core/package-info.java` под новую раскладку.
- [x] Проверить, что ADR 0013, 0014 и 0015 не противоречат друг другу.
- [x] Если на диаграммах ПЗ есть структура пакетов — обновить после реализации.

## Критерии приёмки

- [x] `core` содержит только `api/`, `error/`, `domain/`, `application/`, `adapter/`
      и `package-info.java`.
- [x] `grep -r "org.springframework\\|jakarta.persistence\\|ru.vivt.creditpipeline.api.model" core/domain` пуст.
- [x] В `application` нет `Specification`, `Pageable`, `Sort`, `org.springframework.data`.
- [x] Все 60 существующих тестов проходят.
- [x] Новые ArchUnit-правила проходят и падают на фикстурах-нарушителях.
- [x] REST-ответы не изменились: `ApplicationApiTest`, `ApplicationLifecycleApiTest`,
      `MeApiTest`, `ApiSurfaceTest` зелёные.
- [x] `ModularityTest` подтверждает, что соседи видят только `core.api` и `core.error`.
- [x] Ветка прототипа не влита в основную как есть: use case разделены, код приведён
      к правилам выше.

## Подводные камни

- MapStruct и record-модели: `with...`-методы могут восприниматься как свойства —
  в прототипе из-за этого пришлось убрать `User.withEmail`.
- JPA lazy: маппинг `entity → domain` должен идти внутри транзакции, иначе
  `LazyInitializationException` на `client.user`.
- `insertIfAbsent` использует нативный `ON CONFLICT` и очищает persistence context;
  после него нужен повторный `findByKeycloakId`.
- `changedBy` в истории может быть `null` — маппер должен это переживать.
- Нельзя возвращать домен напрямую в контроллер: только через web-маппер в DTO.

## Комментарии

- Реализовано в ветке `feat/core-clean-architecture`:
  - `af8e1cc` — прототип перенесён с `prototype/hexagonal-core` без изменений;
  - `98977a5` — один `CreditApplicationService` разделён на шесть сценариев заявки,
    `MeService` — на два сценария «кто я», добавлен `CurrentUserService`, ArchUnit-правила
    и unit-тест `SubmitApplicationServiceTest`;
  - `4671076` — правки по ревью: `SortOrder` доходит до адаптера, `excludeDraft` работает,
    домен больше не зависит от `core.error`, MapStruct приведён к ADR 0008.
- `./scripts/test-backend.sh -B test` — 77 тестов зелёные (60 исходных + 17 новых).
- `npm run lint` — чисто.
