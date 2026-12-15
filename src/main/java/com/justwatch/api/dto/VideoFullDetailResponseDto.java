package com.justwatch.api.dto;

import java.util.ArrayList;
import java.util.List;

public class VideoFullDetailResponseDto {

    private VideoDetailResponseDto detail;
    private List<VideoCommentResponseDto> recentComments = new ArrayList<>();

    public VideoFullDetailResponseDto() {
    }

    public VideoFullDetailResponseDto(VideoDetailResponseDto detail, List<VideoCommentResponseDto> recentComments) {
        this.detail = detail;
        this.recentComments = recentComments != null ? recentComments : new ArrayList<>();
    }

    public VideoDetailResponseDto getDetail() { return detail; }
    public void setDetail(VideoDetailResponseDto detail) { this.detail = detail; }

    public List<VideoCommentResponseDto> getRecentComments() { return recentComments; }
    public void setRecentComments(List<VideoCommentResponseDto> recentComments) {
        this.recentComments = recentComments != null ? recentComments : new ArrayList<>();
    }
}
