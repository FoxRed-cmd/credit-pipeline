package fixtures.adapter.persistence;

import fixtures.adapter.web.WebFixture;

/** Нарушитель: persistence-адаптер зависит от web-адаптера. */
public class PersistenceUsesWebFixture {

    private final WebFixture web = new WebFixture();
}
