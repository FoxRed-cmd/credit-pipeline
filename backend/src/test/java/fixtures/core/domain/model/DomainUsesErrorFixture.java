package fixtures.core.domain.model;

import ru.vivt.creditpipeline.core.error.FieldValidationException;

/** Нарушитель: домен зависит от публичного контракта ошибок. */
public class DomainUsesErrorFixture {

    @SuppressWarnings("unused")
    private FieldValidationException error;
}
