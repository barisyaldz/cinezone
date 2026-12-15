package com.justwatch.api.controller;

import com.justwatch.api.dto.QuestDto;
import com.justwatch.api.security.CurrentUserService;
import com.justwatch.api.service.QuestService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
public class QuestController {

    private final QuestService questService;
    private final CurrentUserService currentUserService;

    public QuestController(QuestService questService, CurrentUserService currentUserService) {
        this.questService = questService;
        this.currentUserService = currentUserService;
    }

    /** Kullanıcının görev sekmesi: aktif görevler + ilerleme. */
    @GetMapping("/api/me/quests")
    public List<QuestDto> myQuests() {
        return questService.questsForUser(currentUserService.getCurrentUserId());
    }

    // ---- yönetim (ADMIN / SUPERADMIN; /api/admin/** kuralı)

    @GetMapping("/api/admin/quests")
    public List<QuestDto> all() {
        return questService.listAll();
    }

    @GetMapping("/api/admin/quests/types")
    public List<Map<String, Object>> types() {
        return questService.types();
    }

    @GetMapping("/api/admin/quests/genres")
    public List<Map<String, String>> genres() {
        return questService.genres();
    }

    @PostMapping("/api/admin/quests")
    public QuestDto create(@RequestBody QuestService.QuestInput input) {
        return questService.create(currentUserService.getCurrentUserId(), input);
    }

    @PutMapping("/api/admin/quests/{id}")
    public QuestDto update(@PathVariable Long id, @RequestBody QuestService.QuestInput input) {
        return questService.update(currentUserService.getCurrentUserId(), id, input);
    }

    @PatchMapping("/api/admin/quests/{id}/active")
    public QuestDto setActive(@PathVariable Long id, @RequestBody Map<String, Boolean> body) {
        return questService.setActive(id, Boolean.TRUE.equals(body.get("active")));
    }

    @DeleteMapping("/api/admin/quests/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        questService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
