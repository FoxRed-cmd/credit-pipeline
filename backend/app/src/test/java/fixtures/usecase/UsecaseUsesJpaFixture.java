package fixtures.usecase;

import jakarta.persistence.Entity;

/** Нарушитель: сценарий не должен зависеть от JPA-аннотаций. */
@Entity
public class UsecaseUsesJpaFixture {}
