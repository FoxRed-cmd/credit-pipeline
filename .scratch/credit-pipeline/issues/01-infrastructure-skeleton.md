# 01: Инфраструктурный скелет

**What to build:** одной командой `./run.sh` поднимается весь стенд: PostgreSQL, Keycloak с импортированным realm, MinIO с бакетом, Mailpit, backend и frontend. Бэкенд на Spring Boot 4.1 принимает JWT от Keycloak и отвечает на `GET /api/v1/me`; Swagger UI открывается; контракт собирается из TypeSpec и генерирует Java-интерфейсы и TS-клиент.

**Blocked by:** None (can start immediately)

**Status:** ready-for-agent

- [ ] `compose.yaml` поднимает 6 сервисов; `run.sh` ждёт healthcheck'и и возвращает управление только при готовности
- [ ] Realm-import создаёт роли `CLIENT`/`OFFICER`/`ADMIN`, клиентов приложения и 6 демо-пользователей с фиксированными UUID, пароль `demo1234`
- [ ] В клиенте Keycloak разрешены redirect URI фронтенда с query (deep link `?action=sign` не теряется после логина), `web-origins` и `post.logout.redirect.uris`
- [ ] `GET /api/v1/me` с токеном возвращает email и роль; без токена — 401
- [ ] Токен, выписанный на `localhost:8081`, валидируется контейнером: `jwk-set-uri` внутренний + собственный `JwtIssuerValidator`; проверено тестом
- [ ] `tsp compile` даёт `api/openapi.yaml`; Maven генерирует интерфейсы на `generate-sources`, `npm run gen:api` — TS-клиент
- [ ] `ApplicationModules.verify()` и ArchUnit-правила падают при нарушении границ модуля
- [ ] Swagger UI доступен по `/swagger-ui.html` и читает `openapi.yaml`
- [ ] MinIO-консоль и Mailpit UI открываются; бакет `documents` создан автоматически
- [ ] README описывает запуск одной командой и состав портов
