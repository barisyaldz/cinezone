package com.justwatch.api.controller;

import com.justwatch.api.model.VideoRating;
import com.justwatch.api.security.CurrentUserService;
import com.justwatch.api.service.VideoRatingService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;


@RestController
@RequestMapping("/api/me/ratings")
public class MeVideoRatingController {

    private final VideoRatingService videoRatingService;
    private final CurrentUserService currentUserService;

    public MeVideoRatingController(VideoRatingService videoRatingService,
                                    CurrentUserService currentUserService) {
        this.videoRatingService = videoRatingService;
        this.currentUserService = currentUserService;
    }

    @PutMapping("/{videoId}")
    public ResponseEntity<VideoRating> rate(
            @PathVariable Long videoId,
            @Valid @RequestBody RateRequest request
    ) {
        Long userId = currentUserService.getCurrentUserId();
        VideoRating saved = videoRatingService.rate(userId, videoId, request.getRating());
        return ResponseEntity.ok(saved);
    }

    public static class RateRequest {
        @NotNull(message = "Puan zorunludur.")
        @Min(value = 1, message = "Puan en az 1 olmalıdır.")
        @Max(value = 10, message = "Puan en fazla 10 olabilir.")
        private Integer rating;

        public Integer getRating() { return rating; }
        public void setRating(Integer rating) { this.rating = rating; }
    }
}
