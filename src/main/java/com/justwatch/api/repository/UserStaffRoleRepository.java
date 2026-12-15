package com.justwatch.api.repository;

import com.justwatch.api.model.UserStaffRole;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface UserStaffRoleRepository extends JpaRepository<UserStaffRole, Long> {

    List<UserStaffRole> findByUserId(Long userId);

    List<UserStaffRole> findByUserIdIn(Collection<Long> userIds);

    List<UserStaffRole> findByRoleIdIn(Collection<Long> roleIds);

    @Modifying
    @Query("DELETE FROM UserStaffRole r WHERE r.userId = :userId")
    void deleteByUserId(@Param("userId") Long userId);

    @Modifying
    @Query("DELETE FROM UserStaffRole r WHERE r.roleId = :roleId")
    void deleteByRoleId(@Param("roleId") Long roleId);
}
