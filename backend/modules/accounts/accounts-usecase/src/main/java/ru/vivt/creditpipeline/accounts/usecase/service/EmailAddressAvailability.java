package ru.vivt.creditpipeline.accounts.usecase.service;

import org.springframework.stereotype.Service;
import ru.vivt.creditpipeline.accounts.api.error.EmailAlreadyTakenException;
import ru.vivt.creditpipeline.accounts.usecase.port.out.IdentityAdmin;
import ru.vivt.creditpipeline.accounts.usecase.port.out.UserRepository;

/**
 * Занятость адреса проверяется в двух местах: зеркало {@code accounts.users} отвечает за
 * локальные данные, Keycloak — за вход (логин = почта). Обе проверки обязательны: расхождение
 * между ними уже случалось (ADR 0021), а на моменте подтверждения адрес может занять кто-то
 * другой, поэтому сценарии зовут проверку ещё раз.
 */
@Service
public class EmailAddressAvailability {

    private final UserRepository users;
    private final IdentityAdmin identityAdmin;

    public EmailAddressAvailability(UserRepository users, IdentityAdmin identityAdmin) {
        this.users = users;
        this.identityAdmin = identityAdmin;
    }

    /** Бросает {@link EmailAlreadyTakenException}, если адрес занят кем-то, кроме самого пользователя. */
    public void requireAvailable(String email, long userId) {
        users.findByEmail(email).filter(other -> !other.id().equals(userId)).ifPresent(other -> {
            throw new EmailAlreadyTakenException();
        });
        if (identityAdmin.emailTaken(email)) {
            throw new EmailAlreadyTakenException();
        }
    }
}
