# Кредитный конвейер

Информационная система обработки заявок на потребительский кредит: от подачи заявки
клиентом до выдачи кредита. Курсовая работа, ВИВТ.

Стенд поднимается одной командой: PostgreSQL, Keycloak с импортированным realm, MinIO,
Mailpit, backend на Spring Boot и frontend на React.

```bash
./run.sh
```

Скрипт собирает образы, ждёт healthcheck'и и печатает адреса. Остановить стенд:
`./run.sh down`, посмотреть логи: `./run.sh logs`, состояние: `./run.sh ps`.
Полная очистка данных — `./run.sh down -v`.

Требования: Docker с плагином Compose **или** rootless Podman с `podman-compose`. Для
локальной разработки и проверок нужны JDK 21+, Node.js 24 и `curl`.

## Порты и адреса

| Сервис          | Адрес                                   | Логин                                 |
| --------------- | --------------------------------------- | ------------------------------------- |
| Frontend (SPA)  | <http://localhost:5173>                 | демо-пользователи ниже                |
| Backend API     | <http://localhost:8080/api/v1>          | JWT от Keycloak                       |
| Swagger UI      | <http://localhost:8080/swagger-ui.html> | —                                     |
| Actuator health | <http://localhost:8080/actuator/health> | —                                     |
| Keycloak        | <http://localhost:8081>                 | `admin` / `admin`                     |
| PostgreSQL      | `localhost:5432`, БД `credit_pipeline`  | `credit_pipeline` / `credit_pipeline` |
| MinIO S3        | <http://localhost:9000>                 | `minioadmin` / `minioadmin`           |
| MinIO Console   | <http://localhost:9001>                 | `minioadmin` / `minioadmin`           |
| Mailpit UI      | <http://localhost:8025>                 | —                                     |
| Mailpit SMTP    | `localhost:1025`                        | —                                     |

Бакет `documents` создаётся автоматически при старте MinIO (`MINIO_DEFAULT_BUCKETS`).
Публичный `quay.io/minio/minio` больше не отдаёт образы без авторизации, поэтому стенд
использует совместимый образ `bitnamilegacy/minio` (MinIO 2025.5.24).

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

Realm `credit-pipeline`: access-токен 15 минут, refresh — 8 часов. Клиент
`credit-pipeline-frontend` — публичный, Authorization Code + PKCE (`S256`); в мапперах
есть `auth_time` для проверки повторного входа перед подписанием. Парольный grant
включён только у служебного клиента `credit-pipeline-cli`, чтобы smoke-проверки не
обходили браузерный вход SPA.

Быстрая проверка токена без браузера:

```bash
curl -s -d grant_type=password \
  -d client_id=credit-pipeline-cli \
  -d username=client1 -d password=demo1234 \
  http://localhost:8081/realms/credit-pipeline/protocol/openid-connect/token
```

## Структура

```
api/          TypeSpec-источник контракта и сгенерированный openapi.yaml
backend/      Spring Boot 4.1, Spring Modulith, Spring Security OAuth2 Resource Server
frontend/     React 19 + TypeScript + Vite, TypeScript-клиент из openapi.yaml
infra/        Keycloak realm-export и другие файлы инфраструктуры
scripts/      проверки качества
docs/         спецификации, ADR, материалы ПЗ
```

Backend разложен на модули `core`, `documents`, `scoring`, `decision`, `notification`,
`audit`; зависимости идут только «спутник → `core`» (ADR
[0006](docs/adr/0006-modular-monolith.md), [0009](docs/adr/0009-spring-modulith-and-split-rules.md)).
Границы проверяют `ApplicationModules.verify()` и два правила ArchUnit. Web-слой лежит
в `*.web`, инфраструктурная конфигурация — в пакете `config`.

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

## Разработка

### Backend

```bash
cd backend
./mvnw verify                 # тесты, ArchUnit, Spring Modulith, Spotless
./mvnw spotless:apply         # автоформатирование Java
./mvnw spring-boot:run        # локальный запуск; нужен Keycloak на localhost:8081
```

Локально без compose переопределите адреса:

```bash
APP_SECURITY_ISSUER=http://localhost:8081/realms/credit-pipeline \
APP_SECURITY_JWK_SET_URI=http://localhost:8081/realms/credit-pipeline/protocol/openid-connect/certs \
./mvnw spring-boot:run
```

`GET /api/v1/me` без токена возвращает `401`, с токеном — `email` и роль из
`realm_access.roles`. Тест `ApiSurfaceTest` поднимает собственный JWKS и проверяет, что токен
с issuer `http://localhost:8081/...` валидируется, а чужой issuer и просроченный токен
отклоняются.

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

## Проверки качества

```bash
./scripts/check.sh
```

Запускается всё сразу:

- **Spotless** (Palantir Java Format) — форматирование Java, проверка на фазе `verify`;
- **Maven Enforcer** — Java 21+ и Maven 3.9+;
- **Spring Modulith** — границы модулей и отсутствие циклов;
- **ArchUnit** — web не обращается к репозиториям, домен не зависит от web; есть тесты,
  доказывающие, что правила действительно падают на нарушениях;
- **ESLint + Prettier** — TypeScript/React, JSON, YAML и Markdown;
- **TypeSpec prettier plugin** — исходники контракта;
- **`npm run spec:check`** — закоммиченный `openapi.yaml` совпадает с компиляцией.

Те же проверки выполняет GitHub Actions в [`.github/workflows/ci.yml`](.github/workflows/ci.yml).

## Документация

- [`GLOSSARY.md`](GLOSSARY.md) — словарь предметной области;
- [`docs/spec/`](docs/spec/) — домен, данные, API, UI, диаграммы, структура ПЗ;
- [`docs/adr/`](docs/adr/) — принятые архитектурные решения;
- [`.scratch/credit-pipeline/`](.scratch/credit-pipeline/) — спека и задачи реализации.
