package ru.vivt.creditpipeline.core.adapter.in.web;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RestController;
import ru.vivt.creditpipeline.api.MeApi;
import ru.vivt.creditpipeline.api.model.ClientProfileDto;
import ru.vivt.creditpipeline.api.model.MeDto;
import ru.vivt.creditpipeline.core.application.port.in.GetCurrentUserUseCase;
import ru.vivt.creditpipeline.core.application.port.in.UpdateMyProfileUseCase;

@RestController
public class MeController implements MeApi {

    private final GetCurrentUserUseCase getCurrentUser;
    private final UpdateMyProfileUseCase updateMyProfile;
    private final ApplicationsWebMapper mapper;

    public MeController(
            GetCurrentUserUseCase getCurrentUser,
            UpdateMyProfileUseCase updateMyProfile,
            ApplicationsWebMapper mapper) {
        this.getCurrentUser = getCurrentUser;
        this.updateMyProfile = updateMyProfile;
        this.mapper = mapper;
    }

    @Override
    public ResponseEntity<MeDto> meGetMe() {
        return ResponseEntity.ok(mapper.toMeDto(getCurrentUser.currentUser()));
    }

    @Override
    @PreAuthorize("hasRole('CLIENT')")
    public ResponseEntity<ClientProfileDto> meUpdateMyProfile(ClientProfileDto clientProfileDto) {
        return ResponseEntity.ok(
                mapper.toClientProfileDto(updateMyProfile.updateProfile(mapper.toCommand(clientProfileDto))));
    }
}
