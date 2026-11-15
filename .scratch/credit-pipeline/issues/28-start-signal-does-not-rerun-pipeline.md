# 28: Стартовый сигнал не должен перезапускать конвейер

**What to build:** первый проход конвейера выполняется один раз: `documentsUploaded`, которым
`signalWithStart` запускает воркфлоу, относится к запуску, а не к повторной загрузке документов.

**Blocked by:** —

**Status:** resolved

- [x] `ApplicationWorkflowImpl` гасит стартовый `documentsUploaded` до первого прохода
- [x] Правка закрыта `Workflow.getVersion`: запущенные до неё экземпляры доигрывают историю
      по-старому и не падают на недетерминизме
- [x] ADR 0018 §1 дополнен пометкой: стартовый сигнал — не повторная загрузка
- [x] Тесты: по `signalWithStart` каждый шаг вызывается один раз, а resubmit после
      `NEEDS_DOCUMENTS` по-прежнему проверяет пакет заново
- [x] `ApplicationWorkflowTest` и `TemporalCommandSenderTest` зелёные

## Комментарии

- 2026-11-15: найдено по истории выполнения `application-10`
  (`fd7f894f-0912-4dbb-858f-08465b3e35ba`). В истории после `applyDecision` → `UNDER_REVIEW`
  видно второй проход: `checkDocumentPackage` → `COMPLETE`, `runScoring` → `NOT_APPLICABLE`,
  `applyDecision` → `UNDER_REVIEW`.

  **Причина.** Команда `SUBMITTED` доставляется через `signalWithStart`, поэтому
  `WorkflowExecutionSignaled(documentsUploaded)` попадает в первую задачу вместе со стартом.
  Обработчик поднимал флаг `documentsUploaded`, а `waitForDocuments` его не потребляет, когда
  пакет сразу полный: флаг доживал до ожидания в `UNDER_REVIEW`, где означает «специалист
  запросил документы, клиент их догрузил». Ожидание просыпалось сразу и запускало весь
  конвейер заново. Тот же флаг будил первое ожидание в `NEEDS_DOCUMENTS` — пакет проверялся
  дважды подряд без загрузки документов.

  **Побочных эффектов не было** — шаги идемпотентны (`checkDocumentPackage` возвращает
  текущее состояние, `runScoring` — `NOT_APPLICABLE`, `AutomaticDecisionService` возвращает
  уже принятое решение), — но история заявки вводила в заблуждение и тратились лишние
  активности и задачи воркфлоу.

  **Исправление.** Стартовый флаг гасится в начале `run()`. SDK гарантирует порядок
  «initialize → обработчик сигнала → тело воркфлоу»
  (`io.temporal.internal.sync.SyncWorkflow`, комментарий у `DeterministicRunner.newRunner`),
  поэтому стартовый сигнал уже поднят и сбрасывается до первого прохода. Отдельный сигнал
  для старта не нужен: атомарность `signalWithStart` (`REJECT_DUPLICATE`, один Workflow ID)
  сохраняется, а `documentsUploaded` для resubmit после `NEEDS_DOCUMENTS` работает как раньше.

  **Уже запущенные экземпляры.** Правка убирает три команды из второго прохода, поэтому на
  старых историях реплей разошёлся бы с записанным: смена закрыта
  `Workflow.getVersion("ignore-kickoff-documents-uploaded", DEFAULT_VERSION, 1)`. Экземпляры,
  запущенные до правки (в том числе `application-10` из тикета), получают `DEFAULT_VERSION` и
  доигрывают историю по-старому; новые запуски получают версию 1 и исправленное поведение.
  Ветку с `DEFAULT_VERSION` можно удалить, когда в очереди не останется старых запусков.

  **Известное ограничение.** `documentsUploaded` остаётся общим сигналом для старта и
  resubmit, а outbox доставляет команды at-least-once. Повторная доставка `SUBMITTED`
  (падение релея между отправкой и коммитом отметки `SENT`) после первого прохода может
  снова разбудить ожидание в `UNDER_REVIEW` и запустить лишний проход — шаги идемпотентны, но
  работа напрасная. Отдельная версия это не лечит: нужен идентификатор команды в payload
  сигнала и дедупликация в воркфлоу. Вынесено за рамки тикета.

  **Тесты.** `kickOffSignalStartsThePipelineOnlyOnce` (каждый шаг по разу),
  `kickOffSignalDoesNotRepeatThePackageCheckWhenDocumentsAreMissing` (стартовый сигнал не
  перепроверяет пакет, настоящий resubmit — перепроверяет). Оба падают без правки и на
  ветке `DEFAULT_VERSION`.
