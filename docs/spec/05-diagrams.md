# Спецификация 05. Состав диаграмм

11 диаграмм: вариантов использования (1), классов (1), состояний (1), деятельности (4),
последовательности (4). Исходники — PlantUML в `diagrams/`, выгрузка PNG с `skinparam dpi
300` для вставки в ПЗ. Все элементы ниже перечислены явно, чтобы диаграммы рисовались без
догадок.

## 1. Соответствие нормам методички

| Норма                              | Требование                                   | Что даём                                          |
| ---------------------------------- | -------------------------------------------- | ------------------------------------------------- |
| Актёры                             | от 2 до 20                                   | 6                                                 |
| Варианты использования             | от 10 до 50                                  | 19                                                |
| Типы отношений на диаграмме ВИ     | ассоциация, включение, расширение, обобщение | все четыре                                        |
| Классы                             | ≥ 12, в ≥ 2 пакетах                          | 26 в 13 пакетах                                   |
| Типы отношений классов             | ≥ 2                                          | наследование, композиция, ассоциация, зависимость |
| Методы с параметрами и результатом | > 4                                          | 17                                                |
| Диаграммы деятельности             | ≥ 4, с ветвлениями, fork/join, swimlane      | 4                                                 |
| Диаграммы последовательности       | ≥ 4, по 3–4 объекта, минимум одна — 4        | 4 по 4 объекта                                    |
| Реализованные методы               | ≥ 6 из ≥ 3 классов                           | 17 из 9 классов                                   |

## 2. Диаграмма вариантов использования (рисунок 2.1)

**Актёры (6):** Клиент, Сотрудник банка (обобщающий), Кредитный специалист (наследует
сотрудника банка), Администратор, Система (автоматический конвейер), Бюро кредитных
историй.

«Система» — полноправный актёр: в STP-сценарии именно она инициирует проверки, скоринг и
решение. Без неё автоматический путь на диаграмме не виден, и работа выглядит как ручная.

**Варианты использования (19):**

| №   | Вариант использования                  | Актёр                                  |
| --- | -------------------------------------- | -------------------------------------- |
| 1   | Войти в систему                        | Клиент, Сотрудник банка, Администратор |
| 2   | Заполнить профиль клиента              | Клиент                                 |
| 3   | Заполнить анкету заёмщика              | Клиент                                 |
| 4   | Подать кредитную заявку                | Клиент                                 |
| 5   | Загрузить документы                    | Клиент                                 |
| 6   | Подписать договор                      | Клиент                                 |
| 7   | Просмотреть статус заявки              | Клиент                                 |
| 8   | Просмотреть уведомления                | Клиент, Сотрудник банка                |
| 9   | Проверить комплектность документов     | Система, Кредитный специалист          |
| 10  | Запросить дополнительные документы     | Кредитный специалист                   |
| 11  | Рассчитать скоринг и ПДН               | Система                                |
| 12  | Применить правила кредитной политики   | Система                                |
| 13  | Запросить кредитную историю            | Система                                |
| 14  | Вынести кредитное решение              | Система, Кредитный специалист          |
| 15  | Сформировать договор                   | Система                                |
| 16  | Подтвердить выдачу кредита             | Система                                |
| 17  | Администрировать пользователей         | Администратор                          |
| 18  | Просмотреть журнал аудита              | Администратор                          |
| 19  | Подтвердить личность перед подписанием | Клиент                                 |

**Отношения:**

- **Ассоциации** — от каждого актёра к его ВИ (см. таблицу);
- **Обобщение актёров** — «Сотрудник банка» ← «Кредитный специалист» (требуемый тип);
- **Включение** — «Подать кредитную заявку» `<<include>>` «Заполнить профиль клиента»;
  «Подать кредитную заявку» `<<include>>` «Заполнить анкету заёмщика»;
  «Подписать договор» `<<include>>` «Подтвердить личность перед подписанием»;
  «Применить правила кредитной политики» `<<include>>` «Рассчитать скоринг и ПДН»;
  «Вынести кредитное решение» `<<include>>` «Применить правила кредитной политики»;
- **Расширение** — «Запросить дополнительные документы» `<<extend>>` «Проверить
  комплектность документов» (только при неполном пакете); «Подписать договор»
  `<<extend>>` «Сформировать договор» (клиент может отложить подписание).

## 3. Диаграмма классов (рисунок 3.1)

> **Актуальная раскладка после ADR 0017.** Модуля `core` больше нет: доменные модели
> лежат в `accounts.domain.model` (`User`, `Employee`), `clients.domain.model` (`Client`),
> `applications.domain.model` (`CreditApplication`, `BorrowerProfile`, `StatusHistory`),
> `documents.domain.model` (`Document`, `DocumentType`) и
> `notifications.domain.model` (`Notification`, `NotificationType`). Статусы, события
> и переходы — `applications.domain.service` (`ApplicationStatus`, `ApplicationEvent`,
> `ApplicationTransitions`); `ApplicationStatusHistory` в коде называется `StatusHistory`.
> `identity` реализован как Maven-модуль `identity-verification`; `scoring`, `decision`
> и `audit` тоже уже реализованы.

**Пакеты и классы (26 из перечня + 2 служебных типа):**

| Пакет                                 | Классы                                                            |
| ------------------------------------- | ----------------------------------------------------------------- |
| `accounts.domain.model`               | `User`, `Employee`                                                |
| `clients.domain.model`                | `Client`                                                          |
| `applications.domain.model`           | `CreditApplication`, `BorrowerProfile`, `StatusHistory`           |
| `notifications.domain.model`          | `Notification`, `NotificationType`                                |
| `audit.domain.model`                  | `AuditRecord`                                                     |
| `identity.domain.model`               | `IdentityVerification`, `IdentityVerificationStatus`              |
| `identity.domain.service`             | `IdentityCodeHasher`, `PhoneMasker`                              |
| `identity.usecase.service`            | `StartIdentityVerificationService`, `ConfirmIdentityVerificationService` |
| `identity.usecase.port.out`           | `SmsGateway`                                                      |
| `applications.domain.service`         | `ApplicationStatus`, `ApplicationEvent`, `ApplicationTransitions` |
| `scoring.domain.model`                | `ScoringRun`, `ScoringProfile`, `BureauReport`                    |
| `scoring.domain.service`              | `ScoringCalculator`                                               |
| `scoring.usecase.port.out`            | `CreditBureauClient`                                              |
| `decision.domain.model`               | `CreditDecision`, `DecisionInput`, `PolicyDecision`               |
| `decision.domain.service`             | `AutoDecisionPolicy`                                              |
| `decision` (позже)                    | `CreditContract`, `ContractService`                               |
| `documents.domain.model`              | `Document`, `DocumentType`                                        |
| `documents.usecase.service`           | `UploadDocument`, `GetDocument`, `DeleteDocument`                 |
| `notifications.usecase.service`       | `NotificationService`                                             |
| `notifications.adapter.email` (позже) | `EmailSender`                                                     |

Служебные типы `UserProfile` и `AuditService` добавлены к перечню: без них не выполняются
отношения наследования `Client`/`Employee → UserProfile` и зависимости
`ApplicationTransitions ⇢ AuditService`.

**Отношения:**

| Тип          | Примеры                                                                                                                                                                       |
| ------------ | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Наследование | `Client` и `Employee` → `UserProfile` (абстрактный)                                                                                                                           |
| Композиция   | `CreditApplication` ◆— `BorrowerProfile`, `StatusHistory`                                                                                                                     |
| Ассоциация   | `CreditApplication` — `CreditDecision`, `CreditContract`                                                                                                                      |
| Зависимость  | `AutoDecisionPolicy` ⇢ `ScoringRunsView`; `ContractService` ⇢ `DocumentService`; `ContractService` ⇢ `IdentityVerificationService`; `ApplicationTransitions` ⇢ `AuditService` |

**Существенные атрибуты и методы** (для таблицы описания классов в ПЗ): у
`CreditApplication` — `status`, `amount`, `termMonths`, `currentScore`, `currentPdn`,
`approvalExpiresAt`; у `IdentityVerification` — `status`, `sentAt`, `expiresAt`,
`confirmedAt`, `validUntil`; у `AutoDecisionPolicy` — `decide(DecisionInput)`; у
`ScoringCalculator` — `calculate(profile, bureauReport, asOf, rateForScore)`,
`monthlyPayment(...)`, `debtLoad(...)`; у `IdentityVerificationService` —
`verifyIdentity(application, actor)`, `confirmCode(challenge, code)`; у
`ApplicationTransitions` — `byUser(status, event, roleName)`.

## 4. Диаграмма состояний (рисунок 3.2)

Состояния: `DRAFT`, `SUBMITTED`, `DOCUMENT_CHECK`, `NEEDS_DOCUMENTS`, `SCORING`,
`UNDER_REVIEW`, `APPROVED`, `REJECTED`, `CANCELLED`, `EXPIRED`, `CONTRACT_SIGNED`,
`ISSUED`. Начальное — `DRAFT`, конечные — `REJECTED`, `CANCELLED`, `EXPIRED`, `ISSUED`.

Переходы подписываются как `событие [условие] / действие`:

| Из                | Событие [условие] / действие                                | В                 |
| ----------------- | ----------------------------------------------------------- | ----------------- |
| `DRAFT`           | `submit` / создать историю                                  | `SUBMITTED`       |
| `SUBMITTED`       | `autoCheck` / проверить пакет                               | `DOCUMENT_CHECK`  |
| `DOCUMENT_CHECK`  | `requestDocuments` [пакет неполный] / уведомить             | `NEEDS_DOCUMENTS` |
| `NEEDS_DOCUMENTS` | `resubmit` [пакет полный] / уведомить                       | `SUBMITTED`       |
| `DOCUMENT_CHECK`  | `startScoring` / запросить БКИ, рассчитать                  | `SCORING`         |
| `SCORING`         | `approveAutomatically` [известный клиент, пороги] / договор | `APPROVED`        |
| `SCORING`         | `rejectAutomatically` [балл < 350 или ПДН > 65] / уведомить | `REJECTED`        |
| `SCORING`         | `referToOfficer` [иначе] / поставить в очередь              | `UNDER_REVIEW`    |
| `UNDER_REVIEW`    | `rerunScoring` / пересчитать                                | `SCORING`         |
| `UNDER_REVIEW`    | `approve` / договор                                         | `APPROVED`        |
| `UNDER_REVIEW`    | `reject` / уведомить                                        | `REJECTED`        |
| `UNDER_REVIEW`    | `requestDocuments` / уведомить                              | `NEEDS_DOCUMENTS` |
| `APPROVED`        | `sign` [срок не истёк] / зафиксировать подпись              | `CONTRACT_SIGNED` |
| `APPROVED`        | `decline` [срок не истёк] / уведомить клиента и специалиста | `CANCELLED`       |
| `APPROVED`        | `expireOffer` [прошло 14 дней] / уведомить клиента          | `EXPIRED`         |
| `CONTRACT_SIGNED` | `issue` / выдать, уведомить                                 | `ISSUED`          |
| `CONTRACT_SIGNED` | `issueManually` [аварийный путь] / выдать                   | `ISSUED`          |

## 5. Диаграммы деятельности (4)

### 5.1. Подача и регистрация заявки (рисунок 4.1)

Дорожки: **Клиент**, **Система**. Ветвления: профиль заполнен? анкета валидна? пакет
документов полный? Действия: заполнить профиль → создать заявку → заполнить анкету →
загрузить документы → проверить пакет → уведомить клиента о запросе документов (при
неполном) → запустить конвейер.

### 5.2. Автоматическая обработка заявки (рисунок 4.2)

Дорожки: **Система**, **БКИ**, **Клиент**. Обязательный **fork/join**: запрос кредитной
истории ∥ расчёт ПДН и аннуитета. Затем правила: автоотказ → уведомление; автоодобрение →
формирование договора → уведомление со ссылкой на подписание (одобрение действует 14 дней);
исключение → передача специалисту. Это главная диаграмма работы — на ней видно, что человек
в основном пути не участвует.

### 5.3. Ручной разбор исключения (рисунок 4.3)

Дорожки: **Кредитный специалист**, **Система**, **Клиент**. Ветвления: документы
актуальны? нужен пересчёт? решение одобрено/отказ? Действия: открыть карточку → проверить
документы → запросить дополнительные (при необходимости) → пересчитать скоринг →
вынести решение → сформировать договор / уведомить об отказе.

### 5.4. Подписание, выдача и уведомления (рисунок 4.4)

Дорожки: **Клиент**, **Система**, **Почтовый сервер**. Обязательный **fork/join**:
формирование PDF договора ∥ подготовка уведомления со ссылкой на карточку; затем клиент
открывает карточку и подтверждает личность (повторный вход в Keycloak → код из SMS). После
подтверждения — ветвление «подписал / отказался / истекло 14 дней». Подпись → выдача →
отправка письма через outbox (при ошибке — повтор по расписанию). Отказ клиента и истечение
срока — терминальные статусы `CANCELLED` и `EXPIRED`, выдача не выполняется. Без
действующего подтверждения личности подписание недоступно.

## 6. Диаграммы последовательности (4)

Все — по 4 объекта, что закрывает требование «минимум в одной — 4».

### 6.1. Подача и автоматическое прохождение (рисунок 5.1)

Объекты: `ApplicationsApi`, `CreditApplicationService`, `AutoDecisionPolicy`,
`ScoringService`. Сообщения: `submit(id)` → `registerApplication(...)` →
`calculateScore(profile)` → `calculateDebtLoad(...)` → `decide(application, scoring)` →
`applyTransition(AUTO_APPROVED)` → ответ.

### 6.2. Проверка документов и запрос дополнительных (рисунок 5.2)

Объекты: `ApplicationsApi`, `DocumentService`, `DocumentStorage` (порт MinIO),
`NotificationService`. Сообщения: `upload(file, type)` → `validateMimeAndSize(...)` →
`store(key)` → `validatePackage(application)` → `requestDocuments(...)` → `notifyClient(...)`.

### 6.3. Пересчёт скоринга специалистом (рисунок 5.3)

Объекты: `ApplicationsApi`, `ScoringService`, `CreditBureauClient`, `ScoringRunRepository`.
Сообщения: `rerunScoring(id)` → `fetchReport(client)` → `calculateScore(...)` →
`save(run)` → `referOrDecide(...)`.

### 6.4. Решение, договор и подписание (рисунок 5.4)

Объекты: `ApplicationsApi`, `CreditDecisionService`, `ContractService`,
`IdentityVerificationService`. Сообщения: `makeDecision(...)` → `saveDecision(...)` →
`generateContract(...)` → `verifyIdentity(...)` → `confirmCode(...)` → `sign(...)` →
`issue(...)`. `IdentityVerificationService` внутри вызывает мок-шлюз `SmsGateway`, а письмо
о готовом договоре отправляет слушатель события через outbox — на диаграмме они не
показаны, чтобы осталось четыре объекта, как требует методичка.

## 7. Реализуемые методы (для раздела 6 ПЗ)

| Метод                 | Класс                         | Где показан |
| --------------------- | ----------------------------- | ----------- |
| `registerApplication` | `CreditApplicationService`    | 6.1         |
| `calculateScore`      | `ScoringService`              | 6.1, 6.3    |
| `calculateDebtLoad`   | `ScoringService`              | 6.1         |
| `decide`              | `AutoDecisionPolicy`          | 6.1         |
| `validateMimeAndSize` | `DocumentService`             | 6.2         |
| `store`               | `DocumentStorage`             | 6.2         |
| `validatePackage`     | `DocumentService`             | 6.2         |
| `requestDocuments`    | `DocumentService`             | 6.2         |
| `fetchReport`         | `CreditBureauClient`          | 6.3         |
| `rerunScoring`        | `ScoringService`              | 6.3         |
| `makeDecision`        | `CreditDecisionService`       | 6.4         |
| `generateContract`    | `ContractService`             | 6.4         |
| `verifyIdentity`      | `IdentityVerificationService` | 6.4         |
| `confirmCode`         | `IdentityVerificationService` | 6.4         |
| `sign`                | `ContractService`             | 6.4         |
| `issue`               | `ContractService`             | 6.4         |
| `notifyClient`        | `NotificationService`         | 6.1–6.4     |

17 методов из 9 классов — с запасом к норме «6 методов из 3 классов».

## 8. Оформление PlantUML

- общий преа́мбул в `diagrams/style.puml`: `skinparam dpi 300`, единый шрифт, палитра;
- каждый файл: `diagrams/02-usecase.puml`, `03-classes.puml`, `03-states.puml`,
  `04-activity-1..4.puml`, `05-sequence-1..4.puml`;
- выгрузка: `plantuml -tpng diagrams/*.puml`, PNG кладутся рядом и вставляются в ПЗ;
- подписи в ПЗ: `Рисунок 2.1`, `Рисунок 3.1`, `Рисунок 3.2`, `Рисунок 4.1–4.4`,
  `Рисунок 5.1–5.4`; нумерация сквозная по работе;
- дополнительно (не входит в 11) — компонентная диаграмма Maven-модулей
  (`diagrams/06-components.puml`) и диаграмма пакетов Clean-колец
  (`diagrams/07-clean-rings.puml`), их место — раздел 6.

## 9. Проверка перед вставкой

1. Все 19 ВИ имеют хотя бы одного актёра; все четыре типа отношений присутствуют.
2. На диаграмме классов ≥ 12 классов, ≥ 2 пакетов, ≥ 2 типов отношений.
3. На каждой диаграмме деятельности есть дорожки, ветвление и хотя бы один fork/join
   (кроме 4.1 и 4.3 — там fork/join не нужен, но ветвление обязательно).
4. В каждой диаграмме последовательности 3–4 объекта и хотя бы один вызов возвращает
   значение, а не `void`.
5. Текст ПЗ ссылается на каждую диаграмму до её появления.

## 10. Архитектурные диаграммы (дополнительно, вне 11)

Не входят в обязательные 11, но нужны для раздела 6 ПЗ: показывают физическую
Maven-раскладку и Clean-кольца. Исходники — `diagrams/06-components.puml` и
`diagrams/07-clean-rings.puml`.

### 10.1. Компонентная диаграмма Maven-модулей

Агрегатор `backend/pom.xml` собирает `app`, `contract`, `shared-kernel` и десять
бизнес-модулей. У каждого бизнес-модуля — свой агрегатор `modules/<module>/pom.xml` и
сабмодули-кольца:

| Модуль                  | Сабмодули                                                                                                   |
| ----------------------- | ----------------------------------------------------------------------------------------------------------- |
| `accounts`              | `-api`, `-domain`, `-usecase`, `-adapter-web`, `-adapter-security`, `-adapter-persistence`, `-adapter-keycloak` |
| `clients`               | `-api`, `-domain`, `-usecase`, `-adapter-web`, `-adapter-persistence`                                       |
| `applications`          | `-api`, `-domain`, `-usecase`, `-adapter-web`, `-adapter-persistence`                                       |
| `documents`             | `-api`, `-domain`, `-usecase`, `-adapter-web`, `-adapter-persistence`, `-adapter-storage`, `-adapter-ocr`, `-adapter-event` |
| `notifications`         | `-domain`, `-usecase`, `-adapter-web`, `-adapter-persistence`, `-adapter-event`, `-adapter-mail`            |
| `scoring`               | `-api`, `-domain`, `-usecase`, `-adapter-persistence`, `-adapter-bureau`, `-adapter-event`                  |
| `decision`              | `-api`, `-domain`, `-usecase`, `-adapter-persistence`, `-adapter-event`, `-adapter-pdf`                     |
| `audit`                 | `-api`, `-domain`, `-usecase`, `-adapter-persistence`, `-adapter-web`                                       |
| `identity-verification` | `-api`, `-domain`, `-usecase`, `-adapter-persistence`, `-adapter-sms`                                       |
| `pipeline`              | `-api`, `-usecase`, `-adapter-event`, `-adapter-persistence`, `-adapter-temporal`                           |

Стрелки: `app` зависит от всех адаптеров и `contract`; адаптер — от своего `usecase`;
`usecase` — от `domain` и своего `api`; `domain` — только от `shared-kernel`; `api` —
лист. Межмодульные стрелки идут только в `*-api` соседа.

### 10.2. Диаграмма пакетов Clean-колец

```
app
 └─→ <module>.adapter.web | persistence | storage | ocr | event | security
        └─→ <module>.usecase.service / port
               ├─→ <module>.domain.model / service
               └─→ <module>.api            (лист)
<module>.domain ──→ shared-kernel          (лист)
```

`app` — единственное кольцо Frameworks & Drivers. `api` не зависит от собственных
`domain`/`usecase`/`adapter`; адаптеры не зависят друг от друга. Границу держат
Maven-зависимости и ArchUnit, а не Spring Modulith.
