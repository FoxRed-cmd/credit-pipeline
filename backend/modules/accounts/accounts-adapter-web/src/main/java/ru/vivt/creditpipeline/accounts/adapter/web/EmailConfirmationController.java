package ru.vivt.creditpipeline.accounts.adapter.web;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;
import ru.vivt.creditpipeline.accounts.usecase.port.in.ConfirmEmailChange;
import ru.vivt.creditpipeline.accounts.usecase.result.EmailChangeConfirmation;
import ru.vivt.creditpipeline.api.EmailConfirmationApi;
import ru.vivt.creditpipeline.api.model.ConfirmEmailRequest;
import ru.vivt.creditpipeline.api.model.EmailChangeConfirmationDto;

/**
 * Публичное подтверждение смены почты по ссылке из письма. Вход не нужен: доказательство —
 * сам одноразовый токен, поэтому путь открыт в {@code SecurityConfiguration} точечно.
 */
@RestController
public class EmailConfirmationController implements EmailConfirmationApi {

    private final ConfirmEmailChange confirmEmailChange;

    public EmailConfirmationController(ConfirmEmailChange confirmEmailChange) {
        this.confirmEmailChange = confirmEmailChange;
    }

    @Override
    public ResponseEntity<EmailChangeConfirmationDto> emailConfirmationConfirmEmail(ConfirmEmailRequest request) {
        EmailChangeConfirmation confirmation = confirmEmailChange.confirm(request.getToken());
        return ResponseEntity.ok(new EmailChangeConfirmationDto(confirmation.email()));
    }
}
