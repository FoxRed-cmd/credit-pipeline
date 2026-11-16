# 03: `/me` как источник имени, синхронизация в Keycloak

**What to build:** убрать расхождение «в шапке одно имя, в профиле другое»: интерфейс читает
имя из `/me`, а профиль клиента синхронизирует его в Keycloak.

**Blocked by:** —

**Status:** resolved

- [x] `AppShell` берёт имя из `useMe()`: клиент — `clientProfile`, сотрудник —
      `employeeProfile`, при отсутствии обоих — claims токена
- [x] Новый метод `IdentityAdmin.updateNames(keycloakId, firstName, lastName)` обновляет
      `given_name` и `family_name`
- [x] Сохранение профиля клиента отправляет имя в Keycloak; ошибка Keycloak не отменяет
      сохранение, пишется в лог/аудит
- [x] `GET /me` для клиента с профилем и расхождением с claims отправляет имя профиля в
      Keycloak (best-effort); после обновления токена расхождение исчезает
- [x] Для сотрудника `/me` отдаёт `employees`, если строка есть, иначе claims; страницы
      профиля у сотрудника нет, встречная синхронизация не требуется
- [x] `AdminUsers` продолжает показывать имена из Keycloak и после синхронизации совпадает с
      профилем
- [x] Тест: профиль «Иванов Иван» + токен «Мария Петрова» → `/me` и сайдбар показывают
      «Иванов Иван», Keycloak получает то же имя

## Комментарии

Решение и компромисс — ADR [0021](../../../docs/adr/0021-client-name-source-of-truth.md).

## Ответ

Имя в шапке читается из `/me`: клиент — `clientProfile`, сотрудник — `employeeProfile`,
иначе claims токена; почта тоже из `/me` с fallback на claims. Добавлен порт
`IdentityNameSync` (accounts-api) и `IdentityNameSyncService` поверх
`IdentityAdmin.updateNames` (`PUT /admin/realms/{realm}/users/{id}` с `firstName`/`lastName`):
его вызывают сохранение профиля клиента и `GET /me`, когда claims `given_name`/`family_name`
расходятся с профилем; сбой Keycloak только логируется и не отменяет ни сохранение, ни `/me`.
Claims теперь читаются в `AuthenticatedUser`/`CurrentUser`, строка `clients` при чтении `/me`
не создаётся. Тесты: `KeycloakIdentityAdminTest`, `IdentityNameSyncServiceTest`,
`UpdateMyProfileServiceTest`, `MeApiTest` (в т.ч. `/me` без профиля),
`MeNameSyncApiTest` (через mock порта проверено, что имя уходит и что совпадающее имя не
трогается). На человека: визуальная сверка сайдбара на демо-стенде (`client2` — в токене
«Мария Петрова», в профиле другое имя) и проверка с живым Keycloak: в тестах Admin API
недоступен, поэтому совпадение имён проверено стабами, а не реальным realm.
