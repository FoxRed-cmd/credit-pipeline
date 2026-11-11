package fixtures.domain;

import fixtures.adapter.web.WebFixture;

/** Нарушитель: домен знает о web-слое. */
public class DomainUsesWebFixture {

    private final WebFixture web = new WebFixture();
}
