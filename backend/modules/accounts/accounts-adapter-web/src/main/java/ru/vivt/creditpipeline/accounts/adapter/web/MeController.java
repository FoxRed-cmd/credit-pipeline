package ru.vivt.creditpipeline.accounts.adapter.web;

import java.util.Objects;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RestController;
import ru.vivt.creditpipeline.accounts.adapter.web.mapper.MeWebMapper;
import ru.vivt.creditpipeline.accounts.adapter.web.mapper.PendingEmailWebMapper;
import ru.vivt.creditpipeline.accounts.api.model.CurrentUser;
import ru.vivt.creditpipeline.accounts.api.model.Role;
import ru.vivt.creditpipeline.accounts.api.port.IdentityNameSync;
import ru.vivt.creditpipeline.accounts.usecase.command.RequestEmailChangeCommand;
import ru.vivt.creditpipeline.accounts.usecase.port.in.CancelEmailChange;
import ru.vivt.creditpipeline.accounts.usecase.port.in.GetCurrentUser;
import ru.vivt.creditpipeline.accounts.usecase.port.in.PendingEmailChangeQuery;
import ru.vivt.creditpipeline.accounts.usecase.port.in.RequestEmailChange;
import ru.vivt.creditpipeline.accounts.usecase.result.AccountView;
import ru.vivt.creditpipeline.accounts.usecase.result.PendingEmailChangeView;
import ru.vivt.creditpipeline.api.MeApi;
import ru.vivt.creditpipeline.api.model.MeDto;
import ru.vivt.creditpipeline.api.model.PendingEmailDto;
import ru.vivt.creditpipeline.api.model.RequestEmailChangeRequest;
import ru.vivt.creditpipeline.clients.api.model.ClientProfile;
import ru.vivt.creditpipeline.clients.api.port.ClientDirectory;

@RestController
public class MeController implements MeApi {

    private final GetCurrentUser getCurrentUser;
    private final ClientDirectory clients;
    private final IdentityNameSync identityNames;
    private final PendingEmailChangeQuery pendingEmails;
    private final RequestEmailChange requestEmailChange;
    private final CancelEmailChange cancelEmailChange;
    private final MeWebMapper mapper;
    private final PendingEmailWebMapper pendingMapper;

    public MeController(
            GetCurrentUser getCurrentUser,
            ClientDirectory clients,
            IdentityNameSync identityNames,
            PendingEmailChangeQuery pendingEmails,
            RequestEmailChange requestEmailChange,
            CancelEmailChange cancelEmailChange,
            MeWebMapper mapper,
            PendingEmailWebMapper pendingMapper) {
        this.getCurrentUser = getCurrentUser;
        this.clients = clients;
        this.identityNames = identityNames;
        this.pendingEmails = pendingEmails;
        this.requestEmailChange = requestEmailChange;
        this.cancelEmailChange = cancelEmailChange;
        this.mapper = mapper;
        this.pendingMapper = pendingMapper;
    }

    @Override
    public ResponseEntity<MeDto> meGetMe() {
        AccountView view = getCurrentUser.currentUser();
        ClientProfile client = view.user().role() == Role.CLIENT
                ? clients.findByUserId(view.user().id()).orElse(null)
                : null;
        if (client != null) {
            syncNameIfTokenDiffers(view.user(), client);
        }
        MeDto dto = mapper.toMeDto(view, client);
        pendingEmail(view).ifPresent(dto::setPendingEmail);
        return ResponseEntity.ok(dto);
    }

    @Override
    @PreAuthorize("hasRole('CLIENT')")
    public ResponseEntity<PendingEmailDto> meRequestEmailChange(RequestEmailChangeRequest request) {
        PendingEmailChangeView pending =
                requestEmailChange.request(new RequestEmailChangeCommand(request.getNewEmail()));
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(pendingMapper.toDto(pending));
    }

    @Override
    @PreAuthorize("hasRole('CLIENT')")
    public ResponseEntity<Void> meCancelEmailChange() {
        cancelEmailChange.cancel();
        return ResponseEntity.noContent().build();
    }

    /** Ожидающий адрес есть только у клиента; сотрудникам и админам он не показывается. */
    private Optional<PendingEmailDto> pendingEmail(AccountView view) {
        if (view.user().role() != Role.CLIENT) {
            return Optional.empty();
        }
        return pendingEmails.findPendingFor(view.user().id()).map(pendingMapper::toDto);
    }

    /**
     * ADR 0021: существующее расхождение чинится в сторону базы при входе клиента. Если в
     * токене нет ни имени, ни фамилии, сравнивать нечего — профиль остаётся источником истины,
     * а Keycloak получит имя при следующем сохранении профиля.
     */
    private void syncNameIfTokenDiffers(CurrentUser user, ClientProfile client) {
        boolean tokenHasName = user.givenName() != null || user.familyName() != null;
        boolean differs = !Objects.equals(user.givenName(), client.firstName())
                || !Objects.equals(user.familyName(), client.lastName());
        if (tokenHasName && differs) {
            identityNames.sync(user.keycloakId(), client.firstName(), client.lastName());
        }
    }
}
