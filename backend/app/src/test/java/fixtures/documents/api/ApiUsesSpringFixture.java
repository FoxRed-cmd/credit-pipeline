package fixtures.documents.api;

import org.springframework.context.ApplicationEventPublisher;

/** Нарушитель: листовой {@code documents-api} не должен зависеть от Spring. */
public class ApiUsesSpringFixture {

    private ApplicationEventPublisher publisher;
}
