# 01: Тема Keycloak и настройки realm

**What to build:** страницы входа, регистрации, сброса пароля, писем и ошибок Keycloak
оформлены по дизайн-системе; клиент регистрируется сам, логин — e-mail, роль `CLIENT` по
умолчанию.

**Blocked by:** —

**Status:** resolved

- [x] В `infra/keycloak/themes/credit-pipeline/` лежит тема: `login`, `register`,
      `login-reset-password`, `email`, `error`; токены и шрифты взяты из дизайн-системы
- [x] `compose.yaml` монтирует тему в контейнер Keycloak только для чтения; тема применяется
      к realm `credit-pipeline`
- [x] `realm-export.json`: `registrationAllowed=true`, `registrationEmailAsUsername=true`,
      `resetPasswordAllowed=true`, `verifyEmail=false`, `internationalizationEnabled=true`,
      локаль по умолчанию — русская, `CLIENT` — default realm role
- [x] SMTP указывает на Mailpit; письма сброса пароля доходят в его веб-интерфейс
- [x] В регистрации видны только почта, пароль, имя и фамилия; поля «имя пользователя» нет
- [x] После регистрации Keycloak сразу логинит пользователя и возвращает на `/profile`
- [ ] Визуальная сверка: вход и регистрация совпадают с прототипом по токенам, сетке и
      типографике; расхождения согласованы с человеком — **остаётся человеку**
- [x] Стандартная тема больше не показывается ни на одном шаге входа

## Ответ

Тема `infra/keycloak/themes/credit-pipeline/` (вход, регистрация, сброс пароля, ошибка, три
письма) собрана на токенах и шрифтах дизайн-системы: `parent=keycloak`, PatternFly отключён,
служебные страницы Keycloak перекрашены через `#kc-content`/`.pf-c-*`. `compose.yaml` монтирует
тему вторым томом; `realm-export.json` включает регистрацию по e-mail, сброс пароля, ru/en,
тему и SMTP Mailpit. `defaultRole: {"name":"CLIENT"}` — формат KC 26 подошёл, но Keycloak
сделал `CLIENT` композитной ролью с account-ролями (проверено Admin API: новый пользователь
получает `CLIENT`, `username = email`). Временный Keycloak 26.8.2 на 18081 подтвердил импорт,
страницы, регистрацию с авто-входом на `redirect_uri` и все три письма в Mailpit; контейнер
удалён, тестовые письма из Mailpit убраны. Осталось человеку: визуальный приём входа и
регистрации рядом с прототипом (шрифты, сетка, типографика) после `./run.sh down && ./run.sh up`.

## Комментарии

Почему тема, а не своя форма в SPA — ADR
[0020](../../../docs/adr/0020-keycloak-theme-for-login-and-registration.md).
Роль по умолчанию обязана быть `CLIENT`: регистрация публичная.
