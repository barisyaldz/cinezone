package com.justwatch.api.controller;

import com.justwatch.api.dto.TagDto;
import com.justwatch.api.security.CurrentUserService;
import com.justwatch.api.service.TagService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/me/tags")
public class MeTagController {

    private final TagService tagService;
    private final CurrentUserService currentUserService;

    public MeTagController(TagService tagService, CurrentUserService currentUserService) {
        this.tagService = tagService;
        this.currentUserService = currentUserService;
    }

    @GetMapping
    public List<TagDto> myTags() {
        return tagService.tagsOfUser(currentUserService.getCurrentUserId());
    }

    /** Kazanılmış bir unvanı adının yanında kullan (öncekinin yerine geçer). */
    @PutMapping("/{tagId}/equip")
    public List<TagDto> equip(@PathVariable Long tagId) {
        return tagService.equip(currentUserService.getCurrentUserId(), tagId);
    }

    /** Hiçbir unvanı kullanma. */
    @DeleteMapping("/equipped")
    public List<TagDto> unequip() {
        return tagService.unequip(currentUserService.getCurrentUserId());
    }
}
