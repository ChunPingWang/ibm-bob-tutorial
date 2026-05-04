package com.simbank.onboarding.domain.port;

import com.simbank.onboarding.domain.event.DomainEvent;

/**
 * Port for publishing domain events to notification system.
 * ADR-003: Replaces direct SMS API calls with event-driven approach.
 * This is a DRIVEN port - implemented by infrastructure layer.
 */
public interface NotificationPort {
    
    /**
     * Publish domain event to message broker (e.g., Kafka).
     * Fire-and-forget - does not block business logic.
     * Notification service will consume events asynchronously.
     * 
     * @param event the domain event to publish
     */
    void publish(DomainEvent event);
}

// Made with Bob
