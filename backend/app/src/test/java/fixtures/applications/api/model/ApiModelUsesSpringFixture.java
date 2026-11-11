package fixtures.applications.api.model;

import org.springframework.context.ApplicationEventPublisher;

/** Нарушитель: {@code api.model} не должен зависеть от Spring. */
public class ApiModelUsesSpringFixture {

    private ApplicationEventPublisher publisher;
}
