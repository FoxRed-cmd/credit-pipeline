package ru.vivt.creditpipeline.decision.adapter.persistence;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.decision.usecase.port.out.ContractNumberGenerator;

/** Номер договора из последовательности года: {@code ДК-2026-000123}. */
@Component
class SequenceContractNumberGenerator implements ContractNumberGenerator {

    private final JdbcTemplate jdbc;

    SequenceContractNumberGenerator(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public String next(int year) {
        Long value = jdbc.queryForObject("select nextval('decision.credit_contract_number_seq')", Long.class);
        long number = value == null ? 1 : value;
        return "ДК-%d-%06d".formatted(year, number);
    }
}
