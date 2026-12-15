package com.justwatch.api.controller;

import com.justwatch.api.dto.MustWatchItemDto;
import com.justwatch.api.security.CurrentUserService;
import com.justwatch.api.service.MustWatchService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
public class MustWatchController {

    private final MustWatchService mustWatchService;
    private final CurrentUserService currentUserService;

    public MustWatchController(MustWatchService mustWatchService, CurrentUserService currentUserService) {
        this.mustWatchService = mustWatchService;
        this.currentUserService = currentUserService;
    }

    
    @GetMapping("/api/users/{userId}/must-watch")
    public ResponseEntity<List<MustWatchItemDto>> getUserMustWatch(@PathVariable Long userId) {
        return ResponseEntity.ok(mustWatchService.getUserList(userId));
    }


    @GetMapping("/api/me/must-watch")
    public ResponseEntity<List<MustWatchItemDto>> getMyMustWatch() {
        Long userId = currentUserService.getCurrentUserId();
        return ResponseEntity.ok(mustWatchService.getUserList(userId));
    }

  
    @GetMapping("/api/me/must-watch/check/{videoId}")
    public ResponseEntity<Map<String, Boolean>> check(@PathVariable Long videoId) {
        Long userId = currentUserService.getCurrentUserId();
        return ResponseEntity.ok(Map.of("inMustWatch", mustWatchService.isInMustWatch(userId, videoId)));
    }

  
    @PostMapping("/api/me/must-watch/{videoId}")
    public ResponseEntity<Map<String, String>> add(@PathVariable Long videoId) {
        Long userId = currentUserService.getCurrentUserId();
        mustWatchService.add(userId, videoId);
        return ResponseEntity.ok(Map.of("message", "Mutlaka İzle listesine eklendi"));
    }


    @DeleteMapping("/api/me/must-watch/{videoId}")
    public ResponseEntity<Map<String, String>> remove(@PathVariable Long videoId) {
        Long userId = currentUserService.getCurrentUserId();
        mustWatchService.remove(userId, videoId);
        return ResponseEntity.ok(Map.of("message", "Mutlaka İzle listesinden çıkarıldı"));
    }
}
