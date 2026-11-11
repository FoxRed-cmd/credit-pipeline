package fixtures.adapter.web;

import fixtures.repository.RepositoryFixture;

/** Нарушитель: web-адаптер ходит в репозиторий напрямую. */
public class WebFixture {

    private final RepositoryFixture repository = new RepositoryFixture();
}
