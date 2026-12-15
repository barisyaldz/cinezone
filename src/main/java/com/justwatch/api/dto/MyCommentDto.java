package com.justwatch.api.dto;

import java.time.LocalDateTime;

/** "Yorumlarım" sayfasındaki bir satır: yorum ve yazıldığı film. */
public record MyCommentDto(Long id, Long videoId, String videoTitle, String posterUrl, String comment,
                           boolean reply, boolean edited, boolean spoiler, LocalDateTime createdAt,
                           long likeCount, long replyCount) {}
