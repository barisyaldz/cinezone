package com.justwatch.api.repository;

import com.justwatch.api.model.UserTag;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface UserTagRepository extends JpaRepository<UserTag, Long> {

    List<UserTag> findByUserIdOrderByAssignedAtAsc(Long userId);

    List<UserTag> findByUserIdIn(Collection<Long> userIds);

    Optional<UserTag> findByUserIdAndTagId(Long userId, Long tagId);

    boolean existsByUserIdAndTagId(Long userId, Long tagId);

    @Query("SELECT u.tagId, COUNT(u) FROM UserTag u GROUP BY u.tagId")
    List<Object[]> countPerTag();

    @Modifying
    @Query("DELETE FROM UserTag u WHERE u.tagId = :tagId")
    void deleteByTagId(@Param("tagId") Long tagId);
}
