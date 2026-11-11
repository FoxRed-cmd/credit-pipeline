package fixtures.documents.domain;

import jakarta.persistence.Entity;

/** Нарушитель: домен документов не должен зависеть от JPA. */
@Entity
public class DomainUsesJpaFixture {}
