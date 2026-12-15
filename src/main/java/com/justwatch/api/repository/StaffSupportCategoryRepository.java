package com.justwatch.api.repository;

import com.justwatch.api.model.StaffSupportCategory;
import com.justwatch.api.model.SupportCategory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface StaffSupportCategoryRepository extends JpaRepository<StaffSupportCategory, Long> {

    List<StaffSupportCategory> findByUserId(Long userId);

    List<StaffSupportCategory> findByUserIdIn(Collection<Long> userIds);

    @Query("SELECT s.userId FROM StaffSupportCategory s WHERE s.category = :category")
    List<Long> findUserIdsByCategory(@Param("category") SupportCategory category);

    @Modifying
    @Query("DELETE FROM StaffSupportCategory s WHERE s.userId = :userId")
    void deleteByUserId(@Param("userId") Long userId);
}
