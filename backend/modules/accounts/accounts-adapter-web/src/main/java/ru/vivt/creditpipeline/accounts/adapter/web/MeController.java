package ru.vivt.creditpipeline.accounts.adapter.web;

import java.util.Objects;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;
import ru.vivt.creditpipeline.accounts.adapter.web.mapper.MeWebMapper;
import ru.vivt.creditpipeline.accounts.api.model.CurrentUser;
import ru.vivt.creditpipeline.accounts.api.model.Role;
import ru.vivt.creditpipeline.accounts.api.port.IdentityNameSync;
import ru.vivt.creditpipeline.accounts.usecase.port.in.GetCurrentUser;
import ru.vivt.creditpipeline.accounts.usecase.result.AccountView;
import ru.vivt.creditpipeline.api.MeApi;
import ru.vivt.creditpipeline.api.model.MeDto;
import ru.vivt.creditpipeline.clients.api.model.ClientProfile;
import ru.vivt.creditpipeline.clients.api.port.ClientDirectory;

@RestController
public class MeController implements MeApi {

    private final GetCurrentUser getCurrentUser;
    private final ClientDirectory clients;
    private final IdentityNameSync identityNames;
    private final MeWebMapper mapper;

    public MeController(
            GetCurrentUser getCurrentUser,
            ClientDirectory clients,
            IdentityNameSync identityNames,
            MeWebMapper mapper) {
        this.getCurrentUser = getCurrentUser;
        this.clients = clients;
        this.identityNames = identityNames;
        this.mapper = mapper;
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
        return ResponseEntity.ok(mapper.toMeDto(view, client));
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
