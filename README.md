# Кредитный конвейер

Информационная система обработки заявок на потребительский кредит: от подачи заявки
клиентом до выдачи кредита. Курсовая работа, ВИВТ.

Стенд поднимается одной командой: PostgreSQL, Keycloak с импортированным realm, MinIO,
Mailpit, Temporal Server и UI, backend на Spring Boot и frontend на React.

```bash
./run.sh
```

Скрипт собирает образы, ждёт healthcheck'и и печатает адреса. Остановить стенд:
`./run.sh down`, посмотреть логи: `./run.sh logs`, состояние: `./run.sh ps`.
Полная очистка данных — `./run.sh down -v`. При первом запуске скрипт создаёт `.env`
из [`.env.example`](.env.example) — см. [«Конфигурация и секреты»](#конфигурация-и-секреты).

Требования: Docker с плагином Compose **или** rootless Podman с `podman-compose` — стенду
и тестам backend нужен контейнер PostgreSQL (Testcontainers). Для локальной разработки и
проверок нужны JDK 25, Node.js 24 и `curl`. Версии JDK и Node.js зафиксированы в
[`mise.toml`](mise.toml), но mise — необязательный инструмент: с системными JDK и Node всё
работает так же.

## Порты и адреса

| Сервис          | Адрес                                   | Логин                            |
| --------------- | --------------------------------------- | -------------------------------- |
| Frontend (SPA)  | <http://localhost:5173>                 | демо-пользователи ниже           |
| Backend API     | <http://localhost:8080/api/v1>          | JWT от Keycloak                  |
| Swagger UI      | <http://localhost:8080/swagger-ui.html> | —                                |
| Actuator health | <http://localhost:8080/actuator/health> | —                                |
| Temporal gRPC   | `localhost:7233`                        | —                                |
| Temporal UI     | <http://localhost:8082>                 | —                                |
| Keycloak        | <http://localhost:8081>                 | `KC_BOOTSTRAP_ADMIN_*` из `.env` |
| PostgreSQL      | `localhost:5432`, БД `credit_pipeline`  | `POSTGRES_*` из `.env`           |
| MinIO S3        | <http://localhost:9000>                 | `MINIO_ROOT_*` из `.env`         |
| MinIO Console   | <http://localhost:9001>                 | `MINIO_ROOT_*` из `.env`         |
| Mailpit UI      | <http://localhost:8025>                 | —                                |
| Mailpit SMTP    | `localhost:1025`                        | —                                |

Temporal поднимается в compose сервисами `temporal` (auto-setup, gRPC `7233`) и
`temporal-ui` (`8082`); `./run.sh` ждёт `temporal operator cluster health`, а не просто
открытый порт. Спайк [21](.scratch/credit-pipeline/issues/21-temporal-spike.md) проверяет
этот стенд и каркас модуля `pipeline` (ADR
[0018](docs/adr/0018-temporal-for-pipeline-orchestration.md)).

Бакет `documents` создаётся автоматически при старте MinIO (`MINIO_DEFAULT_BUCKETS`).
Публичный `quay.io/minio/minio` больше не отдаёт образы без авторизации, поэтому стенд
использует совместимый образ `bitnamilegacy/minio` (MinIO 2025.5.24).

## Конфигурация и секреты

В `compose.yaml` нет паролей: значения подставляются из переменных окружения
`POSTGRES_*`, `KC_BOOTSTRAP_ADMIN_*`, `MINIO_ROOT_*`. Если переменная не задана, compose
падает с понятной ошибкой, а не запускается с паролем по умолчанию.

Шаблон лежит в [`.env.example`](.env.example), `./run.sh` при первом запуске копирует его
в `.env` и выставляет права `600`. Сам `.env` в `.gitignore` и в репозиторий не попадает.
Значения в `.env.example` — демонстрационные: они публичны по замыслу и годятся только для
локального стенда. Перед публикацией на внешнем хосте замените пароли в `.env`.

Пароль демо-пользователей Keycloak (`demo1234`) остаётся в
[`realm-export.json`](infra/keycloak/realm-export.json): импорт realm не подставляет
переменные окружения, а эти учётные записи нужны для демонстрации.

## Демо-пользователи

Пароль у всех — `demo1234`. UUID зафиксированы в
[`infra/keycloak/realm-export.json`](infra/keycloak/realm-export.json); те же значения
использует будущий сид БД, поэтому профили не нужно связывать вручную.

| Email                  | Роль      | UUID                                   |
| ---------------------- | --------- | -------------------------------------- |
| `admin@example.com`    | `ADMIN`   | `a1111111-1111-4111-8111-111111111111` |
| `officer1@example.com` | `OFFICER` | `a2222222-2222-4222-8222-222222222221` |
| `officer2@example.com` | `OFFICER` | `a2222222-2222-4222-8222-222222222222` |
| `client1@example.com`  | `CLIENT`  | `a3333333-3333-4333-8333-333333333331` |
| `client2@example.com`  | `CLIENT`  | `a3333333-3333-4333-8333-333333333332` |
| `client3@example.com`  | `CLIENT`  | `a3333333-3333-4333-8333-333333333333` |

Клиентов можно не только брать из списка: самостоятельная регистрация открыта на странице
входа Keycloak, роль `CLIENT` назначается по умолчанию. Сотрудников и администраторов
создаёт администратор в консоли Keycloak.

Realm `credit-pipeline`: access-токен 15 минут, refresh — 8 часов. Клиент
`credit-pipeline-frontend` — публичный, Authorization Code + PKCE (`S256`); в мапперах
есть `auth_time` для проверки повторного входа перед подписанием. Парольный grant
включён только у служебного клиента `credit-pipeline-cli`, чтобы smoke-проверки не
обходили браузерный вход SPA. Служебный клиент `credit-pipeline-admin` с ролями
`manage-users` и `view-users` нужен backend для админского справочника и смены ролей;
его секрет задаётся `APP_KEYCLOAK_ADMIN_CLIENT_SECRET`; в `.env.example` лежит демонстрационное
значение, как и пароли демо-пользователей.

Данные Keycloak (пользователи, пароли, смены почты) лежат в томе `keycloak-data`, поэтому
переживают `down`/`up` и пересоздание контейнера. Realm-export импортируется только при
пустом томе: после правки `realm-export.json` выполните `./run.sh reset-keycloak` — том
удаляется, и стенд поднимается с seed-пользователями заново. Учтите: сброс затрагивает
только Keycloak, профили и заявки в PostgreSQL остаются, но учётные записи, созданные
регистрацией после последнего импорта, входить больше не смогут. Тема смонтирована из
`infra/keycloak/themes/credit-pipeline` и подхватывается в рантайме; после её правки
достаточно `./run.sh restart keycloak`, данные при этом сохраняются. Вход, регистрация,
сброс пароля и письма открываются на `http://localhost:8081` в оформлении дизайн-системы:
стандартные страницы Keycloak не показываются ни на одном шаге.

Быстрая проверка токена без браузера:

```bash
curl -s -d grant_type=password \
  -d client_id=credit-pipeline-cli \
  -d username=client1 -d password=demo1234 \
  http://localhost:8081/realms/credit-pipeline/protocol/openid-connect/token
```

## Демо-сценарий

Сквозной прогон самостоятельного клиента: регистрация → заполнение профиля →
заявка → проверка специалистом → замок профиля → смена почты → замена документа → повторная
заявка снова уходит специалисту. Все адреса — локального стенда из таблицы выше.

Понадобятся: SPA <http://localhost:5173>, тема Keycloak <http://localhost:8081>, Mailpit
<http://localhost:8025> и Swagger UI <http://localhost:8080/swagger-ui.html>. Полное описание
эндпоинтов, моделей и ошибок — [`docs/spec/03-api.md`](docs/spec/03-api.md); TypeSpec и
`api/openapi.yaml` — источник контракта, по которому работают backend и SPA.

1. **Поднять стенд.** `./run.sh`. Если правили `realm-export.json` или состав
   демо-пользователей, выполните `./run.sh reset-keycloak`: том Keycloak удаляется, realm
   импортируется заново. Правки темы применяются после `./run.sh restart keycloak`.
   Дождитесь healthcheck'ов; адреса печатает сам скрипт.
2. **Зарегистрироваться.** Откройте <http://localhost:5173> → «Войти через Keycloak» →
   «Зарегистрироваться». Укажите почту (например, `new.client@example.com`), пароль, имя и
   фамилию; поля «имя пользователя» нет — логин равен почте. Keycloak сразу выполнит вход и
   вернёт на `/profile` с предзаполненным именем. Роль `CLIENT` назначается автоматически,
   подтверждение почты при регистрации выключено (ADR
   [0020](docs/adr/0020-keycloak-theme-for-login-and-registration.md)).
3. **Заполнить профиль.** На `/profile` проверьте имя и фамилию, подставленные из учётной
   записи, укажите отчество (если есть), дату рождения и серию с номером паспорта. В
   «Контактах» проверьте телефон (он сохраняется общей кнопкой «Сохранить профиль»); почта
   меняется отдельно — кнопкой «Изменить» рядом с адресом. После сохранения профиля скан
   паспорта можно загрузить в личную библиотеку документов ниже — он пригодится при подаче
   заявки. Профиль пока «Можно менять», а документы — «Не проверены».
4. **Подать заявку.** `/my/applications` → «Новая заявка»: условия, анкета заёмщика, документы
   (паспорт уже в личной библиотеке, добавьте подтверждение дохода и занятости) → «Отправить
   заявку». Новый клиент не может получить автоодобрение: заявка уходит в `UNDER_REVIEW`, в
   очередь исключений специалиста.
5. **Проверить как специалист.** Выйдите и войдите как `officer1@example.com` (пароль
   `demo1234`) или откройте приватное окно. `/officer/applications` по умолчанию показывает
   исключения; откройте заявку, посмотрите документы и вынесите решение — «Одобрить» или
   «Отказать». Любое ручное решение ставит проверку **текущего** набора документов и замок
   профиля (ADR [0022](docs/adr/0022-permanent-profile-lock.md),
   [0024](docs/adr/0024-document-verification-resets-on-change.md)).
6. **Увидеть замок.** Войдите клиентом снова: на `/profile` бейдж «Профиль подтверждён», поля ФИО,
   даты рождения и паспорта недоступны, телефон меняется; в карточке документов —
   «Проверены» с датой. Это два независимых состояния: замок не означает, что документы
   всегда останутся актуальными.
7. **Сменить почту.** На `/profile` в карточке «Контакты», в блоке «Почта учётной записи»,
   нажмите «Изменить». Если
   вход был больше 5 минут назад, Keycloak попросит пароль заново (step-up) и вернёт на
   `/profile?email=change`; форма откроется сама. Введите свободный адрес (например,
   `new.client2@example.com`) — появится «Ожидает подтверждения: …», а в Mailpit
   (<http://localhost:8025>) придёт письмо со ссылкой на 24 часа. До перехода по ссылке
   действует прежний адрес. Откройте ссылку (можно в приватном окне, вход не нужен): адрес
   меняется, на старый уходит письмо «почта изменена», старый логин перестаёт работать.
8. **Заменить документ.** В личной библиотеке профиля загрузите новый файл обязательного типа
   (например, другой скан паспорта или новую справку о доходах). Хэш содержимого изменился —
   проверка документов сбрасывается: снова «Не проверены», хотя профиль остаётся
   заблокированным. Личная библиотека хранит обе версии; повторная загрузка того же файла
   ничего не сбрасывает.
9. **Подать заявку повторно.** После изменения набора автоодобрение отключено, даже если
   12 месяцев не прошли: следующая заявка снова попадает в очередь исключений и уходит
   специалисту. Если первая заявка была доведена до выдачи или одобрения и клиент стал
   известным, именно
   сброс проверки — причина, по которой автоодобрения не будет.

Письма сброса пароля и смены почты видны только в Mailpit: реальный SMTP не используется.
БКИ остаётся константным моком и в этом сценарии не меняется.

## Структура

```
api/          TypeSpec-источник контракта и сгенерированный openapi.yaml
backend/      Maven-агрегатор и десять бизнес-модулей (Spring Boot 4.1)
frontend/     React 19 + TypeScript + Vite, TypeScript-клиент из openapi.yaml
infra/        Keycloak realm-export и другие файлы инфраструктуры
scripts/      проверки качества
docs/         спецификации, ADR, материалы ПЗ
```

Backend — Maven-агрегатор `backend/pom.xml` (ADR
[0017](docs/adr/0017-maven-modules-and-schema-per-module.md)):

```
backend/
├── pom.xml                         агрегатор и родитель
├── app/                            Spring Boot, security, ApiExceptionHandler, Flyway, OpenAPI
├── contract/                       сгенерированные интерфейсы и DTO (ru.vivt.creditpipeline.api)
├── shared-kernel/                  Money, FieldValidationException
└── modules/
    ├── accounts/                   api, domain, usecase, adapter-web, adapter-security,
    │                               adapter-persistence, adapter-keycloak
    ├── clients/                    api, domain, usecase, adapter-web, adapter-persistence
    ├── applications/               api, domain, usecase, adapter-web, adapter-persistence
    ├── documents/                  api, domain, usecase, adapter-web,
    │                               adapter-persistence, adapter-storage, adapter-event
    ├── notifications/              domain, usecase, adapter-web, adapter-persistence,
    │                               adapter-event, adapter-mail
    ├── scoring/                    api, domain, usecase, adapter-persistence,
    │                               adapter-bureau, adapter-event
    ├── decision/                   api, domain, usecase, adapter-persistence, adapter-event,
    │                               adapter-pdf
    ├── audit/                      api, domain, usecase, adapter-persistence, adapter-web
    ├── identity-verification/      api, domain, usecase, adapter-persistence, adapter-sms
    └── pipeline/                   api, usecase, adapter-event, adapter-persistence,
                                    adapter-temporal   (оркестрация, ADR 0018)
```

Модуль `pipeline` не имеет `domain`: он не владеет бизнес-правилами, а только
оркестрирует чужие сценарии через их `*.api` (ADR 0018). Каркас и проверки Temporal
появились в спайке [21](.scratch/credit-pipeline/issues/21-temporal-spike.md); переписывание
конвейера — в тикетах 22–25.

Кольца Clean Architecture — реальные Maven-модули, а не папки:

```
app  →  adapter/*  →  usecase  →  domain
                         ↓
                        api          (листовой контракт, не кольцо)
```

- `domain` зависит только от JDK и `shared-kernel`; Spring, JPA и сгенерированные DTO
  запрещены.
- `usecase` зависит от `domain` и своего `api`; адаптеры и Spring Data запрещены.
- `adapter` зависит от `usecase`; адаптеры не знают друг о друге.
- `api` — листовой модуль: только JDK, без Spring, JPA, сгенерированных DTO и собственных
  `domain`/`usecase`/`adapter`.
- `app` — единственное кольцо Frameworks & Drivers: Spring Boot, security, обработчик
  ошибок, Flyway, статический OpenAPI.

Границу держат Maven-зависимости (нарушение видно на компиляции) и правила ArchUnit в
`app/src/test/java/ru/vivt/creditpipeline/architecture`. У каждого бизнес-модуля своя
PostgreSQL-схема:

| Модуль                  | Схема                   | Версии миграций | Подмодули                                                                                  |
| ----------------------- | ----------------------- | --------------- | ------------------------------------------------------------------------------------------ |
| `accounts`              | `accounts`              | 1000–1999       | api, domain, usecase, adapter-web, adapter-security, adapter-persistence, adapter-keycloak |
| `clients`               | `clients`               | 2000–2999       | api, domain, usecase, adapter-web, adapter-persistence                                     |
| `applications`          | `applications`          | 3000–3999       | api, domain, usecase, adapter-web, adapter-persistence                                     |
| `documents`             | `documents`             | 4000–4999       | api, domain, usecase, adapter-web, adapter-persistence, adapter-storage, adapter-event     |
| `notifications`         | `notifications`         | 5000–5999       | domain, usecase, adapter-web, adapter-persistence, adapter-event, adapter-mail             |
| `scoring`               | `scoring`               | 6000–6999       | api, domain, usecase, adapter-persistence, adapter-bureau, adapter-event                   |
| `decision`              | `decision`              | 7000–7999       | api, domain, usecase, adapter-persistence, adapter-event, adapter-pdf                      |
| `audit`                 | `audit`                 | 8000–8999       | api, domain, usecase, adapter-persistence, adapter-web                                     |
| `identity-verification` | `identity_verification` | 9000–9999       | api, domain, usecase, adapter-persistence, adapter-sms                                     |
| `pipeline`              | `pipeline`              | 10000–10999     | api, usecase, adapter-event, adapter-persistence, adapter-temporal                         |

`public` остаётся только под `flyway_schema_history`; между схемами нет внешних ключей —
модули ссылаются друг на друга идентификаторами, а существование ссылки проверяет сервис.
Внутри одной схемы FK сохраняются. История статусов хранит `changed_by_user_id` и снимок
`changed_by_email`, а `credit_applications.client_id` и `clients.user_id` — просто `BIGINT`
без FK. Диапазон `pipeline` (10000–10999) содержит миграцию `V10000` с таблицей
`pipeline.workflow_commands` — транзакционным outbox команд воркфлоу (тикет 22).

После перехода на модульные миграции старую локальную БД нужно пересоздать:
`./run.sh down -v && ./run.sh up` — Flyway несовместим по checksum со старой единой
миграцией.

Команды сборки идут через агрегатор:

```bash
./backend/mvnw -B -f backend/pom.xml -DskipTests package   # jar: backend/app/target/app-*.jar
./backend/mvnw -B -f backend/pom.xml verify                # тесты, ArchUnit, Spotless
./backend/mvnw -B -f backend/pom.xml spotless:apply        # форматирование Java
```

## Контракт API

Источник истины — TypeSpec в [`api/tsp/`](api/tsp/). `api/openapi.yaml` коммитится; из него
Maven генерирует Java-интерфейсы, а npm — TypeScript-клиент.

```bash
npm --prefix api ci
npm --prefix api run spec        # пересобрать openapi.yaml
npm --prefix api run spec:check  # упасть, если файл в репозитории устарел
```

Java-интерфейсы (`ru.vivt.creditpipeline.api.*`) генерируются на фазе `generate-sources`;
в исходники не коммитятся. Контроллеры реализуют эти интерфейсы, поэтому расхождение
контракта и кода ловится компиляцией. Swagger UI читает тот же `openapi.yaml`
(`springdoc.swagger-ui.url=/openapi.yaml`), а не собирает спеку из аннотаций.

## Оркестрация конвейера

Жизненный цикл заявки ведёт `ApplicationWorkflow` в Temporal. PostgreSQL остаётся
системой записи: статус и история меняются use case'ами, воркфлоу управляет только
порядком шагов, таймерами и сигналами. Он проводит заявку через проверку пакета,
скоринг и авторешение; ручное решение в `UNDER_REVIEW` ждёт сигнала специалиста. После
одобрения воркфлоу ждёт подпись, отказ или таймер до `approval_expires_at`, затем
выполняет выдачу (`CONTRACT_SIGNED → ISSUED`); если автоматическая выдача не прошла,
остаётся аварийный `POST /applications/{id}/issue` для специалиста. Команды воркфлоу
передаются через transactional outbox `pipeline.workflow_commands`: событие пишет строку
в транзакции смены статуса, а релей раз в 2 секунды доставляет её в Temporal через
`signalWithStart` с повторами и `DEAD` после исчерпания попыток — окна «статус
закоммичен, а воркфлоу не запущен» нет. Почта и OTP остаются вне Temporal: первая — в
outbox (ADR 0011), второй — в PostgreSQL.
Подробности — ADR [0018](docs/adr/0018-temporal-for-pipeline-orchestration.md).

`POST /api/v1/applications/{id}/submit` отвечает `202 Accepted` и карточкой в `SUBMITTED`:
статус дальше меняют активности воркфлоу, а не синхронные слушатели. Шаги конвейера
(`checkDocumentPackage`, `runScoring`, `applyDecision`, `approvalDeadline`,
`advanceOffer`) возвращают состояние и идемпотентны при повторе после коммита. Воркфлоу
проверяется тестом `ApplicationWorkflowTest` с `TestWorkflowEnvironment`: полный пакет,
`NEEDS_DOCUMENTS`, `UNDER_REVIEW`, подпись, отказ и истечение 14 дней проходят без
ожидания реальных сигналов. Договор и PDF описаны ниже в разделе «Договор и выдача».
Сценарий на стенде, включая рестарт backend: `./scripts/temporal-smoke.sh`.

## Договор и выдача

Договор формируется в транзакции перехода в `APPROVED` (событие `ApplicationApprovedEvent`
и синхронный слушатель модуля `decision`): номер `ДК-{год}-{6 цифр}` из последовательности,
сумма и срок из одобренного решения, ставка из справочника, платёж по аннуитету, первый
платёж — через месяц после решения. Одобрение действует 14 дней (`approvalExpiresAt` в
карточке); истечение закрывает заявку статусом `EXPIRED`.

PDF не хранится и собирается по запросу через `GET /applications/{id}/contract/pdf`
(адаптер `decision-adapter-pdf`, OpenPDF + шрифт Liberation Sans для кириллицы): реквизиты,
условия и график платежей, вычисленный из суммы, срока и ставки. Подпись
(`POST /applications/{id}/sign`) требует действующего подтверждения личности и фиксирует
`decision.credit_contracts.signed_at`; отказ (`POST /applications/{id}/decline`) закрывает заявку без
подписи. После подписи воркфлоу выдаёт кредит автоматически, а
`POST /applications/{id}/issue` остаётся аварийным путём для `OFFICER`/`ADMIN`.

## Команды (mise)

Все повседневные действия собраны в [`mise.toml`](mise.toml): `mise tasks` печатает список
с описаниями, `mise run <задача>` выполняет задачу. Это тонкая обёртка над `run.sh`,
`scripts/check.sh` и командами Maven/npm — без mise они работают ровно так же.

```bash
mise install          # JDK 25 (Temurin) и Node.js 24 по mise.lock
mise tasks            # что вообще можно запустить
```

| Команда                 | Что делает                                             |
| ----------------------- | ------------------------------------------------------ |
| `mise run build`        | собрать backend (jar) и frontend (dist)                |
| `mise run test`         | тесты backend: JUnit, ArchUnit                         |
| `mise run check`        | все проверки: линтеры, контракт, Spotless, тесты       |
| `mise run lint`         | ESLint, Prettier, TypeSpec                             |
| `mise run format`       | автоформатирование Prettier и Spotless                 |
| `mise run spec`         | пересобрать `api/openapi.yaml` из TypeSpec             |
| `mise run up`           | поднять стенд (то же, что `./run.sh`)                  |
| `mise run down`         | остановить стенд; аргументы пробрасываются (`down -v`) |
| `mise run logs`         | логи стенда; можно указать сервис (`logs backend`)     |
| `mise run ps`           | состояние сервисов стенда                              |
| `mise run backend:dev`  | backend локально через `spring-boot:run`               |
| `mise run frontend:dev` | frontend через Vite                                    |

Версии в `mise.toml` — запросы (Java 25, Node 24), точные сборки с контрольными суммами
лежат в `mise.lock`. Тот же Java 25 используют CI и образы в `backend/Dockerfile`.

Переменные окружения mise подставляет и в задачи, и в `mise exec`. Необязательный `.env`
в корне подхватывается автоматически (он в `.gitignore`), причём путь может быть внешним
(`_.file = ["~/.config/credit-pipeline.env"]`). Секреты можно не держать рядом с кодом:
`_.source` запускает скрипт (`pass`, `op read`, `sops`), а экспериментальный `[secrets]`
берёт значения из fnox и вырезает их из вывода задач. Пример уже есть в задаче
`backend:dev`: она сама выставляет адреса Keycloak для локального запуска.

## Разработка

### Backend

```bash
./backend/mvnw -B -f backend/pom.xml verify      # тесты на Testcontainers, ArchUnit, Spotless
./backend/mvnw -B -f backend/pom.xml spotless:apply   # автоформатирование Java
./backend/mvnw -B -q -f backend/pom.xml -DskipTests install
./backend/mvnw -B -f backend/pom.xml -pl app spring-boot:run   # нужны PostgreSQL и Keycloak
```

`verify` поднимает PostgreSQL 16 в контейнере (Testcontainers) и прогоняет Flyway на тех же
схемах, что и стенд. В CI используется Docker; при rootless Podman сначала поднимите сокет, а
скрипт `scripts/test-backend.sh` подставит адрес сам:

```bash
systemctl --user start podman.socket
./scripts/test-backend.sh -B verify
```

Локальный запуск без compose требует PostgreSQL на `localhost:5432`, Keycloak на
`localhost:8081` и Temporal на `localhost:7233`. Проще поднять инфраструктуру через
`./run.sh up` и остановить лишние сервисы, либо переопределить адреса:

```bash
SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/credit_pipeline \
SPRING_DATASOURCE_USERNAME=credit_pipeline \
SPRING_DATASOURCE_PASSWORD=credit_pipeline \
APP_SECURITY_ISSUER=http://localhost:8081/realms/credit-pipeline \
APP_SECURITY_JWK_SET_URI=http://localhost:8081/realms/credit-pipeline/protocol/openid-connect/certs \
APP_SMS_MOCK=true \
APP_IDENTITY_VERIFICATION_SECRET=local-demo-identity-secret \
TEMPORAL_ADDRESS=localhost:7233 \
./backend/mvnw -B -f backend/pom.xml -pl app spring-boot:run
```

Flyway применяет модульные миграции при старте: `accounts` (V1000), `clients` (V2000),
`applications` (V3000), `documents` (V4000), `notifications` (V5000), `scoring` (V6000),
`decision` (V7000, V7001), `audit` (V8000), `identity_verification` (V9000) и `pipeline` (V10000).
`GET /api/v1/me` без токена
возвращает `401`; с токеном — `id`, `email`, роль и профиль, а строку `accounts.users` создаёт при
первом обращении. `PUT /api/v1/me/profile` доступен только роли `CLIENT`, проверяет паспорт
и телефон и возвращает сохранённый профиль. Тесты `ApiSurfaceTest`, `MeApiTest` и
`ApplicationApiTest` проверяют это на реальном PostgreSQL с JWT, подписанным тестовым ключом.

### Frontend

```bash
cd frontend
npm ci
npm run dev        # predev пересобирает TypeScript-клиент
npm run build      # tsc --noEmit + vite build
npm run lint
```

Vite проксирует `/api` и `/ws` на backend, поэтому CORS для локальной разработки не нужен.
В compose адрес прокси передаётся через `VITE_API_PROXY`/`VITE_WS_PROXY`.

SPA стартует только после `keycloak.init()`: до этого первого запроса без токена не будет.
Неаутентифицированный пользователь видит посадочную страницу `/login` с кнопкой «Войти через
Keycloak»: сами формы входа и регистрации — на страницах темы `credit-pipeline` (ADR
[0020](docs/adr/0020-keycloak-theme-for-login-and-registration.md)). После возврата роль и
наличие профиля определяют стартовый маршрут (`/profile`, `/my/applications`,
`/officer/applications`, `/admin/users`). Клиент заполняет профиль на `/profile`, а без
профиля экран заявок показывает ссылку «Заполнить профиль» — тот же путь возвращает backend в
ошибке `409 /errors/profile-required`. Access-токен обновляется тихо через
`keycloak.updateToken(30)` перед каждым запросом.

## Проверки качества

```bash
./scripts/check.sh
```

Запускается всё сразу:

- **Spotless** (Palantir Java Format) — форматирование Java, проверка на фазе `verify`;
- **Maven Enforcer** — Java 25 и Maven 3.9+;
- **Maven-модули** — агрегатор, `app`, `contract`, `shared-kernel` и десять бизнес-модулей:
  граница модуля и слоя видна на компиляции;
- **Testcontainers** — тесты идут на PostgreSQL 16, а не на H2, чтобы схема и SQL совпадали со стендом;
- **ArchUnit** — Clean-кольца (`app → adapter → usecase → domain`), листовой `api` и
  независимость адаптеров; есть тесты, доказывающие, что правила действительно падают на нарушениях;
- **ESLint + Prettier** — TypeScript/React, JSON, YAML и Markdown;
- **TypeSpec prettier plugin** — исходники контракта;
- **`npm run spec:check`** — закоммиченный `openapi.yaml` совпадает с компиляцией.

Те же проверки выполняет GitHub Actions в [`.github/workflows/ci.yml`](.github/workflows/ci.yml).

## Документация

- [`GLOSSARY.md`](GLOSSARY.md) — словарь предметной области;
- [`docs/spec/`](docs/spec/) — домен, данные, API, UI, диаграммы, структура ПЗ;
- [`docs/scoring-rules.md`](docs/scoring-rules.md) — правила скоринга, формулы и кредитная политика;
- [`diagrams/`](diagrams/) — исходники PlantUML и PNG диаграмм для ПЗ;
- [`docs/adr/`](docs/adr/) — принятые архитектурные решения;
- [`.scratch/credit-pipeline/`](.scratch/credit-pipeline/) — спека и задачи реализации.
