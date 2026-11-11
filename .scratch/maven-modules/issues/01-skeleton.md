# 01: Собрать Maven-каркас без изменения поведения

**What to build:** `backend` становится Maven-агрегатором. Появляются модули `app`,
`contract`, `shared-kernel`. Существующий код переезжает в `app` без изменения пакетов и
поведения. Spring Modulith убирается, сборка и тесты остаются зелёными.

**Blocked by:** —

**Status:** resolved

## Контекст

- Решение: `docs/adr/0017-maven-modules-and-schema-per-module.md`.
- Спека: `.scratch/maven-modules/spec.md`, шаг 0.
- Сейчас `backend/pom.xml` — единственный модуль; `backend/src` содержит весь код.

## План

- [ ] `backend/pom.xml` — aggregator + parent с `<packaging>pom</packaging>`.
- [ ] `backend/src` → `backend/app/src`; пакеты не меняются.
- [ ] `backend/contract` — `openapi-generator-maven-plugin`, пакет
  `ru.vivt.creditpipeline.api`; `app` зависит от `contract`.
- [ ] Удалить пустой `ru.vivt.creditpipeline.api` package-info из `app`: сгенерированный
  контракт теперь живёт в `contract`.
- [ ] `backend/shared-kernel` — `Money` и `FieldValidationException`.
- [ ] Удалить `@ApplicationModule`, `@NamedInterface`, `ModularityTest` и зависимости
  `spring-modulith-*`; границы пока держит ArchUnit.
- [ ] `Dockerfile`: копировать `backend` целиком и `api`; собирать агрегатор; jar —
  `backend/app/target/app-*.jar`.
- [ ] `mise.toml` и `scripts/test-backend.sh`: сборка через `-f backend/pom.xml`.
- [ ] `spotless`, `enforcer`, compiler и MapStruct — в родительском POM.

## Критерии приёмки

- `./scripts/test-backend.sh -B verify` зелёный.
- `./backend/mvnw -f backend/pom.xml -DskipTests package` собирает jar.
- Пакеты и REST-поведение не изменились.
- `ModularityTest` и `spring-modulith` отсутствуют.

## Комментарии

- 2026-11-12: реализовано, влито в `feat/maven-modules` merge-коммитом `94a07c8`.
  Агрегатор `backend/pom.xml`, модули `app`/`contract`/`shared-kernel`; Spring Modulith удалён.
