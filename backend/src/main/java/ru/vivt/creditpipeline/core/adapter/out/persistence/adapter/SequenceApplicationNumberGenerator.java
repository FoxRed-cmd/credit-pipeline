package ru.vivt.creditpipeline.core.adapter.out.persistence.adapter;

import java.time.Clock;
import java.time.Year;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import ru.vivt.creditpipeline.core.application.port.out.ApplicationNumberGenerator;

/** Номер заявки из последовательности года: {@code КЗ-2026-000123}. */
@Component
public class SequenceApplicationNumberGenerator implements ApplicationNumberGenerator {

    private final JdbcTemplate jdbc;
    private final Clock clock;

    public SequenceApplicationNumberGenerator(JdbcTemplate jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    @Override
    public String next() {
        Long value = jdbc.queryForObject("select nextval('credit_application_number_seq')", Long.class);
        long number = value == null ? 1 : value;
        return "КЗ-%d-%06d".formatted(Year.now(clock).getValue(), number);
    }
}
