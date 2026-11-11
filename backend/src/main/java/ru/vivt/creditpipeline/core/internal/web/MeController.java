package ru.vivt.creditpipeline.core.internal.web;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RestController;
import ru.vivt.creditpipeline.api.MeApi;
import ru.vivt.creditpipeline.api.model.ClientProfileDto;
import ru.vivt.creditpipeline.api.model.MeDto;
import ru.vivt.creditpipeline.core.api.MeService;

@RestController
public class MeController implements MeApi {

    private final MeService meService;

    public MeController(MeService meService) {
        this.meService = meService;
    }

    @Override
    public ResponseEntity<MeDto> meGetMe() {
        return ResponseEntity.ok(meService.currentUser());
    }

    @Override
    @PreAuthorize("hasRole('CLIENT')")
    public ResponseEntity<ClientProfileDto> meUpdateMyProfile(ClientProfileDto clientProfileDto) {
        return ResponseEntity.ok(meService.updateMyProfile(clientProfileDto));
    }
}
