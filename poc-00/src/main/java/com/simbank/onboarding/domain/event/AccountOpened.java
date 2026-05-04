package com.simbank.onboarding.domain.event;

import com.simbank.onboarding.domain.vo.AccountNumber;
import com.simbank.onboarding.domain.vo.NationalId;
import com.simbank.onboarding.domain.vo.PhoneNumber;

import java.time.Instant;
import java.util.UUID;

/**
 * Domain Event: Account has been successfully opened.
 * This event triggers asynchronous notifications (SMS, email, etc.)
 * Replaces direct SMS API calls from legacy code.
 * 
 * Java 17 Record - immutable by default.
 */
public record AccountOpened(
    UUID eventId,
    UUID applicationId,
    NationalId nationalId,
    AccountNumber accountNumber,
    PhoneNumber phoneNumber,
    Instant occurredAt
) implements DomainEvent {
    
    /**
     * Constructor with validation.
     */
    public AccountOpened {
        if (eventId == null) {
            throw new IllegalArgumentException("Event ID cannot be null");
        }
        if (applicationId == null) {
            throw new IllegalArgumentException("Application ID cannot be null");
        }
        if (nationalId == null) {
            throw new IllegalArgumentException("National ID cannot be null");
        }
        if (accountNumber == null) {
            throw new IllegalArgumentException("Account number cannot be null");
        }
        if (phoneNumber == null) {
            throw new IllegalArgumentException("Phone number cannot be null");
        }
        if (occurredAt == null) {
            throw new IllegalArgumentException("Occurred timestamp cannot be null");
        }
    }
    
    /**
     * Convenience factory method with auto-generated event ID.
     */
    public static AccountOpened create(
        UUID applicationId,
        NationalId nationalId,
        AccountNumber accountNumber,
        PhoneNumber phoneNumber,
        Instant occurredAt
    ) {
        return new AccountOpened(
            UUID.randomUUID(),
            applicationId,
            nationalId,
            accountNumber,
            phoneNumber,
            occurredAt
        );
    }
    
    @Override
    public UUID getEventId() {
        return eventId;
    }
    
    @Override
    public Instant getOccurredAt() {
        return occurredAt;
    }
    
    @Override
    public String getEventType() {
        return "AccountOpened";
    }
}

// Made with Bob
