package fixtures.documents.domain;

import org.hibernate.annotations.Immutable;

/** Нарушитель: домен документов не должен зависеть от Hibernate. */
@Immutable
public class DomainUsesHibernateFixture {}
