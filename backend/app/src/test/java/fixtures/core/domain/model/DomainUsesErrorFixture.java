package fixtures.core.domain.model;

import ru.vivt.creditpipeline.applications.api.error.ApplicationNotFoundException;

/** Нарушитель: домен зависит от публичного контракта ошибок. */
public class DomainUsesErrorFixture {

    @SuppressWarnings("unused")
    private ApplicationNotFoundException error;
}
