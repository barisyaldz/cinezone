package com.justwatch.api.controller;

import com.justwatch.api.dto.MeLibraryResponseDto;
import com.justwatch.api.security.CurrentUserService;
import com.justwatch.api.service.MeLibraryService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/me")
public class MeLibraryController {

    private final MeLibraryService meLibraryService;
    private final CurrentUserService currentUserService;

    public MeLibraryController(MeLibraryService meLibraryService, CurrentUserService currentUserService) {
        this.meLibraryService = meLibraryService;
        this.currentUserService = currentUserService;
    }

    @GetMapping("/library")
    public ResponseEntity<MeLibraryResponseDto> getLibrary() {
        Long userId = currentUserService.getCurrentUserId();
        return ResponseEntity.ok(meLibraryService.getLibrary(userId));
    }
}
