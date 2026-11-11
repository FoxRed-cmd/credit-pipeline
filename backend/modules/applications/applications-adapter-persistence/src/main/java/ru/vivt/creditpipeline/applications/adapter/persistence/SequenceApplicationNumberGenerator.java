package ru.vivt.creditpipeline.applications.adapter.persistence;

import java.time.Clock;
import java.time.Year;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.applications.usecase.port.out.ApplicationNumberGenerator;

/** Номер заявки из последовательности года: {@code КЗ-2026-000123}. */
@Component
class SequenceApplicationNumberGenerator implements ApplicationNumberGenerator {

    private final JdbcTemplate jdbc;
    private final Clock clock;

    SequenceApplicationNumberGenerator(JdbcTemplate jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    @Override
    public String next() {
        Long value = jdbc.queryForObject("select nextval('applications.credit_application_number_seq')", Long.class);
        long number = value == null ? 1 : value;
        return "КЗ-%d-%06d".formatted(Year.now(clock).getValue(), number);
    }
}
