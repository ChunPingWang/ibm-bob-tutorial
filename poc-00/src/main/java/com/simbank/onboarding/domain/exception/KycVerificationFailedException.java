package com.simbank.onboarding.domain.exception;

/**
 * BR-003: Thrown when KYC verification fails.
 * Customer does not pass Know Your Customer verification.
 */
public class KycVerificationFailedException extends DomainException {
    
    public KycVerificationFailedException(String message) {
        super(message);
    }
    
    public KycVerificationFailedException(String message, Throwable cause) {
        super(message, cause);
    }
}

// Made with Bob
