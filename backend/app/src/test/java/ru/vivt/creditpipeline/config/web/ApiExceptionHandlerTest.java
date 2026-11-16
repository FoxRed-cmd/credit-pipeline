package ru.vivt.creditpipeline.config.web;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import ru.vivt.creditpipeline.clients.api.error.ProfileLockedException;
import ru.vivt.creditpipeline.documents.api.error.PassportNotRecognizedException;

/**
 * Конфликт версий — ожидаемый исход гонки переходов, а не серверная ошибка: REST отвечает
 * {@code 409} с машинным типом, чтобы клиент перечитал карточку (ADR 0018 §4, тикет 25).
 */
class ApiExceptionHandlerTest {

    @Test
    void concurrentTransitionIsConflictWithMachineType() {
        var response = new ApiExceptionHandler()
                .concurrentModification(new OptimisticLockingFailureException("Строка изменена параллельно"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        ProblemDetail problem = response.getBody();
        assertThat(problem).isNotNull();
        assertThat(problem.getType()).hasToString("/errors/concurrent-modification");
        assertThat(problem.getTitle()).isNotBlank();
        assertThat(problem.getDetail()).isNotBlank();
    }

    @Test
    void lockedProfileIsConflictWithMachineType() {
        var response = new ApiExceptionHandler().profileLocked(new ProfileLockedException());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        ProblemDetail problem = response.getBody();
        assertThat(problem).isNotNull();
        assertThat(problem.getType()).hasToString("/errors/profile-locked");
        assertThat(problem.getTitle()).isEqualTo("Профиль заблокирован");
        assertThat(problem.getDetail()).contains("через банк");
    }

    @Test
    void unrecognizedPassportIsUnprocessableEntityWithMachineType() {
        var response = new ApiExceptionHandler().passportNotRecognized(new PassportNotRecognizedException());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
        ProblemDetail problem = response.getBody();
        assertThat(problem).isNotNull();
        assertThat(problem.getType()).hasToString("/errors/passport-not-recognized");
        assertThat(problem.getTitle()).isEqualTo("Паспорт не распознан");
        assertThat(problem.getDetail()).contains("вручную");
    }
}
