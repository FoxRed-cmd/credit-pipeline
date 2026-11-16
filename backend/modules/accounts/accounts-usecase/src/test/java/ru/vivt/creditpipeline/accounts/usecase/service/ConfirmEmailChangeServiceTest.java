package ru.vivt.creditpipeline.accounts.usecase.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import ru.vivt.creditpipeline.accounts.api.error.EmailAlreadyTakenException;
import ru.vivt.creditpipeline.accounts.api.error.EmailChangeTokenExpiredException;
import ru.vivt.creditpipeline.accounts.api.error.EmailChangeTokenInvalidException;
import ru.vivt.creditpipeline.accounts.api.error.EmailChangeTokenUsedException;
import ru.vivt.creditpipeline.accounts.api.event.EmailChangedEvent;
import ru.vivt.creditpipeline.accounts.domain.model.PendingEmailChange;
import ru.vivt.creditpipeline.accounts.domain.service.EmailChangeTokenHasher;
import ru.vivt.creditpipeline.accounts.usecase.result.EmailChangeConfirmation;

/**
 * Подтверждение смены почты: одноразовая ссылка на 24 часа, повторная проверка занятости,
 * обновление Keycloak (e-mail и логин) и зеркала, письмо на прежний адрес.
 */
class ConfirmEmailChangeServiceTest {

    private static final OffsetDateTime NOW = OffsetDateTime.of(2026, 11, 16, 9, 0, 0, 0, ZoneOffset.UTC);
    private static final Clock CLOCK = Clock.fixed(NOW.toInstant(), ZoneOffset.UTC);
    private static final UUID KEYCLOAK_ID = UUID.fromString("22222222-2222-4222-8222-222222222222");
    private static final String TOKEN = "one-time-token";

    private final EmailChangeTestDoubles.InMemoryPendingChanges pending =
            new EmailChangeTestDoubles.InMemoryPendingChanges();
    private final EmailChangeTestDoubles.InMemoryUsers users = new EmailChangeTestDoubles.InMemoryUsers();
    private final EmailChangeTestDoubles.StubIdentityAdmin identityAdmin =
            new EmailChangeTestDoubles.StubIdentityAdmin();
    private final EmailChangeTokenHasher hasher = new EmailChangeTokenHasher("test-secret");
    private final List<Object> published = new ArrayList<>();
    private final ApplicationEventPublisher events = published::add;

    private ConfirmEmailChangeService service;

    @BeforeEach
    void setUp() {
        users.add(7L, KEYCLOAK_ID, "old@example.com");
        users.add(8L, UUID.randomUUID(), "taken@example.com");
        service = new ConfirmEmailChangeService(
                pending,
                users,
                identityAdmin,
                new EmailAddressAvailability(users, identityAdmin),
                hasher,
                events,
                CLOCK);
        pending.save(PendingEmailChange.pending(7L, "new@example.com", hasher.hash(TOKEN), NOW.minusMinutes(5)));
    }

    @Test
    void confirmationChangesKeycloakMirrorAndNotifiesTheOldAddress() {
        EmailChangeConfirmation confirmation = service.confirm(TOKEN);

        assertThat(confirmation.email()).isEqualTo("new@example.com");
        assertThat(identityAdmin.changedEmails()).containsEntry(KEYCLOAK_ID, "new@example.com");
        assertThat(users.byId(7L).email()).isEqualTo("new@example.com");
        assertThat(pending.last().orElseThrow().isUsed()).isTrue();
        assertThat(pending.last().orElseThrow().usedAt()).isEqualTo(NOW);
        assertThat(published)
                .singleElement()
                .isEqualTo(new EmailChangedEvent(7L, "old@example.com", "new@example.com"));
    }

    @Test
    void unknownTokenIsABadRequestNotAnInternalError() {
        assertThatThrownBy(() -> service.confirm("other-token")).isInstanceOf(EmailChangeTokenInvalidException.class);
    }

    @Test
    void blankTokenIsRejectedTheSameWay() {
        assertThatThrownBy(() -> service.confirm("  ")).isInstanceOf(EmailChangeTokenInvalidException.class);
    }

    @Test
    void usedTokenCannotBeReplayed() {
        service.confirm(TOKEN);

        assertThatThrownBy(() -> service.confirm(TOKEN)).isInstanceOf(EmailChangeTokenUsedException.class);
        assertThat(identityAdmin.changedEmails()).hasSize(1);
    }

    @Test
    void expiredTokenIsReportedAsExpired() {
        pending.deleteActiveByUserId(7L);
        pending.save(PendingEmailChange.pending(7L, "new@example.com", hasher.hash(TOKEN), NOW.minusHours(25)));

        assertThatThrownBy(() -> service.confirm(TOKEN))
                .as("срок ссылки — сутки")
                .isInstanceOf(EmailChangeTokenExpiredException.class);
        assertThat(users.byId(7L).email()).isEqualTo("old@example.com");
        assertThat(identityAdmin.changedEmails()).isEmpty();
    }

    @Test
    void addressTakenBetweenRequestAndConfirmationIsAConflictAndKeycloakIsUntouched() {
        identityAdmin.take("taken@example.com");
        pending.deleteActiveByUserId(7L);
        pending.save(PendingEmailChange.pending(7L, "taken@example.com", hasher.hash(TOKEN), NOW.minusMinutes(5)));

        assertThatThrownBy(() -> service.confirm(TOKEN)).isInstanceOf(EmailAlreadyTakenException.class);
        assertThat(identityAdmin.changedEmails()).isEmpty();
        assertThat(users.updatedEmails()).isEmpty();
    }

    @Test
    void keycloakFailureDoesNotMarkTheLinkUsed() {
        identityAdmin.failOnChange();

        assertThatThrownBy(() -> service.confirm(TOKEN)).isInstanceOf(IllegalStateException.class);

        assertThat(published)
                .as("письмо на старый адрес не уходит, если смена не состоялась")
                .isEmpty();
        assertThat(pending.last().orElseThrow().isUsed())
                .as("откат транзакции возвращает ссылку в работу")
                .isFalse();
    }
}
