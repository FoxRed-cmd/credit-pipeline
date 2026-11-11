package fixtures.domain;

import ru.vivt.creditpipeline.applications.api.error.ApplicationNotFoundException;

/** Нарушитель: домен зависит от публичного контракта модуля. */
public class DomainUsesModuleContractFixture {

    @SuppressWarnings("unused")
    private ApplicationNotFoundException error;
}
