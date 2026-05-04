package com.simbank.onboarding.infrastructure.driven.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

/**
 * Spring Data JPA repository interface.
 * Provides CRUD operations and custom queries for OnboardingApplicationEntity.
 * Spring Data JPA will automatically implement this interface at runtime.
 */
public interface SpringDataOnboardingRepository extends JpaRepository<OnboardingApplicationEntity, UUID> {
    
    /**
     * Check if application exists by national ID.
     * BR-002: Used for duplicate checking.
     * 
     * @param nationalId the national ID to check
     * @return true if application exists
     */
    boolean existsByNationalId(String nationalId);
    
    /**
     * Find application by national ID.
     * BR-002: Used for duplicate checking and retrieval.
     * 
     * @param nationalId the national ID
     * @return Optional containing the entity if found
     */
    Optional<OnboardingApplicationEntity> findByNationalId(String nationalId);
}

// Made with Bob