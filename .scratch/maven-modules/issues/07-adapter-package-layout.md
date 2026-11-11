# 07: Разложить классы внутри сабмодулей по пакетам

**What to build:** внутри `*-api`, `*-adapter-persistence` и `*-adapter-web` классы перестают
лежать плоским списком. Публичные модели и порты, сущности, Spring Data-репозитории,
MapStruct-мапперы, реализации портов и технические настройки получают собственные пакеты.
Поведение, REST-контракт и Maven-границы не меняются.

**Blocked by:** 06

**Status:** resolved

## Контекст

- Спека: `.scratch/maven-modules/spec.md`, шаг 6.
- Сейчас, например,
  `backend/modules/applications/applications-adapter-persistence/src/main/java/ru/vivt/creditpipeline/applications/adapter/persistence/`
  содержит в одном пакете `CreditApplicationEntity`, `CreditApplicationJpaRepository`,
  `CreditApplicationPersistenceMapper`, `CreditApplicationPersistenceAdapter` и
  `SequenceApplicationNumberGenerator`. То же в `accounts-`, `clients-`, `documents-`,
  `notifications-adapter-persistence` и в `*-adapter-web`.
- `*-api` тоже плоские: в `accounts-api` в одном пакете `Role`, `Roles`, `CurrentUser`,
  `CurrentUserQuery`, `UserSummary`, `UserDirectory`; в `clients-api` — `ClientProfile`,
  `ClientDirectory` и `ProfileRequiredException` (исключение при этом лежит не в `api.error`,
  в отличие от `applications-api`/`documents-api`); в `applications-api` — `DocumentSummary`,
  `DocumentTypeLabels`, `ApplicationDocumentsView`, `ApplicationDocumentFlow` рядом с уже
  существующими `api.error`/`api.event`.
- Пакеты `domain` и `usecase` разложены; проблема локальна для `api`, адаптеров и двух
  валидаторов в usecase.

## Целевая раскладка

Публичный контракт модуля раскладывается по видам типов, в корне `api` остаются только
`package-info` (и одиночные константы, если заводить под них пакет из одного класса не нужно).
Реализации портов остаются в корне адаптера — это и есть адаптер. Технические детали уходят
в подпакеты.

```
<module>-api/
└── api/
    ├── model/                             read-модели, enum-ы и публичные константы:
    │                                      Role, Roles, CurrentUser, UserSummary,
    │                                      ClientProfile, DocumentSummary, DocumentTypeLabels
    ├── port/                              публичные порты: CurrentUserQuery, UserDirectory,
    │                                      ClientDirectory, ApplicationDocumentFlow,
    │                                      ApplicationDocumentsView
    ├── event/                             события (уже есть)
    └── error/                             исключения; ProfileRequiredException переезжает сюда

<module>-adapter-persistence/
└── adapter/persistence/
    ├── <Port>PersistenceAdapter.java      реализации usecase-портов
    ├── SequenceApplicationNumberGenerator.java   (applications)
    ├── entity/                            *Entity (JPA)
    ├── repository/                        *JpaRepository (Spring Data)
    └── mapper/                            *PersistenceMapper (MapStruct)

<module>-adapter-web/
└── adapter/web/
    ├── <X>Controller.java                 контроллеры
    └── mapper/                            *WebMapper

<module>-adapter-storage/
└── adapter/storage/
    ├── MinioDocumentStorage.java
    └── config/                            DocumentStorageProperties

<module>-adapter-security/
└── adapter/security/                      один класс — подпакет не нужен

<module>-adapter-event/
└── adapter/event/                         один класс — подпакет не нужен
```

Дополнительно привести usecase-валидаторы к одному месту:

- `clients-usecase`: `service/ProfileRequestValidator` → `usecase/validation/ProfileRequestValidator`;
- `documents-usecase`: `service/DocumentFileValidator` → `usecase/validation/DocumentFileValidator`
  (`ValidatedFile` остаётся в `usecase/result`, как результат проверки).

## План

- [ ] `accounts-api`: `model/` (`Role`, `Roles`, `CurrentUser`, `UserSummary`), `port/`
      (`CurrentUserQuery`, `UserDirectory`); корень `api` — только `package-info`.
- [ ] `clients-api`: `model/` (`ClientProfile`), `port/` (`ClientDirectory`),
      `error/ProfileRequiredException`.
- [ ] `applications-api`: `model/` (`DocumentSummary`, `DocumentTypeLabels`), `port/`
      (`ApplicationDocumentFlow`, `ApplicationDocumentsView`); `event/`/`error/` уже есть.
- [ ] `documents-api`: оставить `DocumentLimits` в корне (единственный класс) и `error/` как есть.
- [ ] `accounts-adapter-persistence`: `entity/`, `repository/`, `mapper/`.
- [ ] `clients-adapter-persistence`: `entity/`, `repository/`, `mapper/`.
- [ ] `applications-adapter-persistence`: `entity/`, `repository/`, `mapper/`; генератор остаётся
      в корне адаптера рядом с адаптерами портов.
- [ ] `documents-adapter-persistence`: `entity/`, `repository/`, `mapper/`.
- [ ] `notifications-adapter-persistence`: `entity/`, `repository/`, `mapper/`.
- [ ] `accounts-`, `clients-`, `applications-`, `documents-adapter-web`: мапперы в `mapper/`.
- [ ] `documents-adapter-storage`: `DocumentStorageProperties` → `config/`.
- [ ] Валидаторы `clients`/`documents` → `usecase/validation/`.
- [ ] Обновить импорты, `package-info` при необходимости, ArchUnit-правила и фикстуры под новые
      пакеты (правила не ослаблять).
- [ ] Обновить README/диаграммы, если там перечислены внутренние пакеты адаптеров.
- [ ] Тесты, Spotless, `./scripts/check.sh`, `npm --prefix frontend run build`.

## Критерии приёмки

- В корне `*-api` нет моделей и портов: модели/enum-ы/константы — в `api.model`, порты — в
  `api.port`, исключения — в `api.error`, события — в `api.event`.
- В `adapter/persistence` не остаётся `*Entity`, `*JpaRepository`, `*PersistenceMapper` —
      они лежат в `entity/`, `repository/`, `mapper/`; реализации портов и генератор — в корне
      адаптера.
- В `adapter/web` контроллеры лежат в корне, мапперы — в `mapper/`.
- `DocumentStorageProperties` — в `adapter/storage/config`.
- Валидаторы usecase лежат в `usecase/validation`.
- Пакетные правила ArchUnit отражают новую раскладку; `ArchitectureRulesFailTest` не вакуумный.
- `./scripts/check.sh` зелёный; фронтенд собирается; REST-поведение и схемы БД не менялись.

## Комментарии

- 2026-11-12: реализовано, влито merge-коммитом `34be16f`. Раскладка `api.model`/`api.port`,
  `adapter.persistence.{entity,repository,mapper}`, `adapter.web.mapper`,
  `adapter.storage.config`, `usecase.validation` закреплена ArchUnit-правилами.
- 2026-11-12: замечания code review исправлены merge-коммитом `68b330d` (shared-kernel
  `ForbiddenOperationException`, политика статусов документов, `ApplicationRows`,
  `Document.id` без sentinel, Dockerfile с `dependency:go-offline`, lockfile откат).
