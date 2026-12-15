package com.justwatch.api.controller;

import com.justwatch.api.dto.UserProfileDto;
import com.justwatch.api.service.TagService;
import com.justwatch.api.service.UserProfileService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/users")
public class UserProfileController {

    private final UserProfileService userProfileService;
    private final TagService tagService;

    public UserProfileController(UserProfileService userProfileService, TagService tagService) {
        this.userProfileService = userProfileService;
        this.tagService = tagService;
    }

    @GetMapping("/{userId}")
    public ResponseEntity<UserProfileDto> getPublicProfile(@PathVariable Long userId) {
        UserProfileDto profile = userProfileService.getPublicProfile(userId);
        profile.setTags(tagService.tagsOfUser(userId));
        return ResponseEntity.ok(profile);
    }
}
