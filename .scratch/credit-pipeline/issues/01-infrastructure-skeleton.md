# 01: Инфраструктурный скелет

**What to build:** одной командой `./run.sh` поднимается весь стенд: PostgreSQL, Keycloak с импортированным realm, MinIO с бакетом, Mailpit, backend и frontend. Бэкенд на Spring Boot 4.1 принимает JWT от Keycloak и отвечает на `GET /api/v1/me`; Swagger UI открывается; контракт собирается из TypeSpec и генерирует Java-интерфейсы и TS-клиент.

**Blocked by:** None (can start immediately)

**Status:** ready-for-agent

- [x] `compose.yaml` поднимает 6 сервисов; `run.sh` ждёт healthcheck'и и возвращает управление только при готовности
- [x] Realm-import создаёт роли `CLIENT`/`OFFICER`/`ADMIN`, клиентов приложения и 6 демо-пользователей с фиксированными UUID, пароль `demo1234`
- [x] В клиенте Keycloak разрешены redirect URI фронтенда с query (deep link `?action=sign` не теряется после логина), `web-origins` и `post.logout.redirect.uris`
- [x] `GET /api/v1/me` с токеном возвращает email и роль; без токена — 401
- [x] Токен, выписанный на `localhost:8081`, валидируется контейнером: `jwk-set-uri` внутренний + собственный `JwtIssuerValidator`; проверено тестом
- [x] `tsp compile` даёт `api/openapi.yaml`; Maven генерирует интерфейсы на `generate-sources`, `npm run gen:api` — TS-клиент
- [x] `ApplicationModules.verify()` и ArchUnit-правила падают при нарушении границ модуля
- [x] Swagger UI доступен по `/swagger-ui.html` и читает `openapi.yaml`
- [x] MinIO-консоль и Mailpit UI открываются; бакет `documents` создан автоматически
- [x] README описывает запуск одной командой и состав портов

## Комментарии

2026-11-11: скелет реализован и проверен на стенде (Podman + podman-compose).

- `./run.sh` поднимает 6 сервисов, ждёт TCP/HTTP-готовность и печатает адреса.
- Keycloak импортирует realm `credit-pipeline`; 6 пользователей с фиксированными UUID,
  пароль `demo1234`; redirect URI с query принимается.
- `GET /api/v1/me` проверен живым токеном Keycloak: backend валидирует его по внутреннему
  JWKS и внешнему issuer `http://localhost:8081/...`.
- `npm --prefix api run spec` стабилен; Maven генерирует Java-интерфейсы, npm — TS-клиент.
- `./backend/mvnw verify` — 13 тестов, Spring Modulith и ArchUnit; `./scripts/check.sh` —
  Spotless, ESLint, Prettier, TypeSpec.
- `./scripts/smoke.sh` проверяет Keycloak, `/me`, 401, redirect URI, Swagger UI, MinIO,
  Mailpit и фронтенд. Бакет `documents` создан автоматически.

2026-11-11, после ревью: контракт получил Bearer-auth (`@useAuth`) и Authorize в Swagger UI;
`/v3/api-docs/**` открыт для UI; парольный grant вынесен в отдельный клиент
`credit-pipeline-cli`, SPA осталась на Authorization Code + PKCE; smoke-проверка
redirect URI стала двусторонней (валидный URI принимается, чужой отклоняется) и проверяет
бакет `documents`; правило ArchUnit «домен не знает о web» переведено на реальные пакеты
модулей; ADR 0006/0007/0009 уточнены под Spring Boot 4 и инфраструктурные модули.
