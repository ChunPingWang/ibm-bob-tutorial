package com.simbank.onboarding.domain.event;

import java.time.Instant;
import java.util.UUID;

/**
 * Base interface for all domain events.
 * Domain events represent facts that have occurred in the domain.
 */
public interface DomainEvent {
    
    /**
     * Unique identifier for this event instance.
     */
    UUID getEventId();
    
    /**
     * Timestamp when the event occurred.
     */
    Instant getOccurredAt();
    
    /**
     * Type identifier for the event (e.g., "AccountOpened").
     */
    String getEventType();
}

// Made with Bob
