package com.justwatch.api.repository;

import com.justwatch.api.model.StaffRole;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface StaffRoleRepository extends JpaRepository<StaffRole, Long> {

    List<StaffRole> findAllByOrderByNameAsc();

    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);
}
