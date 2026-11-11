-- Схема модуля учётных записей: пользователи и сотрудники (ADR 0017).
CREATE SCHEMA IF NOT EXISTS accounts;

CREATE TABLE accounts.users (
  id BIGSERIAL PRIMARY KEY,
  keycloak_id UUID NOT NULL UNIQUE,
  email VARCHAR(255) NOT NULL UNIQUE,
  created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now()
);

CREATE TABLE accounts.employees (
  id BIGSERIAL PRIMARY KEY,
  user_id BIGINT NOT NULL UNIQUE REFERENCES accounts.users (id),
  last_name VARCHAR(100) NOT NULL,
  first_name VARCHAR(100) NOT NULL,
  middle_name VARCHAR(100),
  position VARCHAR(100) NOT NULL
);
