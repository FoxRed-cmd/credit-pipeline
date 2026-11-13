# 21: Спайк Temporal — инфраструктура и каркас

**What to build:** доказать, что Temporal 1.31 + Spring Boot 4.1 + JDK 25 поднимаются в
compose, воркфлоу стартует и переживает рестарт воркера, сигнал и таймер работают, а
`TestWorkflowEnvironment` умеет проматывать 14 дней за миллисекунды. Спайк не переписывает
конвейер: его задача — снять технические риски до основной работы.

**Blocked by:** None (can start immediately)

**Blocks:** 04–07 (переписать конвейер на Temporal), 08 (WebSocket нужен раньше), 09
(outbox команд), 20 (подтверждение личности)

**Status:** resolved

- [x] `compose.yaml`: `temporalio/auto-setup` + существующий PostgreSQL (отдельные БД
      `temporal` и `temporal_visibility`) + `temporalio/ui`; healthcheck; `run.sh` ждёт
      готовность; порты `7233` (gRPC) и `8082` (UI)
- [x] `temporal-spring-boot-starter:1.31.0` на Boot 4.1 / JDK 25: воркер стартует,
      конфигурация task queue и workflow/activity классов читается из `application.yaml`
- [x] Проверить Jackson 2/3: Boot 4 приносит Jackson 3, SDK может тянуть свой; зафиксировать
      версии и исключения, если конфликт есть
- [x] Maven-модуль `backend/modules/pipeline` (`api`, `usecase`, `adapter-event`,
      `adapter-persistence`, `adapter-temporal`) без `domain`; ArchUnit-правило «pipeline
      видит только `*.api` и свой `usecase`»; сборка агрегатора зелёная
- [x] Минимальный `ApplicationWorkflow`: одна активность, один сигнал, один таймер;
      `Workflow ID = application-{id}`, `WorkflowIdReusePolicy.REJECT_DUPLICATE`
- [x] Проверить `signalWithStart` и повторный старт: второй вызов не создаёт второй
      экземпляр
- [x] `TestWorkflowEnvironment` + Mockito: воркфлоу доходит до сигнала, `testEnv.sleep`
      проматывает 14 дней и срабатывает ветка истечения; тест зелёный без ожидания
- [x] Смоук на реальном сервере: старт воркфлоу из REST-потока, сигнал, завершение;
      проверить, что воркфлоу переживает рестарт backend-контейнера
- [x] Зафиксировать в комментариях: точные версии, порты, команды запуска, что не
      взлетело и какие обходы понадобились
- [x] Обновить README: порты Temporal, состав compose, девятый модуль

## Не входит в спайк

- переписывание конвейера и удаление синхронных слушателей (тикет 23);
- `pipeline.workflow_commands` и релей (тикет 22);
- `ESCALATE` и правки матрицы переходов (тикет 24);
- оптимистичная блокировка `version` (тикет 25);
- WebSocket-канал статусов (тикет 08);
- `202 Accepted`, TypeSpec и фронтенд (тикет 23).

## Комментарии

- 2026-11-13: спайк закрыт, каркас и стенд работают.

  **Версии.** Java SDK `io.temporal:temporal-spring-boot-starter:1.31.0` на Spring Boot
  4.1.2 и JDK 25. Образ `docker.io/temporalio/auto-setup:1.29.7` — последний
  опубликованный тег; внутри лежит Temporal Server **1.31.1** (проверено
  `temporal --version`), поэтому сервер и SDK согласованы. UI —
  `docker.io/temporalio/ui:2.58.1`.

  **Порты и compose.** `temporal` публикует `7233` (gRPC), `temporal-ui` — `8082`.
  Auto-setup использует тот же PostgreSQL, но отдельные БД `temporal` и
  `temporal_visibility`; драйвер задаётся как `DB=postgres12` (значение `postgresql` не
  поддерживается). `run.sh` ждёт не открытый порт, а `temporal operator cluster health
  --address 127.0.0.1:7233` внутри контейнера, затем UI, и только потом backend.
  Backend получает `TEMPORAL_ADDRESS=temporal:7233` и стартует после healthy Temporal.

  **Модули.** `backend/modules/pipeline` — пять сабмодулей без `domain`. `pipeline-api` —
  листовой контракт (Workflow ID, имена сигналов, task queue, вход/исход). Сценарии и
  порты — в `pipeline-usecase`; адаптеры `event` и `persistence` пока пакеты-заглушки
  (тикет 22). Temporal-код — в `pipeline-adapter-temporal`. ArchUnit-правило
  `PIPELINE_MUST_SEE_ONLY_OTHER_MODULE_APIS` проверяет, что `pipeline` не видит чужие
  `domain/usecase/adapter`, а только `*.api`; есть фикстура, доказывающая падение правила.

  **Воркфлоу и тесты.** `ApplicationWorkflowImpl`: активность `recordStep`, сигнал `sign`,
  ожидание `Workflow.await(14 дней)`. `Workflow ID = application-{id}`,
  `REJECT_DUPLICATE`. `ApplicationWorkflowTest` (5 тестов) проверяет сигнал, истечение
  после `testEnv.sleep(14 дней + 1 с)`, повторный старт и `signalWithStart` (запуск
  отсутствующего и сигнал уже идущему без второго экземпляра). Время теста — секунды.

  **Jackson.** Boot 4 приносит Jackson 3, SDK 1.31 — Jackson 2.21.7
  (`com.fasterxml.jackson.core:jackson-databind`, плюс `jackson-datatype-jsr310` и
  `jackson-datatype-jdk8` 2.21.7 по `dependency:tree`). Пакеты разные, конфликта нет;
  исключения и переопределения версий не понадобились, обе версии живут в classpath.

  **Что не взлетело и обходы.**
  - Тега `temporalio/auto-setup:1.31.0` не существует (404); взят `1.29.7` с сервером
    1.31.1 внутри — это записано в комментарии `compose.yaml`.
  - Healthcheck через `127.0.0.1` падал: auto-setup по умолчанию слушает IP контейнера
    (в rootless Podman это не localhost). Добавлен `BIND_ON_IP=0.0.0.0`.
  - Mockito копирует `@ActivityMethod` на метод мока, и SDK отвергает аннотацию не на
    интерфейсе. Мок создаётся через `withSettings().withoutAnnotations()`.
  - У нетипизированного `WorkflowStub.signalWithStart` нет одновременно options и типа
    воркфлоу. Использован `BatchRequest` с типизированным стабом: `run` + `sign`.
  - `Dockerfile` не копировал POM-ы `scoring`, `decision`, `audit` (сборка образа падала
    ещё до спайка) и новых модулей `pipeline`. COPY-строки добавлены.

  **Смоук на стенде.** `./run.sh up`, токен `credit-pipeline-cli` (password grant),
  повторяемый сценарий — `./scripts/temporal-smoke.sh`: `POST
  /api/v1/pipeline-smoke/900001` → `200 {"workflowId":"application-900001"}`, `GET` →
  `RUNNING`, `POST .../sign` → `COMPLETED/SIGNED`. Воркфлоу `application-900002`
  после `./run.sh restart backend` остался `RUNNING` и завершился по сигналу.
  `POST .../signal-with-start` на отсутствующем воркфлоу сразу довёл его до
  `COMPLETED/SIGNED`. Эндпоинт временный, включается `APP_PIPELINE_SMOKE_ENABLED=true`
  (в compose включён) и исчезнет в тикете 23.

  **Команды.** `./run.sh up` — стенд; `./scripts/temporal-smoke.sh` — смоук с рестартом
  backend; `./scripts/test-backend.sh -B verify` — тесты, ArchUnit и Spotless;
  `./backend/mvnw -B -f backend/pom.xml -pl modules/pipeline/pipeline-adapter-temporal
  -am test` — только тесты воркфлоу (без контейнеров).
