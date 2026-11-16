package ru.vivt.creditpipeline.documents.usecase.port.in;

import ru.vivt.creditpipeline.documents.domain.model.RecognizedPassport;

/** Распознавание загруженного скана паспорта для предзаполнения профиля. */
public interface RecognizePassport {

    /**
     * Читает скан из хранилища и разбирает поля. Документ должен принадлежать текущему
     * клиенту, быть паспортом в JPEG/PNG, а профиль — не заблокированным (ADR 0022).
     *
     * @throws ru.vivt.creditpipeline.documents.api.error.DocumentNotFoundException если документа нет или он чужой
     * @throws ru.vivt.creditpipeline.clients.api.error.ProfileLockedException    если профиль заблокирован
     * @throws ru.vivt.creditpipeline.documents.api.error.PassportNotRecognizedException если текст не прочитан
     */
    RecognizedPassport recognize(long documentId);
}
