package ru.vivt.creditpipeline.core.adapter.in.web;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RestController;
import ru.vivt.creditpipeline.api.MeApi;
import ru.vivt.creditpipeline.api.model.ClientProfileDto;
import ru.vivt.creditpipeline.api.model.MeDto;
import ru.vivt.creditpipeline.core.application.port.in.MeUseCase;

@RestController
public class MeController implements MeApi {

    private final MeUseCase me;
    private final ApplicationsWebMapper mapper;

    public MeController(MeUseCase me, ApplicationsWebMapper mapper) {
        this.me = me;
        this.mapper = mapper;
    }

    @Override
    public ResponseEntity<MeDto> meGetMe() {
        return ResponseEntity.ok(mapper.toMeDto(me.currentUser()));
    }

    @Override
    @PreAuthorize("hasRole('CLIENT')")
    public ResponseEntity<ClientProfileDto> meUpdateMyProfile(ClientProfileDto clientProfileDto) {
        return ResponseEntity.ok(mapper.toClientProfileDto(me.updateProfile(mapper.toCommand(clientProfileDto))));
    }
}
