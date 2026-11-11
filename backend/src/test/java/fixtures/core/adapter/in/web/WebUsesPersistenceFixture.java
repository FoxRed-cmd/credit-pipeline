package fixtures.core.adapter.in.web;

import fixtures.core.adapter.out.persistence.adapter.PersistenceFixture;

/** Нарушитель: web-адаптер ходит в persistence-адаптер напрямую. */
public class WebUsesPersistenceFixture {

    private final PersistenceFixture persistence = new PersistenceFixture();
}
