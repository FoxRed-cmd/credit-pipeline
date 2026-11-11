package fixtures.adapter.event;

import fixtures.adapter.security.SecurityFixture;

/** Нарушитель: event-адаптер зависит от security-адаптера. */
public class EventUsesSecurityFixture {

    private final SecurityFixture security = new SecurityFixture();
}
