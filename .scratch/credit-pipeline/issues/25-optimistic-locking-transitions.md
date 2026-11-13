# 25: Оптимистичная блокировка переходов

**What to build:** гонка таймера истечения и подписи/отказа разрешается версией: ровно один
переход применяется, история и аудит согласованы.

**Blocked by:** 07

**Status:** ready-for-agent

- [ ] V3002: `version BIGINT NOT NULL DEFAULT 0` в `applications.credit_applications`
- [ ] `@Version` в `CreditApplicationEntity`; версия не протекает в доменный record
- [ ] `OptimisticLockingFailureException`: REST → `409` или перечитать и вернуть текущую
      карточку; таймер → no-op
- [ ] Тест: две транзакции из `APPROVED` (`sign` и `expireOffer`) — один переход, одна
      строка истории
- [ ] Тест: двойной `submit` не создаёт второй переход
- [ ] Проверить, что проигравшая транзакция откатывает и строку истории
