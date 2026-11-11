package fixtures.core.application.service;

import org.springframework.data.domain.Sort;

/** Нарушитель: сценарий знает про Spring Data. */
public class ApplicationUsesSpringDataFixture {

    private final Sort sort = Sort.by("createdAt");
}
