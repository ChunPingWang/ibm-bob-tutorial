package com.simbank.onboarding.domain.model;

/**
 * Application status enum for onboarding application lifecycle.
 */
public enum ApplicationStatus {
    /**
     * Application submitted, awaiting KYC verification.
     */
    PENDING,
    
    /**
     * Application approved, account opened.
     */
    APPROVED,
    
    /**
     * Application rejected (e.g., KYC failed).
     */
    REJECTED
}

// Made with Bob
