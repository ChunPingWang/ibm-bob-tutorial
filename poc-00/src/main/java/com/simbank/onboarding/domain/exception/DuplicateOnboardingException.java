package com.simbank.onboarding.domain.exception;

/**
 * BR-002: Thrown when attempting to create duplicate onboarding application.
 * Same national ID cannot have multiple active applications.
 */
public class DuplicateOnboardingException extends DomainException {
    
    public DuplicateOnboardingException(String message) {
        super(message);
    }
}

// Made with Bob
