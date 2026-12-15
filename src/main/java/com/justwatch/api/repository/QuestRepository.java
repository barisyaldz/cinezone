package com.justwatch.api.repository;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import com.justwatch.api.model.Quest;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface QuestRepository extends JpaRepository<Quest, Long> {

    List<Quest> findAllByOrderByCreatedAtDesc();

    List<Quest> findByActiveTrueOrderByCreatedAtDesc();

    @Modifying
    @Query("update Quest q set q.genre = :next where lower(q.genre) = :currentLower")
    int updateGenre(@Param("currentLower") String currentLower, @Param("next") String next);
}
