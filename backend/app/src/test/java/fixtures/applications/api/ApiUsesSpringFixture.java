package fixtures.applications.api;

import org.springframework.context.ApplicationEventPublisher;

/** Нарушитель: листовой {@code -api} не должен зависеть от Spring. */
public class ApiUsesSpringFixture {

    private ApplicationEventPublisher publisher;
}
