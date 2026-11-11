package fixtures.usecase;

import org.springframework.data.domain.Sort;

/** Нарушитель: сценарий знает про Spring Data. */
public class UsecaseUsesSpringDataFixture {

    private final Sort sort = Sort.by("createdAt");
}
