package fixtures.domain;

import org.hibernate.annotations.Immutable;

/** Нарушитель: домен не должен зависеть от Hibernate, даже если это не {@code jakarta.persistence}. */
@Immutable
public class DomainUsesHibernateFixture {}
