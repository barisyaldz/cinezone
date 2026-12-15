package com.justwatch.api.controller;

import com.justwatch.api.security.CurrentUserService;
import com.justwatch.api.service.LiveUpdateService;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/api/me/live")
public class LiveUpdateController {

    private final LiveUpdateService liveUpdateService;
    private final CurrentUserService currentUserService;

    public LiveUpdateController(LiveUpdateService liveUpdateService, CurrentUserService currentUserService) {
        this.liveUpdateService = liveUpdateService;
        this.currentUserService = currentUserService;
    }

    @GetMapping(produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter connect(HttpServletResponse response) {
        response.setHeader("X-Accel-Buffering", "no"); // nginx olayları biriktirmesin
        return liveUpdateService.connect(currentUserService.getCurrentUserId());
    }
}
