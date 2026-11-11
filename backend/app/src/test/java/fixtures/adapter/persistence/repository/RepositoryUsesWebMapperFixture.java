package fixtures.adapter.persistence.repository;

import fixtures.adapter.web.mapper.WebMapperFixture;

/** Нарушитель: persistence-репозиторий зависит от web-маппера. */
public class RepositoryUsesWebMapperFixture {

    private final WebMapperFixture mapper = new WebMapperFixture();
}
