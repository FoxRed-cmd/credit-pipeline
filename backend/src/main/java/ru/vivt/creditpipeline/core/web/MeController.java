package ru.vivt.creditpipeline.core.web;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;
import ru.vivt.creditpipeline.api.MeApi;
import ru.vivt.creditpipeline.api.model.MeDto;
import ru.vivt.creditpipeline.core.MeService;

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
}
