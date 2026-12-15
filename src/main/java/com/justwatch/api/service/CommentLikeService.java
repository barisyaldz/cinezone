package com.justwatch.api.service;

import com.justwatch.api.exception.NotFoundException;

import com.justwatch.api.model.CommentLike;
import com.justwatch.api.repository.CommentLikeRepository;
import com.justwatch.api.repository.VideoCommentRepository;
import jakarta.transaction.Transactional;
import org.springframework.stereotype.Service;

@Service
public class CommentLikeService {

    private final CommentLikeRepository commentLikeRepository;
    private final VideoCommentRepository videoCommentRepository;

    public CommentLikeService(CommentLikeRepository commentLikeRepository,
                              VideoCommentRepository videoCommentRepository) {
        this.commentLikeRepository = commentLikeRepository;
        this.videoCommentRepository = videoCommentRepository;
    }

    @Transactional
    public void like(Long userId, Long commentId) {
        if (!videoCommentRepository.existsById(commentId)) {
            throw new NotFoundException("Yorum bulunamadı.");
        }
        if (commentLikeRepository.existsByUserIdAndCommentId(userId, commentId)) {
            return;
        }
        CommentLike like = new CommentLike();
        like.setUserId(userId);
        like.setCommentId(commentId);
        commentLikeRepository.save(like);
    }

    @Transactional
    public void unlike(Long userId, Long commentId) {
        commentLikeRepository.deleteByUserIdAndCommentId(userId, commentId);
    }

    public long getLikeCount(Long commentId) {
        return commentLikeRepository.countByCommentId(commentId);
    }

    public boolean isLikedByUser(Long userId, Long commentId) {
        return commentLikeRepository.existsByUserIdAndCommentId(userId, commentId);
    }
}
