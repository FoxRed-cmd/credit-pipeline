package ru.vivt.creditpipeline.accounts.usecase.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import ru.vivt.creditpipeline.accounts.api.error.EmailAlreadyTakenException;
import ru.vivt.creditpipeline.accounts.api.event.EmailChangeRequestedEvent;
import ru.vivt.creditpipeline.accounts.api.model.CurrentUser;
import ru.vivt.creditpipeline.accounts.api.model.Role;
import ru.vivt.creditpipeline.accounts.api.port.CurrentUserQuery;
import ru.vivt.creditpipeline.accounts.domain.model.PendingEmailChange;
import ru.vivt.creditpipeline.accounts.domain.service.EmailChangeTokenHasher;
import ru.vivt.creditpipeline.accounts.usecase.command.RequestEmailChangeCommand;
import ru.vivt.creditpipeline.accounts.usecase.result.PendingEmailChangeView;
import ru.vivt.creditpipeline.identity.api.error.ReauthenticationRequiredException;
import ru.vivt.creditpipeline.identity.api.port.FreshAuthentication;
import ru.vivt.creditpipeline.sharedkernel.FieldValidationException;
import ru.vivt.creditpipeline.sharedkernel.ForbiddenOperationException;

/**
 * Запрос смены почты: свежий вход, формат адреса, занятость в двух источниках, одно активное
 * ожидание и письмо-событие в той же транзакции (ADR 0023).
 */
class RequestEmailChangeServiceTest {

    private static final OffsetDateTime NOW = OffsetDateTime.of(2026, 11, 16, 9, 0, 0, 0, ZoneOffset.UTC);
    private static final Clock CLOCK = Clock.fixed(NOW.toInstant(), ZoneOffset.UTC);
    private static final UUID KEYCLOAK_ID = UUID.fromString("22222222-2222-4222-8222-222222222222");

    private final EmailChangeTestDoubles.InMemoryPendingChanges pending =
            new EmailChangeTestDoubles.InMemoryPendingChanges();
    private final EmailChangeTestDoubles.InMemoryUsers users = new EmailChangeTestDoubles.InMemoryUsers();
    private final EmailChangeTestDoubles.StubIdentityAdmin identityAdmin =
            new EmailChangeTestDoubles.StubIdentityAdmin();
    private final EmailChangeTokenHasher hasher = new EmailChangeTokenHasher("test-secret");
    private final List<Object> published = new ArrayList<>();
    private final ApplicationEventPublisher events = published::add;

    private RequestEmailChangeService service;
    private boolean fresh;

    @BeforeEach
    void setUp() {
        users.add(7L, KEYCLOAK_ID, "old@example.com");
        users.add(8L, UUID.randomUUID(), "taken@example.com");
        CurrentUserQuery currentUser = () -> new CurrentUser(
                7L,
                KEYCLOAK_ID,
                "old@example.com",
                Role.CLIENT,
                null,
                null,
                NOW.toInstant().minusSeconds(60));
        FreshAuthentication freshAuthentication = authenticatedAt -> {
            if (!fresh) {
                throw new ReauthenticationRequiredException();
            }
        };
        fresh = true;
        service = new RequestEmailChangeService(
                currentUser,
                pending,
                new EmailAddressAvailability(users, identityAdmin),
                hasher,
                freshAuthentication,
                events,
                CLOCK);
    }

    @Test
    void staleLoginAsksForStepUpAndWritesNothing() {
        fresh = false;

        assertThatThrownBy(() -> service.request(new RequestEmailChangeCommand("new@example.com")))
                .isInstanceOf(ReauthenticationRequiredException.class);

        assertThat(pending.all()).isEmpty();
        assertThat(published).isEmpty();
    }

    @Test
    void invalidAddressIsAValidationErrorAboutTheField() {
        assertThatThrownBy(() -> service.request(new RequestEmailChangeCommand("new.example.com")))
                .isInstanceOfSatisfying(
                        FieldValidationException.class,
                        failure -> assertThat(failure.getFieldErrors())
                                .containsEntry("newEmail", "Почта в формате name@example.com"));
        assertThat(pending.all()).isEmpty();
    }

    @Test
    void currentAddressIsRejectedWithoutSendingALetter() {
        assertThatThrownBy(() -> service.request(new RequestEmailChangeCommand(" OLD@example.com ")))
                .isInstanceOfSatisfying(
                        FieldValidationException.class,
                        failure -> assertThat(failure.getFieldErrors()).containsEntry("newEmail", "Это уже ваш адрес"));
        assertThat(pending.all()).isEmpty();
    }

    @Test
    void addressTakenInLocalMirrorIsAConflict() {
        assertThatThrownBy(() -> service.request(new RequestEmailChangeCommand("taken@example.com")))
                .isInstanceOf(EmailAlreadyTakenException.class);
        assertThat(pending.all()).isEmpty();
    }

    @Test
    void addressTakenInKeycloakIsAConflictToo() {
        identityAdmin.take("keycloak-only@example.com");

        assertThatThrownBy(() -> service.request(new RequestEmailChangeCommand("keycloak-only@example.com")))
                .isInstanceOf(EmailAlreadyTakenException.class);
        assertThat(pending.all()).isEmpty();
    }

    @Test
    void pendingChangeStoresOnlyTokenHashAndPublishesTheLetter() {
        PendingEmailChangeView view = service.request(new RequestEmailChangeCommand(" New@Example.com "));

        PendingEmailChange saved = pending.last().orElseThrow();
        assertThat(saved.newEmail()).isEqualTo("new@example.com");
        assertThat(saved.tokenHash()).matches("[0-9a-f]{64}");
        assertThat(saved.expiresAt()).isEqualTo(NOW.plusHours(24));
        assertThat(view).isEqualTo(new PendingEmailChangeView("new@example.com", NOW, NOW.plusHours(24)));

        assertThat(published).singleElement().isInstanceOfSatisfying(EmailChangeRequestedEvent.class, event -> {
            assertThat(event.userId()).isEqualTo(7L);
            assertThat(event.newEmail()).isEqualTo("new@example.com");
            assertThat(event.token()).isNotEqualTo(saved.tokenHash());
            assertThat(hasher.hash(event.token())).isEqualTo(saved.tokenHash());
        });
    }

    @Test
    void newRequestReplacesThePreviousPendingChange() {
        PendingEmailChange previous =
                pending.save(PendingEmailChange.pending(7L, "first@example.com", "old-hash", NOW.minusMinutes(5)));

        service.request(new RequestEmailChangeCommand("second@example.com"));

        assertThat(pending.all())
                .satisfiesExactly(
                        first -> {
                            assertThat(first.id()).isEqualTo(previous.id());
                            assertThat(first.newEmail()).isEqualTo("first@example.com");
                            assertThat(first.isUsed())
                                    .as("заменённое ожидание остаётся строкой: старая ссылка отвечает «использована»")
                                    .isTrue();
                            assertThat(first.usedAt()).isEqualTo(NOW);
                        },
                        current -> {
                            assertThat(current.newEmail()).isEqualTo("second@example.com");
                            assertThat(current.isUsed()).isFalse();
                            assertThat(current.tokenHash()).isNotEqualTo("old-hash");
                        });
        assertThat(pending.deletedForUser()).isEmpty();
    }

    @Test
    void officerCannotChangeEmail() {
        CurrentUser employee = new CurrentUser(
                9L, UUID.randomUUID(), "officer@example.com", Role.OFFICER, null, null, NOW.toInstant());
        RequestEmailChangeService officerService = new RequestEmailChangeService(
                () -> employee,
                pending,
                new EmailAddressAvailability(users, identityAdmin),
                hasher,
                authenticatedAt -> {},
                events,
                CLOCK);

        assertThatThrownBy(() -> officerService.request(new RequestEmailChangeCommand("new@example.com")))
                .isInstanceOf(ForbiddenOperationException.class);
    }

    @Test
    void authenticatedAtIsPassedToTheFreshnessGuard() {
        List<Instant> checked = new ArrayList<>();
        FreshAuthentication recording = checked::add;
        RequestEmailChangeService recordingService = new RequestEmailChangeService(
                () -> new CurrentUser(7L, KEYCLOAK_ID, "old@example.com", Role.CLIENT, null, null, NOW.toInstant()),
                pending,
                new EmailAddressAvailability(users, identityAdmin),
                hasher,
                recording,
                events,
                CLOCK);

        recordingService.request(new RequestEmailChangeCommand("new@example.com"));

        assertThat(checked).containsExactly(NOW.toInstant());
    }
}
