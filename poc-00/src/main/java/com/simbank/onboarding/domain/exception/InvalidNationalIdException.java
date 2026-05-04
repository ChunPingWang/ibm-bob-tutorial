package com.simbank.onboarding.domain.exception;

/**
 * BR-001: Thrown when national ID format validation fails.
 * National ID must be exactly 10 characters.
 */
public class InvalidNationalIdException extends DomainException {
    
    public InvalidNationalIdException(String message) {
        super(message);
    }
}

// Made with Bob
