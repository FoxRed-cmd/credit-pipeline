# 06: Обновить документацию, ArchUnit и финальные проверки

**What to build:** README, спеки и диаграммы описывают новую Maven-раскладку и схемы.
ArchUnit проверяет Clean-правила и границы `api`. Полный `check.sh` и Docker-стенд
зелёные.

**Blocked by:** 05

**Status:** ready-for-agent

## Контекст

- Спека: `.scratch/maven-modules/spec.md`, шаг 5.
- ADR 0017 — источник истины; старые ADR 0006/0009/0013/0014/0015 уже помечены.

## План

- [ ] README: дерево модулей, команды сборки, схема БД, объяснение Clean-колец.
- [ ] `docs/spec/02-data.md`: схемы, владельцы таблиц, отсутствие cross-schema FK.
- [ ] `docs/spec/05-diagrams.md`: компонентная диаграмма и диаграмма пакетов.
- [ ] ArchUnit:
  - `domain` без Spring, JPA, сгенерированных DTO;
  - `usecase` без адаптеров, `jakarta.persistence`, `org.springframework.data`;
  - адаптеры не зависят друг от друга;
  - `api` без Spring, JPA, сгенерированных DTO и собственных `domain`/`usecase`.
- [ ] Добавить тесты-нарушители для новых правил (по образцу `ArchitectureRulesFailTest`).
- [ ] `./scripts/check.sh`, `npm --prefix frontend run build`, `./run.sh up`.
- [ ] Проверить, что диаграммы и README не противоречат ADR 0017.

## Критерии приёмки

- `./scripts/check.sh` зелёный.
- `./run.sh up` поднимает стенд; миграции применяются во всех схемах.
- README и диаграммы соответствуют фактическому дереву модулей.
- Ни один документ не называет `core` текущим модулем.
