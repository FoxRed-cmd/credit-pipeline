package ru.vivt.creditpipeline.identity.usecase.service;

import org.springframework.stereotype.Service;
import ru.vivt.creditpipeline.accounts.api.model.CurrentUser;
import ru.vivt.creditpipeline.accounts.api.port.CurrentUserQuery;
import ru.vivt.creditpipeline.applications.api.error.ApplicationNotFoundException;
import ru.vivt.creditpipeline.clients.api.error.ProfileRequiredException;
import ru.vivt.creditpipeline.clients.api.model.ClientProfile;
import ru.vivt.creditpipeline.clients.api.port.ClientDirectory;
import ru.vivt.creditpipeline.identity.api.model.IdentityApplicationState;
import ru.vivt.creditpipeline.identity.api.port.IdentityApplicationView;

/**
 * Владелец заявки и его телефон. Заявка и профиль живут в соседних модулях, поэтому
 * identity проверяет только опубликованные контракты и маскирует чужую заявку как 404.
 */
@Service
public class IdentityApplicationAccess {

    private final CurrentUserQuery currentUserQuery;
    private final IdentityApplicationView applications;
    private final ClientDirectory clients;

    public IdentityApplicationAccess(
            CurrentUserQuery currentUserQuery, IdentityApplicationView applications, ClientDirectory clients) {
        this.currentUserQuery = currentUserQuery;
        this.applications = applications;
        this.clients = clients;
    }

    public OwnedApplication requireOwned(long applicationId) {
        CurrentUser user = currentUserQuery.requireCurrentUser();
        IdentityApplicationState application =
                applications.find(applicationId).orElseThrow(ApplicationNotFoundException::new);
        Long clientId = clients.findClientIdByUserId(user.id()).orElseThrow(ProfileRequiredException::new);
        if (clientId != application.clientId()) {
            throw new ApplicationNotFoundException();
        }
        ClientProfile profile = clients.findById(clientId).orElseThrow(ProfileRequiredException::new);
        return new OwnedApplication(user, application, profile);
    }

    public record OwnedApplication(CurrentUser user, IdentityApplicationState application, ClientProfile client) {}
}
