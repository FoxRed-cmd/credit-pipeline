package fixtures.core.application.service;

import fixtures.core.adapter.out.persistence.adapter.PersistenceFixture;

/** Нарушитель: приложение зависит от адаптера. */
public class ApplicationUsesAdapterFixture {

    private final PersistenceFixture persistence = new PersistenceFixture();
}
