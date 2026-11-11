package fixtures.adapter.web.mapper;

import fixtures.adapter.persistence.entity.PersistenceEntity;

/** Нарушитель: web-маппер ходит в persistence-сущность напрямую. */
public class WebMapperUsesPersistenceEntityFixture {

    private final PersistenceEntity entity = new PersistenceEntity();
}
