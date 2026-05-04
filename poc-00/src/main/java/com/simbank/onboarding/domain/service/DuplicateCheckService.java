package com.simbank.onboarding.domain.service;

import com.simbank.onboarding.domain.exception.DuplicateOnboardingException;
import com.simbank.onboarding.domain.port.CustomerRepository;
import com.simbank.onboarding.domain.vo.NationalId;

/**
 * Domain Service: Duplicate Check Service
 * BR-002: Ensures no duplicate onboarding applications for same national ID.
 */
public class DuplicateCheckService {
    
    private final CustomerRepository customerRepository;
    
    public DuplicateCheckService(CustomerRepository customerRepository) {
        this.customerRepository = customerRepository;
    }
    
    /**
     * Check if customer already has an onboarding application.
     * BR-002: Same national ID cannot have multiple applications.
     * 
     * @param nationalId the national ID to check
     * @throws DuplicateOnboardingException if application already exists
     */
    public void checkDuplicate(NationalId nationalId) {
        // TODO: STEP 4 - Implement duplicate check logic
        throw new UnsupportedOperationException("Pending: STEP 4");
    }
}

// Made with Bob
