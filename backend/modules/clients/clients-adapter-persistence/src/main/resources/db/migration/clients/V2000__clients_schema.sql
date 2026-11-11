-- Схема модуля клиентов: профиль физического лица (ADR 0017).
-- user_id ссылается на accounts.users только по значению, без внешнего ключа.
CREATE SCHEMA IF NOT EXISTS clients;

CREATE TABLE clients.clients (
  id BIGSERIAL PRIMARY KEY,
  user_id BIGINT NOT NULL UNIQUE,
  last_name VARCHAR(100) NOT NULL,
  first_name VARCHAR(100) NOT NULL,
  middle_name VARCHAR(100),
  birth_date DATE NOT NULL,
  phone VARCHAR(20) NOT NULL,
  passport_series CHAR(4) NOT NULL,
  passport_number CHAR(6) NOT NULL,
  documents_verified_at TIMESTAMP WITH TIME ZONE,
  CONSTRAINT uq_clients_passport UNIQUE (passport_series, passport_number)
);
