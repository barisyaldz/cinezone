package com.justwatch.api.repository;

import com.justwatch.api.model.QuestLevel;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface QuestLevelRepository extends JpaRepository<QuestLevel, Long> {

    List<QuestLevel> findByQuestIdInOrderByQuestIdAscLevelNoAsc(Collection<Long> questIds);

    List<QuestLevel> findByQuestIdOrderByLevelNoAsc(Long questId);

    @Modifying
    @Query("DELETE FROM QuestLevel l WHERE l.questId = :questId")
    void deleteByQuestId(@Param("questId") Long questId);

    /** Unvan silinince ona bağlı seviyeler ödülsüz kalır. */
    @Modifying
    @Query("UPDATE QuestLevel l SET l.rewardTagId = null WHERE l.rewardTagId = :tagId")
    void clearRewardTag(@Param("tagId") Long tagId);
}
