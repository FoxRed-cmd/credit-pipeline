package ru.vivt.creditpipeline.core.internal;

import java.time.Clock;
import java.time.Year;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/** Номер заявки из последовательности года: {@code КЗ-2026-000123}. */
@Component
class ApplicationNumberGenerator {

    private final JdbcTemplate jdbc;
    private final Clock clock;

    ApplicationNumberGenerator(JdbcTemplate jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    String next() {
        Long value = jdbc.queryForObject("select nextval('credit_application_number_seq')", Long.class);
        long number = value == null ? 1 : value;
        return "КЗ-%d-%06d".formatted(Year.now(clock).getValue(), number);
    }
}
