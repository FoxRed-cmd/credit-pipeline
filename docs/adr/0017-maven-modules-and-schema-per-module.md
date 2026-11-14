# Maven-модули и schema-per-module: Clean Architecture как физическая граница

## Контекст

ADR [0006](0006-modular-monolith.md), [0014](0014-package-structure.md) и
[0015](0015-clean-architecture-for-core.md) зафиксировали модульный монолит, в котором
бизнес-модуль — это пакет внутри одного Maven-модуля `credit-pipeline`, а `core` уже
переведён на Clean/Hex. Схема дешёвая и рабочая, но границу можно нарушить обычным
импортом: Maven не видит пакеты, а Spring Modulith проверяет их только тестом.

Для курсовой нужна архитектура, которую видно на этапе сборки: бизнес-модуль — это реальный
Maven-модуль, слой — реальный JAR, а не папка. Заодно `core` перестаёт быть «ядром»:
имя модуля должно называть бизнес-возможность, а не архитектурную роль.

## Решение

### 1. Бизнес-модуль — Maven-агрегатор

Каждая бизнес-возможность живёт в `backend/modules/<module>/` и состоит из реальных
Maven-сабмодулей:

| Сабмодуль | Назначение | Обязателен |
|---|---|---|
| `<module>-api` | публичный контракт: события, consumer-owned порты, ошибки, публичные read-модели и enum-ы | когда есть межмодульный контракт |
| `<module>-domain` | Entities, value-объекты, доменные правила | да |
| `<module>-usecase` | сценарии, `port/in`, `port/out`, команды и результаты | да |
| `<module>-adapter-web` | контроллеры и presenter-мапперы | если есть REST |
| `<module>-adapter-persistence` | JPA-сущности, Spring Data, адаптеры портов, маппинг | если есть БД |
| `<module>-adapter-<external>` | storage, security, внешняя система | по необходимости |
| `<module>-adapter-event` | входящие и исходящие события | если модуль слушает/публикует события |

Кольца Clean Architecture:

```
app  →  adapter/*  →  usecase  →  domain
                         ↓
                        api          (листовой контракт, не кольцо)
```

- `domain` зависит только от JDK и `shared-kernel`; Spring, JPA и сгенерированные DTO
  запрещены.
- `usecase` зависит от `domain` и своего `api`; `adapter` и `Spring Data` запрещены.
- `adapter` зависит от `usecase`; адаптеры не знают друг о друге.
- `app` — единственное кольцо Frameworks & Drivers: Spring Boot, security-конфигурация,
  обработчик ошибок, Flyway, статический OpenAPI.
- `shared-kernel` — листовой модуль с чистыми value-объектами (`Money`) и общими
  исключениями; домен может на него опираться.

### 2. Состав модулей

`core` разделяется по бизнес-возможностям:

- `accounts` — учётные записи, сотрудники, роли, текущий пользователь, `GET /me`;
- `clients` — профиль клиента, `PUT /me/profile`;
- `applications` — заявка, анкета заёмщика, история статусов, сценарии конвейера.

Остальные модули сохраняют имена: `documents`, `notifications`. Позже появятся `scoring`,
`decision`, `audit`, `identity-verification`. Слово `identity` закрепляется за
«подтверждением личности» из глоссария, а не за учётными записями — поэтому модуль
учётных записей называется `accounts`.

`applications` не содержит `Client`: агрегат хранит `clientId`, а данные клиента получает
через `clients-api`. Карточка заявки собирается в use case из заявки, клиента, анкеты,
документов и истории.

### 3. Schema-per-module

Каждый бизнес-модуль владеет своей PostgreSQL-схемой:

| Модуль | Схема | Таблицы |
|---|---|---|
| `accounts` | `accounts` | `users`, `employees` |
| `clients` | `clients` | `clients` |
| `applications` | `applications` | `credit_applications`, `borrower_profiles`, `application_status_history` |
| `documents` | `documents` | `application_documents` |
| `notifications` | `notifications` | `notifications`, `notification_deliveries` |
| `scoring` (позже) | `scoring` | `scoring_runs` |
| `decision` (позже) | `decision` | `credit_decisions`, `credit_contracts`, `interest_rates` |
| `audit` (позже) | `audit` | `audit_log` |
| `identity-verification` (позже) | `identity_verification` | `identity_verifications` |

> **Обновление (тикет 20):** модуль `identity-verification` реализован как Maven-агрегатор
> (`api`, `domain`, `usecase`, `adapter-persistence`, `adapter-sms`) со схемой
> `identity_verification`; пометка «позже» в таблице выше историческая.
>
> **Обновление (тикет 07):** модуль `decision` реализован (`api`, `domain`, `usecase`,
> `adapter-persistence`, `adapter-event`, `adapter-pdf`), таблица `credit_contracts`
> создана миграцией `V7001`.

`public` остаётся только под `flyway_schema_history`. Между схемами нет внешних ключей:
модули ссылаются друг на друга идентификаторами, а существование ссылки проверяет сервис.
Каскадов между модулями нет; удаление клиента или заявки не является сценарием системы.

Миграции лежат в `<module>-adapter-persistence/src/main/resources/db/migration/<module>/`.
Версии разведены диапазонами: `accounts` 1000–1999, `clients` 2000–2999,
`applications` 3000–3999, `documents` 4000–4999, `notifications` 5000–5999,
`scoring` 6000–6999, `decision` 7000–7999, `audit` 8000–8999,
`identity_verification` 9000–9999. Каждая первая миграция модуля создаёт свою схему.

### 4. Межмодульные контракты

- Между модулями передаются только типы из `<module>-api`, идентификаторы и плоские
  read-модели. Доменные модели и JPA-сущности соседей не видны.
- Порт, который модуль требует от соседа, объявляется в **своём** `api`
  (consumer-owned): например, `applications-api.ApplicationDocumentsView` реализуется
  модулем `documents`.
- Порт, который модуль предоставляет соседям, тоже лежит в его `api`: например,
  `applications-api.ApplicationDocumentFlow` реализуется `applications`.
- `-api` — листовой модуль: без Spring, JPA и сгенерированных DTO; он не зависит от
  собственных `domain`/`usecase`.
- Пакетные выборки обязательны: `ClientDirectory.findAllByIds`, `UserDirectory.findAllByIds`,
  иначе реестр заявок превращается в N+1.

### 5. События и адаптеры

Внутренние шаги конвейера остаются синхронными Spring-событиями в одной транзакции
(ADR [0016](0016-synchronous-pipeline-events.md)). Слушатели живут в
`<module>-adapter-event`, а не в use case и не в persistence.

Spring Modulith больше не проверяет границы: `@ApplicationModule`, `@NamedInterface` и
`ModularityTest.verify()` удаляются. Границу держат Maven-зависимости и ArchUnit.
Modulith возвращается только если для outbox понадобится `@ApplicationModuleListener`
и реестр публикаций.

### 6. `/me` разделяется по владельцам

`GET /me` принадлежит `accounts`, `PUT /me/profile` — `clients`. TypeSpec-тег `Me`
разделяется на `MeApi` и `ClientProfileApi`; URL-ы и DTO не меняются. `MeController`
композирует ответ из `accounts` и `clients-api`; `ClientProfileController` живёт в
`clients-adapter-web`.

Сгенерированный контракт остаётся в пакете `ru.vivt.creditpipeline.api` и собирается
отдельным Maven-модулем `contract`.

## Почему не другие варианты

- **Package-level модули (ADR 0014/0015).** Не дают физической границы: домен может
  импортировать адаптер, и это ловит только тест. Для учебной цели «показать Clean
  Architecture» Maven-граница убедительнее.
- **Микросервисы.** Потребовали бы шлюз, брокер, отдельные БД и распределённые
  транзакции там, где вся предметная область укладывается в один процесс.
- **Maven-модули по слоям (`domain`, `application`, `adapter` в корне).** Это
  package-by-layer в масштабе сборки: рядом лежат классы разных контекстов, бизнес-границы
  исчезают.
- **Отдельная БД на модуль.** Даёт ту же изоляцию, но добавляет эксплуатацию и мешает
  демонстрационному запуску. Schema-per-module — достаточный компромисс.
- **Cross-schema внешние ключи.** Сохранили бы целостность, но связали бы модули на уровне
  схемы и усложнили будущий вынос. Выбран явный контроль в сервисах.

## Последствия

- Число Maven-модулей растёт примерно до 25–30; сборка и навигация дороже, зато нарушение
  границы видно на компиляции.
- `CreditApplication` теряет `Client`, получает `clientId`; карточка и реестр собираются
  через `clients-api`, появляются batch-запросы.
- `application_status_history` хранит `changed_by_user_id` и снимок `changed_by_email`
  вместо JPA-связи с `users`.
- Нативные запросы, тесты и `JdbcTemplate` используют имена таблиц со схемой.
- `Dockerfile`, `mise.toml` и скрипты переходят на сборку агрегатора из `backend/pom.xml`.
- `documents-api` появляется вместе с модулем как минимальный контракт ошибок и лимитов;
  `notifications-api` — позже, когда модуль начнёт публиковать собственные события.
- ADR 0006, 0014 и 0015 заменяются в части физической раскладки; ADR 0009 — в части
  проверки границ Spring Modulith; ADR 0013 и 0016 продолжают действовать.
- Для защиты появляется цельный рассказ: бизнес-модуль → Clean-кольца → порты → два слоя
  маппинга → физическая граница Maven и схема БД.
