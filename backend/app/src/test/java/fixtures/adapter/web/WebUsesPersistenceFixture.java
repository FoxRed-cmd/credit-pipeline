package fixtures.adapter.web;

import fixtures.adapter.persistence.PersistenceFixture;

/** Нарушитель: web-адаптер ходит в persistence-адаптер напрямую. */
public class WebUsesPersistenceFixture {

    private final PersistenceFixture persistence = new PersistenceFixture();
}
