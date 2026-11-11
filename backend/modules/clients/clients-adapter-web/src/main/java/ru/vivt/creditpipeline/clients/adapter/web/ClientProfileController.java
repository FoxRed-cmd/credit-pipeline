package ru.vivt.creditpipeline.clients.adapter.web;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RestController;
import ru.vivt.creditpipeline.api.ClientProfileApi;
import ru.vivt.creditpipeline.api.model.ClientProfileDto;
import ru.vivt.creditpipeline.clients.adapter.web.mapper.ClientProfileWebMapper;
import ru.vivt.creditpipeline.clients.usecase.port.in.UpdateMyProfile;

@RestController
public class ClientProfileController implements ClientProfileApi {

    private final UpdateMyProfile updateMyProfile;
    private final ClientProfileWebMapper mapper;

    public ClientProfileController(UpdateMyProfile updateMyProfile, ClientProfileWebMapper mapper) {
        this.updateMyProfile = updateMyProfile;
        this.mapper = mapper;
    }

    @Override
    @PreAuthorize("hasRole('CLIENT')")
    public ResponseEntity<ClientProfileDto> clientProfileUpdateMyProfile(ClientProfileDto clientProfileDto) {
        return ResponseEntity.ok(mapper.toDto(updateMyProfile.updateProfile(mapper.toCommand(clientProfileDto))));
    }
}
