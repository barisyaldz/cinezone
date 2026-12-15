package com.justwatch.api.repository;

import com.justwatch.api.model.BannedIp;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface BannedIpRepository extends JpaRepository<BannedIp, Long> {

    List<BannedIp> findBySanctionIdIn(Collection<Long> sanctionIds);
}
