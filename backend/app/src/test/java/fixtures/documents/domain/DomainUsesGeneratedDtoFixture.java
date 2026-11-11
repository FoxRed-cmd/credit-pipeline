package fixtures.documents.domain;

import ru.vivt.creditpipeline.api.model.DocumentDto;

/** Нарушитель: домен документов не должен зависеть от сгенерированного контракта. */
public class DomainUsesGeneratedDtoFixture {

    private DocumentDto dto;
}
