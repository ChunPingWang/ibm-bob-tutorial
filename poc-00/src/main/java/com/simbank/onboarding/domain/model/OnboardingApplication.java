package com.simbank.onboarding.domain.model;

import com.simbank.onboarding.domain.event.AccountOpened;
import com.simbank.onboarding.domain.event.DomainEvent;
import com.simbank.onboarding.domain.exception.InvalidStateException;
import com.simbank.onboarding.domain.vo.AccountNumber;
import com.simbank.onboarding.domain.vo.NationalId;
import com.simbank.onboarding.domain.vo.PhoneNumber;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * Aggregate Root: Onboarding Application
 * Manages the lifecycle of a customer onboarding application.
 * Enforces business invariants (BR-002).
 */
public class OnboardingApplication {
    
    private final UUID id;
    private final NationalId nationalId;
    private final PhoneNumber phoneNumber;
    private final AccountType accountType;
    private ApplicationStatus status;
    private AccountNumber accountNumber;
    private final Instant createdAt;
    private Instant approvedAt;
    private final List<DomainEvent> domainEvents;
    
    // Private constructor - use factory method
    private OnboardingApplication(
        UUID id,
        NationalId nationalId,
        PhoneNumber phoneNumber,
        AccountType accountType,
        ApplicationStatus status,
        Instant createdAt
    ) {
        this.id = id;
        this.nationalId = nationalId;
        this.phoneNumber = phoneNumber;
        this.accountType = accountType;
        this.status = status;
        this.createdAt = createdAt;
        this.domainEvents = new ArrayList<>();
    }
    
    /**
     * Factory method to create new onboarding application.
     * BR-001: NationalId validation happens in value object constructor.
     * BR-002: Duplicate check must be done by application service before calling this.
     * 
     * @param nationalId customer's national ID
     * @param phoneNumber customer's phone number
     * @param accountType type of account to open
     * @return new OnboardingApplication in PENDING status
     */
    public static OnboardingApplication create(
        NationalId nationalId,
        PhoneNumber phoneNumber,
        AccountType accountType
    ) {
        return new OnboardingApplication(
            UUID.randomUUID(),
            nationalId,
            phoneNumber,
            accountType,
            ApplicationStatus.PENDING,
            Instant.now()
        );
    }
    
    /**
     * Approve the application and assign account number.
     * BR-004: Account number generation happens before calling this method.
     * Generates AccountOpened domain event.
     *
     * @param accountNumber the generated account number
     * @throws InvalidStateException if application is not in PENDING status
     */
    public void approve(AccountNumber accountNumber) {
        if (status != ApplicationStatus.PENDING) {
            throw new InvalidStateException(
                "只有待審核狀態的申請可以核准，目前狀態: " + status
            );
        }
        
        this.accountNumber = accountNumber;
        this.status = ApplicationStatus.APPROVED;
        this.approvedAt = Instant.now();
        
        // Generate AccountOpened domain event
        AccountOpened event = AccountOpened.create(
            this.id,
            this.nationalId,
            this.accountNumber,
            this.phoneNumber,
            this.approvedAt
        );
        this.domainEvents.add(event);
    }
    
    /**
     * Reject the application.
     * BR-003: Called when KYC verification fails.
     *
     * @param reason rejection reason
     * @throws InvalidStateException if application is not in PENDING status
     */
    public void reject(String reason) {
        if (status != ApplicationStatus.PENDING) {
            throw new InvalidStateException(
                "只有待審核狀態的申請可以拒絕，目前狀態: " + status
            );
        }
        
        this.status = ApplicationStatus.REJECTED;
    }
    
    /**
     * Get and clear domain events (for publishing).
     * 
     * @return list of domain events
     */
    public List<DomainEvent> getDomainEvents() {
        return Collections.unmodifiableList(domainEvents);
    }
    
    /**
     * Clear domain events after publishing.
     */
    public void clearDomainEvents() {
        domainEvents.clear();
    }
    
    // Getters
    
    public UUID getId() {
        return id;
    }
    
    public NationalId getNationalId() {
        return nationalId;
    }
    
    public PhoneNumber getPhoneNumber() {
        return phoneNumber;
    }
    
    public AccountType getAccountType() {
        return accountType;
    }
    
    public ApplicationStatus getStatus() {
        return status;
    }
    
    public AccountNumber getAccountNumber() {
        return accountNumber;
    }
    
    public Instant getCreatedAt() {
        return createdAt;
    }
    
    public Instant getApprovedAt() {
        return approvedAt;
    }
}

// Made with Bob
