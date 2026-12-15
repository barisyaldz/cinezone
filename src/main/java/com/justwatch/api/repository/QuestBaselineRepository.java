package com.justwatch.api.repository;

import com.justwatch.api.model.QuestBaseline;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface QuestBaselineRepository extends JpaRepository<QuestBaseline, Long> {

    List<QuestBaseline> findByQuestId(Long questId);

    List<QuestBaseline> findByQuestIdIn(Collection<Long> questIds);

    List<QuestBaseline> findByUserIdAndQuestIdIn(Long userId, Collection<Long> questIds);

    @Modifying
    @Query("DELETE FROM QuestBaseline b WHERE b.questId = :questId")
    void deleteByQuestId(@Param("questId") Long questId);
}
