package fixtures.domain;

import fixtures.usecase.UsecaseFixture;

/** Нарушитель: домен смотрит в прикладной слой. */
public class DomainUsesUsecaseFixture {

    private final UsecaseFixture usecase = new UsecaseFixture();
}
