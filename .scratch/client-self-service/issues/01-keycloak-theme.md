# 01: Тема Keycloak и настройки realm

**What to build:** страницы входа, регистрации, сброса пароля, писем и ошибок Keycloak
оформлены по дизайн-системе; клиент регистрируется сам, логин — e-mail, роль `CLIENT` по
умолчанию.

**Blocked by:** —

**Status:** ready-for-human

- [ ] В `infra/keycloak/themes/credit-pipeline/` лежит тема: `login`, `register`,
      `login-reset-password`, `email`, `error`; токены и шрифты взяты из дизайн-системы
- [ ] `compose.yaml` монтирует тему в контейнер Keycloak только для чтения; тема применяется
      к realm `credit-pipeline`
- [ ] `realm-export.json`: `registrationAllowed=true`, `registrationEmailAsUsername=true`,
      `resetPasswordAllowed=true`, `verifyEmail=false`, `internationalizationEnabled=true`,
      локаль по умолчанию — русская, `CLIENT` — default realm role
- [ ] SMTP указывает на Mailpit; письма сброса пароля доходят в его веб-интерфейс
- [ ] В регистрации видны только почта, пароль, имя и фамилия; поля «имя пользователя» нет
- [ ] После регистрации Keycloak сразу логинит пользователя и возвращает на `/profile`
- [ ] Визуальная сверка: вход и регистрация совпадают с прототипом по токенам, сетке и
      типографике; расхождения согласованы с человеком
- [ ] Стандартная тема больше не показывается ни на одном шаге входа

## Комментарии

Почему тема, а не своя форма в SPA — ADR
[0020](../../../docs/adr/0020-keycloak-theme-for-login-and-registration.md).
Роль по умолчанию обязана быть `CLIENT`: регистрация публичная.
