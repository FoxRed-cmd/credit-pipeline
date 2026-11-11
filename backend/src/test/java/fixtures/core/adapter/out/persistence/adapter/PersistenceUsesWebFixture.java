package fixtures.core.adapter.out.persistence.adapter;

import fixtures.core.adapter.in.web.WebFixture;

/** Нарушитель: persistence-адаптер зависит от web-адаптера. */
public class PersistenceUsesWebFixture {

    private final WebFixture web = new WebFixture();
}
