package ru.vivt.creditpipeline.documents.usecase.port.out;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import ru.vivt.creditpipeline.documents.domain.model.Document;
import ru.vivt.creditpipeline.documents.domain.model.DocumentType;

/** Хранилище метаданных документов; реализуется persistence-адаптером. */
public interface DocumentRepository {

    /** Сохраняет новый документ и возвращает его с присвоенным идентификатором. */
    Document save(Document document);

    /** Проставляет документу заявки ссылку на профильный оригинал (копию в библиотеке). */
    void linkToProfileDocument(long documentId, long profileDocumentId);

    Optional<Document> findByIdAndApplicationId(long documentId, long applicationId);

    /** Копия конкретного документа профиля в заявке, если её уже подтягивали. */
    Optional<Document> findByApplicationIdAndSourceProfileDocumentId(long applicationId, long sourceProfileDocumentId);

    /** Документы заявки в порядке загрузки. */
    List<Document> findByApplicationId(long applicationId);

    Set<DocumentType> findDocTypes(long applicationId);

    void delete(Document document);
}
