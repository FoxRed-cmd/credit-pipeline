package ru.vivt.creditpipeline.accounts.adapter.web;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;
import ru.vivt.creditpipeline.accounts.adapter.web.mapper.EmailChangeWebMapper;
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
    private final EmailChangeWebMapper mapper;

    public EmailConfirmationController(ConfirmEmailChange confirmEmailChange, EmailChangeWebMapper mapper) {
        this.confirmEmailChange = confirmEmailChange;
        this.mapper = mapper;
    }

    @Override
    public ResponseEntity<EmailChangeConfirmationDto> emailConfirmationConfirmEmail(ConfirmEmailRequest request) {
        EmailChangeConfirmation confirmation = confirmEmailChange.confirm(request.getToken());
        return ResponseEntity.ok(mapper.toDto(confirmation));
    }
}
