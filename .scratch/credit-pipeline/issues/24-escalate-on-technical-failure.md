# 24: Эскалация технического сбоя шага

**What to build:** после исчерпания попыток шага заявка уходит в `UNDER_REVIEW` системным
переходом `ESCALATE`, причина пишется в историю и аудит, воркфлоу ждёт решения офицера.

**Blocked by:** 23

**Status:** ready-for-agent

- [ ] `ApplicationEvent.ESCALATE` и два перехода в `ApplicationTransitions`:
      `DOCUMENT_CHECK → UNDER_REVIEW`, `SCORING → UNDER_REVIEW`
- [ ] Политика ретраев активностей: 5 попыток, экспоненциальный backoff,
      `doNotRetry` для `InvalidStatusTransitionException` и `IllegalArgumentException`
- [ ] Активность `escalate` и use case; комментарий истории без стектрейсов и PII
- [ ] Воркфлоу ловит `ActivityFailure`, эскалирует и ждёт `officerDecision`
- [ ] `OptimisticLockingFailureException` не эскалируется: перечитать и повторить один раз
- [ ] Тесты: шаг падает 5 раз → `UNDER_REVIEW`; офицер делает `rerunScoring` → шаг
      повторяется; история и аудит содержат причину
- [ ] Сверить код с §3.1 спеки 01 и диаграммой состояний
