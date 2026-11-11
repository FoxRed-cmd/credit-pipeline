package fixtures.usecase;

import fixtures.adapter.persistence.PersistenceFixture;

/** Нарушитель: приложение зависит от адаптера. */
public class UsecaseUsesAdapterFixture {

    private final PersistenceFixture persistence = new PersistenceFixture();
}
