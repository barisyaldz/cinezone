package com.justwatch.api.controller;

import com.justwatch.api.dto.TagDto;
import com.justwatch.api.security.CurrentUserService;
import com.justwatch.api.service.TagService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

/** Unvan yönetimi (ADMIN / SUPERADMIN; /api/admin/** kuralı). */
@RestController
@RequestMapping("/api/admin")
public class AdminTagController {

    private final TagService tagService;
    private final CurrentUserService currentUserService;

    @Value("${app.base-url}")
    private String baseUrl;

    public AdminTagController(TagService tagService, CurrentUserService currentUserService) {
        this.tagService = tagService;
        this.currentUserService = currentUserService;
    }

    @GetMapping("/tags")
    public List<TagDto> list() {
        return tagService.listAll();
    }

    @PostMapping("/tags")
    public TagDto create(@RequestBody TagService.TagInput input) {
        return tagService.create(currentUserService.getCurrentUserId(), input);
    }

    @PutMapping("/tags/{id}")
    public TagDto update(@PathVariable Long id, @RequestBody TagService.TagInput input) {
        return tagService.update(id, input);
    }

    @DeleteMapping("/tags/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        tagService.delete(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/tags/image")
    public Map<String, String> uploadImage(@RequestParam("file") MultipartFile file) {
        return Map.of("imageUrl", tagService.uploadImage(file, baseUrl));
    }

    @GetMapping("/users/{userId}/tags")
    public List<TagDto> userTags(@PathVariable Long userId) {
        return tagService.tagsOfUser(userId);
    }

    @PostMapping("/users/{userId}/tags/{tagId}")
    public List<TagDto> assign(@PathVariable Long userId, @PathVariable Long tagId) {
        return tagService.assign(currentUserService.getCurrentUserId(), userId, tagId);
    }

    @DeleteMapping("/users/{userId}/tags/{tagId}")
    public List<TagDto> unassign(@PathVariable Long userId, @PathVariable Long tagId) {
        return tagService.unassign(userId, tagId);
    }
}
