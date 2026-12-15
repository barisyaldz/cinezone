package com.justwatch.api.repository;

import com.justwatch.api.model.VerificationThrottle;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface VerificationThrottleRepository extends JpaRepository<VerificationThrottle, Long> {

    Optional<VerificationThrottle> findByEmailAndPurpose(String email, String purpose);
}
