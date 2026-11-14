-- Договоры модуля решений (спека 02 §2.9): условия из одобренного решения, график не хранится.
CREATE SEQUENCE decision.credit_contract_number_seq START WITH 1 INCREMENT BY 1;

CREATE TABLE decision.credit_contracts (
  id BIGSERIAL PRIMARY KEY,
  application_id BIGINT NOT NULL UNIQUE,
  decision_id BIGINT NOT NULL UNIQUE REFERENCES decision.credit_decisions (id),
  contract_number VARCHAR(32) NOT NULL UNIQUE,
  amount NUMERIC(12, 2) NOT NULL CHECK (amount > 0),
  monthly_payment NUMERIC(12, 2) NOT NULL CHECK (monthly_payment > 0),
  term_months SMALLINT NOT NULL CHECK (term_months BETWEEN 6 AND 84),
  interest_rate NUMERIC(5, 2) NOT NULL CHECK (interest_rate > 0),
  first_payment_date DATE NOT NULL,
  created_at TIMESTAMP WITH TIME ZONE NOT NULL,
  signed_at TIMESTAMP WITH TIME ZONE
);
