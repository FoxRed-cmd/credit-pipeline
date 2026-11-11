package ru.vivt.creditpipeline.accounts.adapter.web;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;
import ru.vivt.creditpipeline.accounts.adapter.web.mapper.MeWebMapper;
import ru.vivt.creditpipeline.accounts.api.model.Role;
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
    private final MeWebMapper mapper;

    public MeController(GetCurrentUser getCurrentUser, ClientDirectory clients, MeWebMapper mapper) {
        this.getCurrentUser = getCurrentUser;
        this.clients = clients;
        this.mapper = mapper;
    }

    @Override
    public ResponseEntity<MeDto> meGetMe() {
        AccountView view = getCurrentUser.currentUser();
        ClientProfile client = view.user().role() == Role.CLIENT
                ? clients.findByUserId(view.user().id()).orElse(null)
                : null;
        return ResponseEntity.ok(mapper.toMeDto(view, client));
    }
}
