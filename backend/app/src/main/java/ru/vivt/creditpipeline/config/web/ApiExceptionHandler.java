package ru.vivt.creditpipeline.config.web;

import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import ru.vivt.creditpipeline.accounts.api.error.AccountNotFoundException;
import ru.vivt.creditpipeline.accounts.api.error.EmailAlreadyTakenException;
import ru.vivt.creditpipeline.accounts.api.error.EmailChangeTokenExpiredException;
import ru.vivt.creditpipeline.accounts.api.error.EmailChangeTokenInvalidException;
import ru.vivt.creditpipeline.accounts.api.error.EmailChangeTokenUsedException;
import ru.vivt.creditpipeline.accounts.api.error.KeycloakUnavailableException;
import ru.vivt.creditpipeline.api.model.FieldError;
import ru.vivt.creditpipeline.applications.api.error.ApplicationNotFoundException;
import ru.vivt.creditpipeline.applications.api.error.BorrowerProfileRequiredException;
import ru.vivt.creditpipeline.applications.api.error.DocumentsRequiredException;
import ru.vivt.creditpipeline.applications.api.error.IdentityVerificationRequiredException;
import ru.vivt.creditpipeline.applications.api.error.InvalidStatusTransitionException;
import ru.vivt.creditpipeline.applications.api.error.OfferExpiredException;
import ru.vivt.creditpipeline.clients.api.error.ProfileLockedException;
import ru.vivt.creditpipeline.clients.api.error.ProfileRequiredException;
import ru.vivt.creditpipeline.decision.api.error.ContractNotFoundException;
import ru.vivt.creditpipeline.documents.api.error.DocumentNotFoundException;
import ru.vivt.creditpipeline.documents.api.error.DocumentStorageException;
import ru.vivt.creditpipeline.documents.api.error.DocumentTooLargeException;
import ru.vivt.creditpipeline.documents.api.error.PassportNotRecognizedException;
import ru.vivt.creditpipeline.documents.api.error.UnsupportedMediaTypeException;
import ru.vivt.creditpipeline.identity.api.error.OtpInvalidException;
import ru.vivt.creditpipeline.identity.api.error.OtpRateLimitedException;
import ru.vivt.creditpipeline.identity.api.error.ReauthenticationRequiredException;
import ru.vivt.creditpipeline.notifications.usecase.error.DeliveryNotFoundException;
import ru.vivt.creditpipeline.notifications.usecase.error.DeliveryNotRetryableException;
import ru.vivt.creditpipeline.notifications.usecase.error.NotificationNotFoundException;
import ru.vivt.creditpipeline.sharedkernel.FieldValidationException;
import ru.vivt.creditpipeline.sharedkernel.ForbiddenOperationException;

/** Переводит доменные ошибки в ProblemDetail с машинным {@code type}. */
@RestControllerAdvice
class ApiExceptionHandler {

    private static final Logger LOG = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler(FieldValidationException.class)
    ResponseEntity<ProblemDetail> validationFailed(FieldValidationException exception) {
        ProblemDetail problem = validationProblem("Запрос не прошёл проверку полей");
        problem.setProperty(
                "errors",
                exception.getFieldErrors().entrySet().stream()
                        .map(entry -> new FieldError(entry.getKey(), entry.getValue()))
                        .toList());
        return response(problem);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ProblemDetail> beanValidationFailed(MethodArgumentNotValidException exception) {
        List<FieldError> errors = exception.getBindingResult().getFieldErrors().stream()
                .map(error -> new FieldError(
                        error.getField(),
                        error.getDefaultMessage() == null ? "Некорректное значение" : error.getDefaultMessage()))
                .toList();
        ProblemDetail problem = validationProblem("Запрос не прошёл проверку полей");
        problem.setProperty("errors", errors);
        return response(problem);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<ProblemDetail> unreadableBody(HttpMessageNotReadableException exception) {
        return response(validationProblem("Тело запроса не удалось разобрать как JSON"));
    }

    @ExceptionHandler(ProfileRequiredException.class)
    ResponseEntity<ProblemDetail> profileRequired(ProfileRequiredException exception) {
        ProblemDetail problem = ApiProblems.problem(
                HttpStatus.CONFLICT,
                "/errors/profile-required",
                "Требуется профиль клиента",
                "Заполните профиль клиента, чтобы создавать заявки");
        problem.setProperty("profileUrl", "/profile");
        return response(problem);
    }

    @ExceptionHandler(ProfileLockedException.class)
    ResponseEntity<ProblemDetail> profileLocked(ProfileLockedException exception) {
        return response(ApiProblems.problem(
                HttpStatus.CONFLICT, "/errors/profile-locked", "Профиль заблокирован", exception.getMessage()));
    }

    @ExceptionHandler(BorrowerProfileRequiredException.class)
    ResponseEntity<ProblemDetail> borrowerProfileRequired(BorrowerProfileRequiredException exception) {
        return response(ApiProblems.problem(
                HttpStatus.CONFLICT,
                "/errors/borrower-profile-required",
                "Требуется анкета заёмщика",
                exception.getMessage()));
    }

    @ExceptionHandler(DocumentsRequiredException.class)
    ResponseEntity<ProblemDetail> documentsRequired(DocumentsRequiredException exception) {
        ProblemDetail problem = ApiProblems.problem(
                HttpStatus.CONFLICT,
                "/errors/documents-required",
                "Требуется полный пакет документов",
                exception.getMessage());
        problem.setProperty("missingDocuments", exception.missingTypes());
        return response(problem);
    }

    @ExceptionHandler(InvalidStatusTransitionException.class)
    ResponseEntity<ProblemDetail> invalidStatusTransition(InvalidStatusTransitionException exception) {
        return response(ApiProblems.problem(
                HttpStatus.CONFLICT,
                "/errors/invalid-status-transition",
                "Недопустимый переход статуса",
                exception.getMessage()));
    }

    @ExceptionHandler(OfferExpiredException.class)
    ResponseEntity<ProblemDetail> offerExpired(OfferExpiredException exception) {
        return response(ApiProblems.problem(
                HttpStatus.CONFLICT, "/errors/offer-expired", "Срок одобрения истёк", exception.getMessage()));
    }

    /**
     * Конфликт версий — штатный исход гонки переходов, а не сбой сервера. Возвращаем
     * {@code 409}, а не текущую карточку: намерение клиента (подписать, отказаться,
     * отправить) после чужого перехода может быть уже недопустимым, и {@code 200} выдал бы
     * невыполненное действие за успешное. Клиент перечитывает карточку и решает заново.
     */
    @ExceptionHandler(OptimisticLockingFailureException.class)
    ResponseEntity<ProblemDetail> concurrentModification(OptimisticLockingFailureException exception) {
        LOG.debug("Конфликт версий при сохранении", exception);
        return response(ApiProblems.problem(
                HttpStatus.CONFLICT,
                "/errors/concurrent-modification",
                "Данные изменены параллельно",
                "Данные изменены другим действием; обновите и повторите"));
    }

    @ExceptionHandler(IdentityVerificationRequiredException.class)
    ResponseEntity<ProblemDetail> identityVerificationRequired(IdentityVerificationRequiredException exception) {
        return response(ApiProblems.problem(
                HttpStatus.CONFLICT,
                "/errors/identity-verification-required",
                "Требуется подтверждение личности",
                exception.getMessage()));
    }

    @ExceptionHandler(ReauthenticationRequiredException.class)
    ResponseEntity<ProblemDetail> reauthenticationRequired(ReauthenticationRequiredException exception) {
        return response(ApiProblems.problem(
                HttpStatus.CONFLICT,
                "/errors/reauthentication-required",
                "Требуется повторный вход",
                exception.getMessage()));
    }

    @ExceptionHandler(OtpInvalidException.class)
    ResponseEntity<ProblemDetail> otpInvalid(OtpInvalidException exception) {
        ProblemDetail problem = ApiProblems.problem(
                HttpStatus.BAD_REQUEST, "/errors/otp-invalid", "Неверный код", exception.getMessage());
        problem.setProperty("attemptsLeft", exception.attemptsLeft());
        return response(problem);
    }

    @ExceptionHandler(OtpRateLimitedException.class)
    ResponseEntity<ProblemDetail> otpRateLimited(OtpRateLimitedException exception) {
        return response(ApiProblems.problem(
                HttpStatus.TOO_MANY_REQUESTS,
                "/errors/otp-rate-limited",
                "Слишком много запросов",
                exception.getMessage()));
    }

    @ExceptionHandler(ApplicationNotFoundException.class)
    ResponseEntity<ProblemDetail> notFound(ApplicationNotFoundException exception) {
        return response(ApiProblems.problem(
                HttpStatus.NOT_FOUND, "/errors/not-found", "Заявка не найдена", exception.getMessage()));
    }

    @ExceptionHandler(DocumentNotFoundException.class)
    ResponseEntity<ProblemDetail> documentNotFound(DocumentNotFoundException exception) {
        return response(ApiProblems.problem(
                HttpStatus.NOT_FOUND, "/errors/not-found", "Документ не найден", exception.getMessage()));
    }

    @ExceptionHandler(ContractNotFoundException.class)
    ResponseEntity<ProblemDetail> contractNotFound(ContractNotFoundException exception) {
        return response(ApiProblems.problem(
                HttpStatus.NOT_FOUND, "/errors/not-found", "Договор не найден", exception.getMessage()));
    }

    @ExceptionHandler(NotificationNotFoundException.class)
    ResponseEntity<ProblemDetail> notificationNotFound(NotificationNotFoundException exception) {
        return response(ApiProblems.problem(
                HttpStatus.NOT_FOUND, "/errors/not-found", "Уведомление не найдено", exception.getMessage()));
    }

    @ExceptionHandler(DeliveryNotFoundException.class)
    ResponseEntity<ProblemDetail> deliveryNotFound(DeliveryNotFoundException exception) {
        return response(ApiProblems.problem(
                HttpStatus.NOT_FOUND, "/errors/not-found", "Доставка не найдена", exception.getMessage()));
    }

    @ExceptionHandler(DeliveryNotRetryableException.class)
    ResponseEntity<ProblemDetail> deliveryNotRetryable(DeliveryNotRetryableException exception) {
        return response(ApiProblems.problem(
                HttpStatus.CONFLICT,
                "/errors/delivery-not-retryable",
                "Повтор доставки невозможен",
                exception.getMessage()));
    }

    @ExceptionHandler(AccountNotFoundException.class)
    ResponseEntity<ProblemDetail> accountNotFound(AccountNotFoundException exception) {
        return response(ApiProblems.problem(
                HttpStatus.NOT_FOUND, "/errors/not-found", "Учётная запись не найдена", exception.getMessage()));
    }

    /** Адрес занят: это конфликт с чужими данными, а не ошибка формата поля. */
    @ExceptionHandler(EmailAlreadyTakenException.class)
    ResponseEntity<ProblemDetail> emailAlreadyTaken(EmailAlreadyTakenException exception) {
        return response(ApiProblems.problem(
                HttpStatus.CONFLICT, "/errors/email-already-taken", "Адрес уже занят", exception.getMessage()));
    }

    @ExceptionHandler(EmailChangeTokenInvalidException.class)
    ResponseEntity<ProblemDetail> emailChangeTokenInvalid(EmailChangeTokenInvalidException exception) {
        return response(ApiProblems.problem(
                HttpStatus.BAD_REQUEST,
                "/errors/email-change-token-invalid",
                "Ссылка недействительна",
                exception.getMessage()));
    }

    @ExceptionHandler(EmailChangeTokenExpiredException.class)
    ResponseEntity<ProblemDetail> emailChangeTokenExpired(EmailChangeTokenExpiredException exception) {
        return response(ApiProblems.problem(
                HttpStatus.GONE, "/errors/email-change-token-expired", "Срок ссылки истёк", exception.getMessage()));
    }

    @ExceptionHandler(EmailChangeTokenUsedException.class)
    ResponseEntity<ProblemDetail> emailChangeTokenUsed(EmailChangeTokenUsedException exception) {
        return response(ApiProblems.problem(
                HttpStatus.GONE, "/errors/email-change-token-used", "Ссылка уже использована", exception.getMessage()));
    }

    @ExceptionHandler(KeycloakUnavailableException.class)
    ResponseEntity<ProblemDetail> keycloakUnavailable(KeycloakUnavailableException exception) {
        LOG.warn("Admin API Keycloak недоступен", exception);
        return response(ApiProblems.problem(
                HttpStatus.SERVICE_UNAVAILABLE,
                "/errors/keycloak-unavailable",
                "Управление учётными записями недоступно",
                "Keycloak не отвечает; повторите действие позже"));
    }

    @ExceptionHandler({MaxUploadSizeExceededException.class, DocumentTooLargeException.class})
    ResponseEntity<ProblemDetail> documentTooLarge(Exception exception) {
        return response(ApiProblems.problem(
                HttpStatus.CONTENT_TOO_LARGE,
                "/errors/document-too-large",
                "Файл слишком большой",
                "Максимальный размер документа — 10 МБ"));
    }

    @ExceptionHandler(UnsupportedMediaTypeException.class)
    ResponseEntity<ProblemDetail> unsupportedMediaType(UnsupportedMediaTypeException exception) {
        return response(ApiProblems.problem(
                HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                "/errors/unsupported-media-type",
                "Неподдерживаемый тип файла",
                exception.getMessage()));
    }

    @ExceptionHandler(PassportNotRecognizedException.class)
    ResponseEntity<ProblemDetail> passportNotRecognized(PassportNotRecognizedException exception) {
        return response(ApiProblems.problem(
                HttpStatus.UNPROCESSABLE_CONTENT,
                "/errors/passport-not-recognized",
                "Паспорт не распознан",
                exception.getMessage() + "; заполните поля вручную"));
    }

    @ExceptionHandler(DocumentStorageException.class)
    ResponseEntity<ProblemDetail> documentStorageUnavailable(DocumentStorageException exception) {
        LOG.warn("Документ не сохранён в хранилище", exception);
        return response(ApiProblems.problem(
                HttpStatus.SERVICE_UNAVAILABLE,
                "/errors/storage-unavailable",
                "Хранилище документов недоступно",
                "Повторите загрузку позже"));
    }

    @ExceptionHandler({AccessDeniedException.class, ForbiddenOperationException.class})
    ResponseEntity<ProblemDetail> accessDenied(RuntimeException exception) {
        return response(ApiProblems.forbidden());
    }

    private static ProblemDetail validationProblem(String detail) {
        return ApiProblems.problem(HttpStatus.BAD_REQUEST, "/errors/validation-failed", "Ошибка валидации", detail);
    }

    private static ResponseEntity<ProblemDetail> response(ProblemDetail problem) {
        return ResponseEntity.status(problem.getStatus())
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(problem);
    }
}
