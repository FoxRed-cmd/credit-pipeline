-- Оптимистичная блокировка переходов (ADR 0018 §4): версия строки заявки.
-- Гонку таймера истечения и подписи/отказа разрешает JPA: проигравшая транзакция
-- получает OptimisticLockingFailureException и откатывается целиком, вместе с историей.
ALTER TABLE applications.credit_applications
  ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
