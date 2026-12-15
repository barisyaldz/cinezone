package com.justwatch.api.service;

import com.justwatch.api.repository.CommentLikeRepository;
import com.justwatch.api.repository.VideoCommentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Yorumları yanıtları ve beğenileriyle birlikte siler: tabloda sahipsiz kayıt kalmaz. */
@Service
public class CommentRemovalService {

    private final VideoCommentRepository videoCommentRepository;
    private final CommentLikeRepository commentLikeRepository;

    public CommentRemovalService(VideoCommentRepository videoCommentRepository,
                                 CommentLikeRepository commentLikeRepository) {
        this.videoCommentRepository = videoCommentRepository;
        this.commentLikeRepository = commentLikeRepository;
    }

    @Transactional
    public void remove(Collection<Long> commentIds) {
        if (commentIds.isEmpty()) return;
        Set<Long> unique = new LinkedHashSet<>(commentIds);
        unique.addAll(videoCommentRepository.findIdsByParentIdIn(commentIds)); // yanıtın yanıtı olmaz
        List<Long> all = new ArrayList<>(unique);
        commentLikeRepository.deleteByCommentIdIn(all);
        videoCommentRepository.deleteAllByIdInBatch(all);
    }
}
