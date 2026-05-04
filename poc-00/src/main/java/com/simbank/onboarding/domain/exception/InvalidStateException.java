package com.simbank.onboarding.domain.exception;

/**
 * Thrown when attempting an invalid state transition.
 * For example, approving an already approved application.
 */
public class InvalidStateException extends DomainException {
    
    public InvalidStateException(String message) {
        super(message);
    }
}

// Made with Bob
