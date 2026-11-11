package fixtures.core.domain.model;

import fixtures.core.application.service.ApplicationFixture;

/** Нарушитель: домен смотрит в прикладной слой. */
public class DomainUsesApplicationFixture {

    private final ApplicationFixture application = new ApplicationFixture();
}
