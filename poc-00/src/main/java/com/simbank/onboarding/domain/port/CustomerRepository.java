package com.simbank.onboarding.domain.port;

import com.simbank.onboarding.domain.model.OnboardingApplication;
import com.simbank.onboarding.domain.vo.NationalId;

import java.util.Optional;
import java.util.UUID;

/**
 * Repository port for customer/application persistence.
 * This is a DRIVEN port - implemented by infrastructure layer.
 * Domain layer defines the interface, infrastructure provides implementation.
 */
public interface CustomerRepository {
    
    /**
     * Find application by ID.
     * 
     * @param id the application ID
     * @return Optional containing the application if found
     */
    Optional<OnboardingApplication> findById(UUID id);
    
    /**
     * Find application by national ID.
     * BR-002: Used for duplicate checking.
     * 
     * @param nationalId the national ID
     * @return Optional containing the application if found
     */
    Optional<OnboardingApplication> findByNationalId(NationalId nationalId);
    
    /**
     * Check if application exists for given national ID.
     * BR-002: Duplicate onboarding check.
     * 
     * @param nationalId the national ID to check
     * @return true if application exists
     */
    boolean existsByNationalId(NationalId nationalId);
    
    /**
     * Save or update application.
     * 
     * @param application the application to save
     * @return the saved application (with generated ID if new)
     */
    OnboardingApplication save(OnboardingApplication application);
}

// Made with Bob
