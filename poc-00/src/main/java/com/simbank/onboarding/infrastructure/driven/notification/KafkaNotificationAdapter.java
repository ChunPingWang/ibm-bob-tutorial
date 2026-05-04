package com.simbank.onboarding.infrastructure.driven.notification;

import com.simbank.onboarding.domain.event.DomainEvent;
import com.simbank.onboarding.domain.port.NotificationPort;
import org.springframework.stereotype.Component;

/**
 * Kafka implementation of NotificationPort.
 * DRIVEN adapter - publishes domain events to Kafka.
 * ADR-003: Replaces direct SMS calls with event-driven approach.
 * Stub implementation - to be completed in STEP 4.
 */
@Component
public class KafkaNotificationAdapter implements NotificationPort {
    
    @Override
    public void publish(DomainEvent event) {
        // TODO: STEP 4 - Implement Kafka publishing
        // 1. Serialize event to JSON
        // 2. Publish to Kafka topic "simbank.domain.events"
        // 3. Log success/failure
        // 4. Fire-and-forget (don't block business logic)
        throw new UnsupportedOperationException("Pending: STEP 4");
    }
}

// Made with Bob
